package me.damon.glasshome.model.settings

import android.content.ComponentName

/**
 * What one captured remote button does. Stored as a short string, next to the appearance settings,
 * so it survives restarts and can be handed between the settings screens.
 */
sealed interface ButtonAction
{
    data object None : ButtonAction

    data object Settings : ButtonAction

    data object Wallpapers : ButtonAction

    data object Diagnostics : ButtonAction

    data object CycleLayout : ButtonAction

    data class LaunchApp(val component: ComponentName) : ButtonAction

    companion object
    {
        private val SIMPLE: Map<String, ButtonAction> = mapOf(
            NONE to None,
            SETTINGS to Settings,
            WALLPAPERS to Wallpapers,
            DIAGNOSTICS to Diagnostics,
            LAYOUT to CycleLayout
        )

        fun parse(saved: String?): ButtonAction
        {
            val value = saved ?: return None
            SIMPLE[value]?.let { return it }
            if (!value.startsWith("$APP:")) return None
            val component = ComponentName.unflattenFromString(value.removePrefix("$APP:"))
            return if (component == null) None else LaunchApp(component)
        }
    }
}

/** The short string an action is stored as. */
fun ButtonAction.persisted(): String = when (this)
{
    ButtonAction.None -> NONE
    ButtonAction.Settings -> SETTINGS
    ButtonAction.Wallpapers -> WALLPAPERS
    ButtonAction.Diagnostics -> DIAGNOSTICS
    ButtonAction.CycleLayout -> LAYOUT
    is ButtonAction.LaunchApp -> "$APP:${component.flattenToString()}"
}

private const val NONE = "none"
private const val SETTINGS = "settings"
private const val WALLPAPERS = "wallpapers"
private const val DIAGNOSTICS = "diagnostics"
private const val LAYOUT = "layout"
private const val APP = "app"
