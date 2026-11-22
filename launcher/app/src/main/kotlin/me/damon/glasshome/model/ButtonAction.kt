package me.damon.glasshome.model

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
        fun parse(saved: String?): ButtonAction = when
        {
            saved == NONE -> None
            saved == SETTINGS -> Settings
            saved == WALLPAPERS -> Wallpapers
            saved == DIAGNOSTICS -> Diagnostics
            saved == LAYOUT -> CycleLayout
            saved?.startsWith("$APP:") == true ->
                ComponentName.unflattenFromString(saved.removePrefix("$APP:"))?.let { LaunchApp(it) } ?: None
            else -> None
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
