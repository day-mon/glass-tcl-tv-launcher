package me.damon.glasshome.data.wallpaper

import android.content.SharedPreferences
import me.damon.glasshome.model.wallpaper.ShuffleInterval

/** Whether the background changes on its own, and how often. */
class ShuffleSettings(private val prefs: SharedPreferences)
{
    fun on(): Boolean = prefs.getBoolean(KEY_SHUFFLE, false)

    fun setOn(on: Boolean)
    {
        prefs.edit().putBoolean(KEY_SHUFFLE, on).apply()
    }

    fun interval(): ShuffleInterval = prefs.getString(KEY_SHUFFLE_INTERVAL, null)
        ?.let { saved -> ShuffleInterval.entries.firstOrNull { it.name == saved } }
        ?: ShuffleInterval.ON_RETURN

    fun setInterval(interval: ShuffleInterval)
    {
        prefs.edit().putString(KEY_SHUFFLE_INTERVAL, interval.name).apply()
    }

    /** Wall clock of the last change, so an interval survives the app being restarted. */
    fun changedAt(): Long = prefs.getLong(KEY_LAST_CHANGED, 0L)

    fun touch()
    {
        prefs.edit().putLong(KEY_LAST_CHANGED, System.currentTimeMillis()).apply()
    }

    private companion object
    {
        private const val KEY_SHUFFLE = "wallpaper_shuffle"
        private const val KEY_SHUFFLE_INTERVAL = "wallpaper_shuffle_interval"
        private const val KEY_LAST_CHANGED = "wallpaper_last_changed"
    }
}
