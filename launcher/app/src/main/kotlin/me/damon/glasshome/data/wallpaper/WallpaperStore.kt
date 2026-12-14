package me.damon.glasshome.data.wallpaper

import android.content.Context
import android.content.SharedPreferences
import java.io.File
import me.damon.glasshome.data.apps.AppOrder

/**
 * Wallpaper storage, in the three parts that change for different reasons: the photos on this
 * device, the shuffle timing, and the owner's album choices.
 */
class WallpaperStore(
    folder: File,
    prefs: SharedPreferences,
    onChoicesChanged: () -> Unit = {}
)
{
    val albums = LocalAlbum(folder, prefs)
    val shuffle = ShuffleSettings(prefs)
    val choices = AlbumChoices(prefs, onChoicesChanged)

    companion object
    {
        fun folderFor(context: Context): File =
            File(context.getExternalFilesDir(null) ?: context.filesDir, "wallpapers")

        fun preferences(context: Context): SharedPreferences =
            context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE)
    }
}
