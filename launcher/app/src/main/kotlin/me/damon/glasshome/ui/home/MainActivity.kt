package me.damon.glasshome.ui.home

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import me.damon.glasshome.GlassHomeApplication
import me.damon.glasshome.R
import me.damon.glasshome.data.home.HomeRepository
import me.damon.glasshome.data.settings.RemoteButtons
import me.damon.glasshome.data.wallpaper.WallpaperRepository

/**
 * CleanFrame-style home: a photograph, the time, and a list of apps. This class only runs the
 * screen's lifecycle and forwards input; [HomeRows] draws, [HomeInteraction] answers the rows and
 * [RemoteInput] handles the remote.
 */
class MainActivity : ComponentActivity()
{
    private val homeRepository: HomeRepository
        get() = (application as GlassHomeApplication).container.homeRepository
    private val remoteButtons: RemoteButtons
        get() = (application as GlassHomeApplication).container.remoteButtons
    private val wallpapers: WallpaperRepository
        get() = (application as GlassHomeApplication).container.wallpaperRepository
    private val viewModel: HomeViewModel by viewModels { HomeViewModel.factory(homeRepository) }

    private val interaction: HomeInteraction by lazy(LazyThreadSafetyMode.NONE) {
        HomeInteraction(this, viewModel, homeRepository) { rows }
    }
    private val rows: HomeRows by lazy(LazyThreadSafetyMode.NONE) { HomeRows(this, interaction) }
    private val input: RemoteInput by lazy(LazyThreadSafetyMode.NONE) {
        RemoteInput(this, remoteButtons, { homeRepository.cycleLayout() }, { interaction.pickUpFocusedRow() })
    }

    private val handler = Handler(Looper.getMainLooper())

    /** When the launcher was last covered up, so a background only changes after a real absence. */
    private var coveredUpAt = 0L

    private val minuteTick = object : Runnable
    {
        override fun run()
        {
            rows.refreshConnectionLabel()
            wallpapers.refresh()
            wallpapers.advanceIfDue()
            handler.postDelayed(this, MINUTE_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?)
    {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        rows.bind()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { rows.render(it) }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                wallpapers.state.collect { rows.backdrop.show(it) }
            }
        }
    }

    override fun onResume()
    {
        super.onResume()
        // Undo the launch feedback in case the app we opened did not cover the screen.
        rows.resetTransforms()
        viewModel.reload()
        wallpapers.refresh()
        rows.backdrop.show(wallpapers.state.value)
        lifecycleScope.launch { wallpapers.sync() }
        // Only a real absence earns a new photo; stepping into Settings and back does not.
        if (coveredUpAt != 0L && SystemClock.elapsedRealtime() - coveredUpAt > CHANGED_BACKGROUND_AFTER_MS)
        {
            wallpapers.advance()
        }
        rows.refreshConnectionLabel()
        handler.postDelayed(minuteTick, MINUTE_MS)
    }

    override fun onPause()
    {
        super.onPause()
        coveredUpAt = SystemClock.elapsedRealtime()
        handler.removeCallbacks(minuteTick)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean
    {
        if (input.handle(event)) return true
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("Home screen: Back only finishes rearranging.")
    override fun onBackPressed()
    {
        if (interaction.adapter.reorder.moving) interaction.adapter.reorder.drop()
    }

    private companion object
    {
        private const val MINUTE_MS = 60_000L

        /** A background changes only after this long away, so Settings and back keeps the photo. */
        private const val CHANGED_BACKGROUND_AFTER_MS = 20_000L
    }
}
