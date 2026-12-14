package me.damon.glasshome.ui.wallpapers

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import me.damon.glasshome.GlassHomeApplication
import me.damon.glasshome.R
import me.damon.glasshome.data.wallpaper.WallpaperRepository
import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import me.damon.glasshome.ui.WallpaperBackdrop

/** Album, shuffle, and photo controls above the wallpaper grid. */
class WallpapersActivity : ComponentActivity()
{
    private val repository: WallpaperRepository
        get() = (application as GlassHomeApplication).container.wallpaperRepository

    private val openedAt = SystemClock.elapsedRealtime()
    private val adapter: WallpaperAdapter by lazy(LazyThreadSafetyMode.NONE) {
        WallpaperAdapter(this) { photo -> choose(photo) }
    }
    private val backdrop: WallpaperBackdrop by lazy(LazyThreadSafetyMode.NONE) {
        WallpaperBackdrop(
            this,
            findViewById(R.id.wallpaperBackdrop),
            restingAlpha = 0.35f,
            shade = findViewById(R.id.wallpaperShade)
        )
    }
    private val controls: WallpaperControls by lazy(LazyThreadSafetyMode.NONE) {
        WallpaperControls(this, repository)
    }

    override fun onCreate(savedInstanceState: Bundle?)
    {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_wallpapers)

        findViewById<RecyclerView>(R.id.photos).apply {
            layoutManager = GridLayoutManager(this@WallpapersActivity, COLUMNS)
            adapter = this@WallpapersActivity.adapter
            itemAnimator = null
            setHasFixedSize(true)
        }
        backdrop.show(repository.state.value)
        controls.bind()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.state.collect {
                    controls.render(it)
                    adapter.submit(it)
                    backdrop.show(it)
                }
            }
        }
    }

    override fun onResume()
    {
        super.onResume()
        repository.refresh()
        backdrop.show(repository.state.value)
        lifecycleScope.launch { repository.sync() }
    }

    /** The grid is opened by a remote press; that press must not also pick a photo. */
    private fun choose(photo: WallpaperPhoto?)
    {
        if (SystemClock.elapsedRealtime() - openedAt < IGNORE_INPUT_MS) return
        repository.choose(photo)
        finish()
    }

    private companion object
    {
        private const val COLUMNS = 4
        private const val IGNORE_INPUT_MS = 350L
    }
}
