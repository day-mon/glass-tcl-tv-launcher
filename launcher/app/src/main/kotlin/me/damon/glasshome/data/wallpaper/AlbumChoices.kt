package me.damon.glasshome.data.wallpaper

import android.content.SharedPreferences
import me.damon.glasshome.model.wallpaper.AlbumSlot
import me.damon.glasshome.model.wallpaper.DEVICE_ALBUM_ID
import me.damon.glasshome.model.wallpaper.WallpaperPhoto

/** Which album is showing, the day/evening pair, and the photos the owner hid. */
class AlbumChoices(
    private val prefs: SharedPreferences,
    private val onChanged: () -> Unit
)
{
    fun manifestUrl(): String = prefs.getString(KEY_MANIFEST_URL, null).orEmpty()

    fun setManifestUrl(url: String)
    {
        prefs.edit().putString(KEY_MANIFEST_URL, url).apply()
        onChanged()
    }

    fun selected(): String = prefs.getString(KEY_ALBUM, null) ?: DEVICE_ALBUM_ID

    fun day(): String = prefs.getString(KEY_DAY_ALBUM, null) ?: selected()

    fun evening(): String = prefs.getString(KEY_EVENING_ALBUM, null) ?: selected()

    fun select(slot: AlbumSlot, id: String)
    {
        val key = when (slot)
        {
            AlbumSlot.SELECTED -> KEY_ALBUM
            AlbumSlot.DAY -> KEY_DAY_ALBUM
            AlbumSlot.EVENING -> KEY_EVENING_ALBUM
        }
        prefs.edit().putString(key, id).apply()
        onChanged()
    }

    fun byTime(): Boolean = prefs.getBoolean(KEY_ALBUMS_BY_TIME, false)

    fun setByTime(on: Boolean)
    {
        prefs.edit().putBoolean(KEY_ALBUMS_BY_TIME, on).apply()
        onChanged()
    }

    fun hidden(): Set<String> = prefs.getStringSet(KEY_HIDDEN_PHOTOS, emptySet()).orEmpty().toSet()

    fun hide(photo: WallpaperPhoto)
    {
        prefs.edit().putStringSet(KEY_HIDDEN_PHOTOS, hidden() + photo.id).apply()
        onChanged()
    }

    fun restoreHidden()
    {
        prefs.edit().remove(KEY_HIDDEN_PHOTOS).apply()
        onChanged()
    }

    private companion object
    {
        private const val KEY_MANIFEST_URL = "wallpaper_manifest_url"
        private const val KEY_ALBUM = "wallpaper_album"
        private const val KEY_DAY_ALBUM = "wallpaper_day_album"
        private const val KEY_EVENING_ALBUM = "wallpaper_evening_album"
        private const val KEY_ALBUMS_BY_TIME = "wallpaper_albums_by_time"
        private const val KEY_HIDDEN_PHOTOS = "wallpaper_hidden_photos"
    }
}
