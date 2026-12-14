package me.damon.glasshome.data.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Trace
import me.damon.glasshome.R
import me.damon.glasshome.model.apps.AppEntry

/**
 * Reads what the television has installed and what the launcher is allowed to show. Untouched by
 * user choices: [HomeRepository] decides order, visibility toggles and appearance.
 */
class AppScanner(private val context: Context)
{
    /** Apps the launcher keeps at the front, from resources. */
    fun pinned(): List<String> = context.resources.getStringArray(R.array.home_apps).toList()

    /** Apps the resources keep out of the launcher, plus this launcher itself. */
    fun excluded(): Set<String> =
        context.resources.getStringArray(R.array.hidden_apps).toSet() + context.packageName

    fun scan(): List<AppEntry>
    {
        val manager = context.packageManager
        val excluded = excluded()
        val byPackage = LinkedHashMap<String, ResolveInfo>()
        // TV apps register LEANBACK_LAUNCHER; a few only register the phone LAUNCHER category.
        for (category in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER))
        {
            val probe = Intent(Intent.ACTION_MAIN).addCategory(category)
            for (info in manager.queryIntentActivities(probe, 0))
            {
                val kept = launchable(info, excluded) ?: continue
                byPackage.putIfAbsent(kept.activityInfo.packageName, kept)
            }
        }
        return byPackage.values.map { entry(it, manager) }
    }

    /** Null when this activity is not something the launcher may show. */
    private fun launchable(info: ResolveInfo, excluded: Set<String>): ResolveInfo?
    {
        val activity = info.activityInfo ?: return null
        return info.takeIf { activity.packageName !in excluded }
    }

    private fun entry(info: ResolveInfo, manager: PackageManager): AppEntry
    {
        Trace.beginSection("glasshome:scan-labels")
        val label = info.loadLabel(manager).toString()
        Trace.endSection()
        return AppEntry(
            label = label,
            component = ComponentName(info.activityInfo.packageName, info.activityInfo.name),
            iconLoader = { info.loadIcon(manager) }
        )
    }
}
