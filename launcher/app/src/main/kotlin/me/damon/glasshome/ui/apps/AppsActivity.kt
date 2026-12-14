package me.damon.glasshome.ui.apps

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import me.damon.glasshome.GlassHomeApplication
import me.damon.glasshome.R
import me.damon.glasshome.ui.AppActions
import me.damon.glasshome.ui.WallpaperBackdrop

/** Restores hidden apps and reaches Android's app actions without a computer. */
class AppsActivity : ComponentActivity()
{
    private val repository
        get() = (application as GlassHomeApplication).container.homeRepository
    private val wallpapers
        get() = (application as GlassHomeApplication).container.wallpaperRepository

    override fun onCreate(savedInstanceState: Bundle?)
    {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_apps)

        val adapter = AppsAdapter { entry, hidden ->
            AppActions.show(this, entry, hidden) { shouldHide ->
                repository.setAppHidden(entry.packageName, shouldHide)
            }
        }
        findViewById<RecyclerView>(R.id.apps).apply {
            layoutManager = LinearLayoutManager(this@AppsActivity)
            this.adapter = adapter
            itemAnimator = null
        }
        val backdrop = WallpaperBackdrop(this, findViewById(R.id.wallpaperBackdrop), restingAlpha = 0.35f)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.state.collect { adapter.submit(it) }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                wallpapers.state.collect { backdrop.show(it) }
            }
        }
    }

    override fun onResume()
    {
        super.onResume()
        lifecycleScope.launch { repository.refresh() }
    }
}
