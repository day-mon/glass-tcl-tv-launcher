package me.damon.glasshome.data.home

import android.content.Context
import android.content.SharedPreferences
import me.damon.glasshome.model.home.Appearance
import me.damon.glasshome.model.home.IconStyle
import me.damon.glasshome.model.home.LayoutMode
import me.damon.glasshome.model.home.PillMaterial
import me.damon.glasshome.data.apps.AppOrder

/** Where the appearance choices are stored, next to the saved app order. */
class HomeSettings(context: Context)
{
    private val prefs: SharedPreferences =
        context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): Appearance = Appearance(
        layout = enum(KEY_LAYOUT, LayoutMode.LIST),
        material = enum(KEY_MATERIAL, PillMaterial.GLASS),
        icons = enum(KEY_ICONS, IconStyle.GLYPHS)
    )

    fun write(appearance: Appearance)
    {
        prefs.edit()
            .putString(KEY_LAYOUT, appearance.layout.name)
            .putString(KEY_MATERIAL, appearance.material.name)
            .putString(KEY_ICONS, appearance.icons.name)
            .apply()
    }

    private inline fun <reified T : Enum<T>> enum(key: String, fallback: T): T =
        prefs.getString(key, null)
            ?.let { saved -> enumValues<T>().firstOrNull { it.name == saved } }
            ?: fallback

    private companion object
    {
        private const val KEY_LAYOUT = "layout_mode"
        private const val KEY_MATERIAL = "pill_material"
        private const val KEY_ICONS = "icon_style"
    }
}
