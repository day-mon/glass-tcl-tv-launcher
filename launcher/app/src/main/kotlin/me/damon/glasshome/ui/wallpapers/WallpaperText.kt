package me.damon.glasshome.ui.wallpapers

import android.app.Activity
import me.damon.glasshome.R
import me.damon.glasshome.model.wallpaper.ShuffleInterval
import me.damon.glasshome.model.wallpaper.WallpaperState

/** The words on the wallpaper controls, kept away from the buttons that show them. */
class WallpaperText(private val activity: Activity)
{
    fun albumLabel(albumId: String, state: WallpaperState): String =
        state.albums.firstOrNull { it.id == albumId }?.label ?: albumId

    fun intervalLabel(interval: ShuffleInterval): String = activity.getString(
        when (interval)
        {
            ShuffleInterval.ON_RETURN -> R.string.wallpaper_on_return
            ShuffleInterval.MINUTES_15 -> R.string.wallpaper_15_minutes
            ShuffleInterval.HOUR_1 -> R.string.wallpaper_1_hour
            ShuffleInterval.HOURS_4 -> R.string.wallpaper_4_hours
        }
    )
}
