package me.damon.glasshome.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import me.damon.glasshome.R
import me.damon.glasshome.model.apps.AppEntry

/** Visibility, system app details, and uninstall for one launchable app. */
object AppActions
{
    private const val TAG = "GlassHome"

    fun show(
        activity: Activity,
        entry: AppEntry,
        hidden: Boolean,
        onVisibilityChanged: (Boolean) -> Unit
    )
    {
        val visibilityLabel = activity.getString(if (hidden) R.string.apps_show else R.string.apps_hide)
        val actions = arrayOf(
            visibilityLabel,
            activity.getString(R.string.apps_info),
            activity.getString(R.string.apps_uninstall)
        )
        AlertDialog.Builder(activity)
            .setTitle(entry.label)
            .setItems(actions) { _, selected ->
                when (selected)
                {
                    0 -> onVisibilityChanged(!hidden)
                    1 -> open(activity, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).packageUri(entry))
                    2 -> open(activity, Intent(Intent.ACTION_DELETE).packageUri(entry))
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun Intent.packageUri(entry: AppEntry): Intent =
        setData(Uri.parse("package:${entry.packageName}"))

    private fun open(activity: Activity, intent: Intent)
    {
        try
        {
            activity.startActivity(intent)
        } catch (error: ActivityNotFoundException)
        {
            Log.w(TAG, "app action unavailable", error)
            Toast.makeText(activity, R.string.apps_action_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
}
