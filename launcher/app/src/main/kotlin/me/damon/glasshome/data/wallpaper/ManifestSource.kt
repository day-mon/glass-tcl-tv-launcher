package me.damon.glasshome.data.wallpaper

import android.content.SharedPreferences

/** The URL the television reads the published album manifest from, set when B2 is connected. */
class ManifestSource(private val prefs: SharedPreferences)
{
    fun url(): String = prefs.getString(KEY_MANIFEST_URL, null).orEmpty()

    fun set(url: String)
    {
        prefs.edit().putString(KEY_MANIFEST_URL, url).apply()
    }

    private companion object
    {
        private const val KEY_MANIFEST_URL = "wallpaper_manifest_url"
    }
}
