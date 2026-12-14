package me.damon.glasshome.ui

import android.view.KeyEvent

/**
 * Which incoming keys the capture flow may claim, and human names for the ones it catches. The
 * vendor codes below were read off TCL remotes (Netflix 4062, Prime Video 4099, Disney+ 4141 on
 * one firmware); they differ per model, so a wrong name only mislabels the row — the mapping
 * itself works regardless.
 */
object RemoteKeys
{
    /** Keys kept for navigation, or that Android never lets an app see in the first place. */
    private val RESERVED = setOf(
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_BACK,
        KeyEvent.KEYCODE_HOME,
        KeyEvent.KEYCODE_MENU,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_APP_SWITCH
    )

    private val NAMES: Map<Int, String> = mapOf(
        KeyEvent.KEYCODE_PROG_RED to "Red",
        KeyEvent.KEYCODE_PROG_GREEN to "Green",
        KeyEvent.KEYCODE_PROG_YELLOW to "Yellow",
        KeyEvent.KEYCODE_PROG_BLUE to "Blue",
        KeyEvent.KEYCODE_CHANNEL_UP to "Channel up",
        KeyEvent.KEYCODE_CHANNEL_DOWN to "Channel down",
        KeyEvent.KEYCODE_TV_INPUT to "Input",
        KeyEvent.KEYCODE_GUIDE to "Guide",
        KeyEvent.KEYCODE_INFO to "Info",
        KeyEvent.KEYCODE_CAPTIONS to "Captions",
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "Play / pause",
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD to "Fast forward",
        KeyEvent.KEYCODE_MEDIA_REWIND to "Rewind",
        KeyEvent.KEYCODE_TV to "Live TV",
        KeyEvent.KEYCODE_TV_POWER to "Power",
        4062 to "Netflix",
        4099 to "Prime Video",
        4141 to "Disney+"
    )

    fun mappable(keyCode: Int): Boolean = keyCode !in RESERVED

    fun name(keyCode: Int): String =
        NAMES[keyCode]
            ?: KeyEvent.keyCodeToString(keyCode)
                .removePrefix("KEYCODE_")
                .lowercase()
                .replace('_', ' ')
                .replaceFirstChar { it.uppercase() }
}
