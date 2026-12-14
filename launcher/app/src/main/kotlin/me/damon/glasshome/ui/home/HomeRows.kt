package me.damon.glasshome.ui.home

import android.content.Intent
import android.os.Trace
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.view.animation.LayoutAnimationController
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.damon.glasshome.R
import me.damon.glasshome.ext.dp
import me.damon.glasshome.model.home.HomeState
import me.damon.glasshome.model.home.LayoutMode
import me.damon.glasshome.ui.ConnectionLabel
import me.damon.glasshome.ui.CornerLinks
import me.damon.glasshome.ui.GlassPillController
import me.damon.glasshome.ui.InputsMenu
import me.damon.glasshome.ui.Motion
import me.damon.glasshome.ui.WallpaperBackdrop
import me.damon.glasshome.ui.settings.SettingsActivity
import kotlin.math.max
import kotlin.math.min

/**
 * The home screen's views: the list, the pill behind the focused row, the corner links and the
 * backdrop. Everything it knows arrives from [render]; it never reads a repository.
 */
class HomeRows(
    private val activity: ComponentActivity,
    private val interaction: HomeInteraction
)
{
    private val root: FrameLayout by lazy(LazyThreadSafetyMode.NONE) { activity.findViewById(R.id.root) }
    private val list: RecyclerView by lazy(LazyThreadSafetyMode.NONE) { activity.findViewById(R.id.appList) }
    private val btnWifi: TextView by lazy(LazyThreadSafetyMode.NONE) { activity.findViewById(R.id.btnWifi) }
    private val sideLinks: View by lazy(LazyThreadSafetyMode.NONE) { activity.findViewById(R.id.sideLinks) }
    private val listFade: View by lazy(LazyThreadSafetyMode.NONE) { activity.findViewById(R.id.listFade) }
    private val inputs: InputsMenu by lazy(LazyThreadSafetyMode.NONE) { InputsMenu(activity, root) }
    private val pill: GlassPillController by lazy(LazyThreadSafetyMode.NONE) {
        GlassPillController(activity, root, activity.findViewById(R.id.glass), list)
    }

    val backdrop: WallpaperBackdrop by lazy(LazyThreadSafetyMode.NONE) {
        WallpaperBackdrop(
            activity,
            activity.findViewById(R.id.wallpaper),
            shade = activity.findViewById(R.id.wallpaperShade)
        )
    }

    private val adapter: AppListAdapter get() = interaction.adapter

    private var renderedLayout: LayoutMode? = null
    private var entrancePlayed = false
    private var focusPlaced = false
    private var lastFocused = 0

    fun bind()
    {
        list.itemAnimator = null
        list.setHasFixedSize(true)
        list.adapter = adapter
        activity.findViewById<View>(R.id.btnInputs).setOnClickListener { inputs.show(it) }
        btnWifi.setOnClickListener {
            // Wifi lives in the system settings; a TV has no other way to reach it.
            activity.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
        }
        activity.findViewById<View>(R.id.btnSettings).setOnClickListener {
            activity.startActivity(Intent(activity, SettingsActivity::class.java))
        }
        CornerLinks(
            links = listOf(
                activity.findViewById(R.id.btnInputs),
                btnWifi,
                activity.findViewById(R.id.btnSettings)
            ),
            onReturnToList = { focusRow(lastFocused) }
        ).attach()
        activity.window.decorView.viewTreeObserver.addOnGlobalFocusChangeListener { _, newFocus ->
            if (newFocus?.id != R.id.content) pill.hide()
        }
    }

    fun render(state: HomeState)
    {
        Trace.beginSection("glasshome:render")
        try
        {
            val layout = state.appearance.layout
            if (renderedLayout != layout)
            {
                renderedLayout = layout
                applyLayout(layout)
            }

            pill.setMaterial(state.appearance.material)
            adapter.applyLook(state.appearance)
            adapter.submit(state.entries)

            // Icons are decoded and masked off the main thread so binding a row stays cheap. Focus is
            // placed afterwards, so the remote never lands on a row that is about to be rebound.
            activity.lifecycleScope.launch(Dispatchers.Default) {
                adapter.warm(state.entries)
                withContext(Dispatchers.Main)
                {
                    adapter.refreshIcons()
                    // Focus is placed exactly once, after the rebind. Nothing here may move it later:
                    // doing so steals focus from the corner links or the row the remote is on.
                    if (!focusPlaced && state.entries.isNotEmpty())
                    {
                        focusPlaced = true
                        playEntrance()
                        focusRow(lastFocused)
                    }
                }
            }
        }
        finally
        {
            Trace.endSection()
        }
    }

    fun refreshConnectionLabel()
    {
        btnWifi.text = ConnectionLabel.of(activity)
    }

    /** A row took focus: remember where it was, and float the pill behind it. */
    fun focusedRow(position: Int, content: View)
    {
        lastFocused = position
        pill.show(content)
    }

    fun focusLastRow()
    {
        focusRow(lastFocused)
    }

    fun focusRow(position: Int)
    {
        lastFocused = position
        if (adapter.itemCount == 0) return
        val target = max(0, min(position, adapter.itemCount - 1))
        list.scrollToPosition(target)
        list.post {
            list.findViewHolderForAdapterPosition(target)
                ?.itemView
                ?.findViewById<View>(R.id.content)
                ?.requestFocus()
        }
    }

    fun resetTransforms()
    {
        list.animate().cancel()
        list.alpha = 1f
        for (index in 0 until list.childCount)
        {
            list.getChildAt(index).findViewById<View>(R.id.content)?.apply {
                animate().cancel()
                scaleX = 1f
                scaleY = 1f
            }
        }
    }

    /** The list runs down the left; the dock sits along the bottom and scrolls sideways. */
    private fun applyLayout(mode: LayoutMode)
    {
        val params = list.layoutParams as FrameLayout.LayoutParams
        val corners = sideLinks.layoutParams as FrameLayout.LayoutParams
        listFade.visibility = if (mode == LayoutMode.LIST) View.VISIBLE else View.GONE

        if (mode == LayoutMode.DOCK)
        {
            list.layoutManager = LinearLayoutManager(activity, RecyclerView.HORIZONTAL, false)
            list.setPadding(
                activity.dp(40f).toInt(), activity.dp(10f).toInt(), activity.dp(40f).toInt(), activity.dp(30f).toInt()
            )
            params.width = ViewGroup.LayoutParams.MATCH_PARENT
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT
            params.gravity = Gravity.BOTTOM

            // The dock owns the bottom edge, so the links move up under the clock.
            corners.gravity = Gravity.TOP or Gravity.END
            corners.topMargin = activity.dp(96f).toInt()
            corners.bottomMargin = 0
        }
        else
        {
            list.layoutManager = LinearLayoutManager(activity)
            list.setPadding(
                activity.dp(42f).toInt(), activity.dp(92f).toInt(), 0, activity.dp(24f).toInt()
            )
            params.width = activity.dp(660f).toInt()
            params.height = ViewGroup.LayoutParams.MATCH_PARENT
            params.gravity = Gravity.TOP or Gravity.START

            corners.gravity = Gravity.BOTTOM or Gravity.END
            corners.topMargin = 0
            corners.bottomMargin = activity.dp(38f).toInt()
        }
        list.layoutParams = params
        sideLinks.layoutParams = corners
    }

    private fun playEntrance()
    {
        if (entrancePlayed || !Motion.enabled(activity)) return
        entrancePlayed = true
        list.layoutAnimation = LayoutAnimationController(
            AnimationUtils.loadAnimation(activity, R.anim.row_enter), 0.05f
        )
        list.scheduleLayoutAnimation()
    }
}
