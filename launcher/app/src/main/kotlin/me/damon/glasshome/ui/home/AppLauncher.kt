package me.damon.glasshome.ui.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import me.damon.glasshome.model.apps.AppEntry

/** Starts another app, and says so on screen when the TV will not. */
object AppLauncher
{
    private const val TAG = "GlassHome"

    fun launch(context: Context, entry: AppEntry)
    {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            .setComponent(entry.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try
        {
            context.startActivity(intent)
        }
        catch (error: ActivityNotFoundException)
        {
            refuse(context, entry, error)
        }
        catch (error: SecurityException)
        {
            refuse(context, entry, error)
        }
    }

    private fun refuse(context: Context, entry: AppEntry, error: Exception)
    {
        // A TV that has lost an app, or one this launcher may not start, costs a toast at most.
        Log.w(TAG, "cannot open ${entry.packageName}", error)
        Toast.makeText(context, "Can't open ${entry.label}", Toast.LENGTH_SHORT).show()
    }
}
