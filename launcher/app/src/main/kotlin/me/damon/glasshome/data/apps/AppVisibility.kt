package me.damon.glasshome.data.apps

import android.content.Context
import android.content.SharedPreferences

/** Apps hidden on the TV, separately from the immutable config.xml exclusions. */
class AppVisibility(context: Context)
{
    private val prefs: SharedPreferences =
        context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE)

    fun hidden(): Set<String> = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty().toSet()

    fun set(packageName: String, hidden: Boolean)
    {
        val updated = if (hidden) hidden() + packageName else hidden() - packageName
        prefs.edit().putStringSet(KEY_HIDDEN, updated).apply()
    }

    private companion object
    {
        private const val KEY_HIDDEN = "hidden_packages"
    }
}
