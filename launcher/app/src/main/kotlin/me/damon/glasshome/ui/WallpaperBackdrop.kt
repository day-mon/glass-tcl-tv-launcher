package me.damon.glasshome.ui

import android.graphics.Bitmap
import android.view.View
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.damon.glasshome.GlassHomeApplication
import me.damon.glasshome.R
import me.damon.glasshome.ext.decodePhoto
import me.damon.glasshome.ext.wallpaperShade
import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import me.damon.glasshome.model.wallpaper.WallpaperState

/** Draws local or cached cloud photos without replacing a visible backdrop on a failed fetch. */
class WallpaperBackdrop(
    private val activity: ComponentActivity,
    private val view: ImageView,
    private val restingAlpha: Float = 1f,
    private val shade: View? = null
)
{
    private var showing: String? = null

    fun show(state: WallpaperState)
    {
        val photo = state.current
        val key = photo?.id ?: BUILT_IN
        if (key == showing) return

        showing = key
        if (photo == null)
        {
            bundled()
            return
        }
        activity.lifecycleScope.launch { draw(photo, key) }
    }

    private suspend fun draw(photo: WallpaperPhoto, key: String)
    {
        val decoded = decode(photo)
        if (decoded == null)
        {
            if (showing == key) showing = null
            return
        }

        val extraShade = withContext(Dispatchers.Default) { wallpaperShade(decoded) }
        if (showing != key) return
        paint(decoded, extraShade)
    }

    private suspend fun decode(photo: WallpaperPhoto): Bitmap? = withContext(Dispatchers.IO) {
        val metrics = activity.resources.displayMetrics
        val repository = (activity.application as GlassHomeApplication).container.wallpaperRepository
        val file = repository.image(photo)
        file?.let { decodePhoto(it, metrics.widthPixels, metrics.heightPixels) }
    }

    private fun paint(bitmap: Bitmap, extraShade: Float)
    {
        view.setImageBitmap(bitmap)
        view.alpha = 0f
        view.animate().alpha(restingAlpha).setDuration(FADE_MS).start()
        shade?.animate()?.alpha(extraShade)?.setDuration(FADE_MS)?.start()
    }

    private fun bundled()
    {
        view.setImageResource(R.drawable.wallpaper_alpine_small)
        view.alpha = restingAlpha
        shade?.alpha = 0f
    }

    private companion object
    {
        private const val BUILT_IN = "bundled"
        private const val FADE_MS = 420L
    }
}
