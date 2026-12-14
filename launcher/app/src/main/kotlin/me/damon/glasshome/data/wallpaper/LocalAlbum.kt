package me.damon.glasshome.data.wallpaper

import android.content.SharedPreferences
import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import java.io.File

/** The photos in this app's own folder on the TV, and which of them is showing. */
class LocalAlbum(
    private val folder: File,
    private val prefs: SharedPreferences
)
{
    init
    {
        folder.mkdirs()
    }

    fun photos(): List<WallpaperPhoto> = folder.listFiles()
        ?.asSequence()
        ?.filter { it.isFile && it.extension.lowercase() in IMAGE_EXTENSIONS }
        ?.sortedBy { it.name.lowercase() }
        ?.map { WallpaperPhoto(it, it.nameWithoutExtension) }
        ?.toList()
        ?: emptyList()

    fun chosen(photos: List<WallpaperPhoto>): WallpaperPhoto?
    {
        val id = prefs.getString(KEY_CURRENT, null) ?: return photos.firstOrNull()
        if (id == BUILT_IN) return null
        return photos.firstOrNull { it.id == id || it.file.name == id } ?: photos.firstOrNull()
    }

    fun next(photos: List<WallpaperPhoto>, current: WallpaperPhoto?): WallpaperPhoto?
    {
        if (photos.isEmpty()) return null
        val index = photos.indexOfFirst { it.id == current?.id }
        return photos[(index + 1).mod(photos.size)]
    }

    fun choose(photo: WallpaperPhoto?)
    {
        prefs.edit().putString(KEY_CURRENT, photo?.id ?: BUILT_IN).apply()
    }

    companion object
    {
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp")
        private const val KEY_CURRENT = "wallpaper_current"

        /** Marks "the bundled photograph" as a choice, distinct from "nothing chosen yet". */
        const val BUILT_IN = "built-in"
    }
}
