package me.damon.glasshome.data.settings

import android.content.Context
import me.damon.glasshome.data.apps.AppOrder
import me.damon.glasshome.model.settings.ButtonAction
import me.damon.glasshome.model.settings.persisted

/**
 * What the remote's extra buttons do, keyed by the Android keycode they arrive as. A button only
 * appears here after it was captured in Settings: keys the system keeps for itself (power, volume,
 * and on some models the YouTube button) never reach an app, so they cannot be mapped at all.
 */
class RemoteButtons(context: Context)
{
    private val prefs = context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE)

    /** Every captured button, sorted so the settings rows stay in a stable order. */
    fun read(): Map<Int, ButtonAction> =
        prefs.all.entries.mapNotNull { (key, value) -> storedButton(key, value) }
            .sortedBy { it.first }
            .toMap()

    private fun storedButton(key: String, value: Any?): Pair<Int, ButtonAction>?
    {
        val code = key.removePrefix(PREFIX).toIntOrNull() ?: return null
        val action = ButtonAction.parse(value as? String ?: return null)
        return code to action
    }

    /** The stored action for one key, or [ButtonAction.None] when the key was never captured. */
    fun actionFor(keyCode: Int): ButtonAction =
        ButtonAction.parse(prefs.getString(key(keyCode), null))

    /** True when this key was captured already, even if it is set to do nothing. */
    fun has(keyCode: Int): Boolean = prefs.contains(key(keyCode))

    fun set(keyCode: Int, action: ButtonAction)
    {
        prefs.edit().putString(key(keyCode), action.persisted()).apply()
    }

    fun remove(keyCode: Int)
    {
        prefs.edit().remove(key(keyCode)).apply()
    }

    private fun key(keyCode: Int) = "$PREFIX$keyCode"

    private companion object
    {
        private const val PREFIX = "button_"
    }
}
