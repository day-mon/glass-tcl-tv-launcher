package me.damon.glasshome.ui.home

import android.content.Context
import android.graphics.drawable.Drawable
import me.damon.glasshome.R
import me.damon.glasshome.model.apps.AppEntry
import me.damon.glasshome.ui.GlyphIcons
import me.damon.glasshome.ui.IconLibrary
import java.util.concurrent.ConcurrentHashMap

/**
 * Decoded and masked icons, filled on a background thread by [warm] and read on the main thread
 * while binding. A package is remembered as missing so a broken icon is only tried once.
 */
class RowIcons(private val context: Context)
{
    private val cache = ConcurrentHashMap<String, Drawable>()
    private val missing: MutableSet<String> = java.util.Collections.newSetFromMap(ConcurrentHashMap())
    private val iconSize: Int = context.resources.getDimensionPixelSize(R.dimen.icon_size)

    fun of(entry: AppEntry): Drawable?
    {
        cache[entry.packageName]?.let { return it }
        if (entry.packageName in missing) return null
        val resolved = load(entry)
        if (resolved == null) missing += entry.packageName else cache[entry.packageName] = resolved
        return resolved
    }

    fun warm(entries: List<AppEntry>)
    {
        for (entry in entries)
        {
            if (cache.containsKey(entry.packageName) || entry.packageName in missing) continue
            val resolved = load(entry)
            if (resolved == null) missing += entry.packageName else cache[entry.packageName] = resolved
        }
    }

    private fun load(entry: AppEntry): Drawable?
    {
        IconLibrary.forPackage(entry.packageName)?.let { return context.getDrawable(it) }
        val icon = entry.icon ?: return null
        return GlyphIcons.of(icon, iconSize)
    }
}
