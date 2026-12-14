package me.damon.glasshome.data.home

import android.content.Context
import android.os.Trace
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import me.damon.glasshome.BuildConfig
import me.damon.glasshome.model.apps.AppEntry
import me.damon.glasshome.model.apps.AppSorter
import me.damon.glasshome.model.home.Appearance
import me.damon.glasshome.model.home.HomeState
import me.damon.glasshome.model.home.IconStyle
import me.damon.glasshome.model.home.LayoutMode
import me.damon.glasshome.model.home.PillMaterial
import me.damon.glasshome.data.apps.AppOrder
import me.damon.glasshome.data.apps.AppVisibility
import me.damon.glasshome.data.apps.AppScanner

/**
 * The single source of truth for the home screen: which apps are installed, in what order, and how
 * they are drawn. Both the home screen and the settings screen talk to this, so a change made in one
 * is immediately the state the other renders.
 */
class HomeRepository(private val context: Context)
{
    private val settings = HomeSettings(context)
    private val order = AppOrder(context)
    private val visibility = AppVisibility(context)
    private val scanner = AppScanner(context)

    // The appearance is cheap to read; the app scan is not, so it happens off the main thread once
    // the screen is already up.
    private val _state = MutableStateFlow(HomeState(appearance = settings.read()))
    val state: StateFlow<HomeState> = _state.asStateFlow()

    /** Re-reads installed apps, keeping the appearance and saved order. */
    suspend fun refresh()
    {
        val started = System.nanoTime()
        val allEntries = withContext(Dispatchers.Default)
        {
            Trace.beginSection("glasshome:scan-query")
            val scanned = try
            {
                scanner.scan()
            }
            finally
            {
                Trace.endSection()
            }

            Trace.beginSection("glasshome:scan")
            try
            {
                AppSorter.sort(scanned, scanner.pinned(), order.load())
            }
            finally
            {
                Trace.endSection()
            }
        }
        publish(allEntries)

        if (BuildConfig.DEBUG)
        {
            val millis = (System.nanoTime() - started) / 1_000_000
            Log.d(TAG, "scan: ${allEntries.size} apps in $millis ms")
        }
    }

    fun setLayout(mode: LayoutMode) = update { it.copy(layout = mode) }

    fun setMaterial(material: PillMaterial) = update { it.copy(material = material) }

    fun setIcons(style: IconStyle) = update { it.copy(icons = style) }

    /** Flips between the layouts; a captured remote button does this in one press. */
    fun cycleLayout()
    {
        val current = _state.value.appearance.layout
        setLayout(LayoutMode.entries.first { it != current })
    }

    fun saveOrder(packages: List<String>)
    {
        if (_state.value.allEntries.isEmpty())
        {
            order.save(packages)
            return
        }
        val visible = packages.toSet()
        val remaining = ArrayDeque(packages)
        val merged = _state.value.allEntries.map { entry ->
            if (entry.packageName in visible) remaining.removeFirst() else entry.packageName
        }
        order.save(merged)
    }

    fun setAppHidden(packageName: String, hidden: Boolean)
    {
        visibility.set(packageName, hidden)
        publish(_state.value.allEntries, _state.value.appearance)
    }

    private fun publish(allEntries: List<AppEntry>, appearance: Appearance = settings.read())
    {
        val hidden = visibility.hidden()
        _state.value = HomeState(
            appearance = appearance,
            entries = allEntries.filterNot { it.packageName in hidden },
            allEntries = allEntries,
            hiddenPackages = hidden
        )
    }

    private fun update(change: (Appearance) -> Appearance)
    {
        val appearance = change(_state.value.appearance)
        settings.write(appearance)
        _state.value = _state.value.copy(appearance = appearance)
    }

    private companion object
    {
        private const val TAG = "GlassHome"
    }
}
