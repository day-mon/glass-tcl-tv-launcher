package me.damon.glasshome.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.Log
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import me.damon.glasshome.data.settings.RemoteButtons
import me.damon.glasshome.model.settings.ButtonAction
import me.damon.glasshome.ui.RemoteLongPress
import me.damon.glasshome.ui.settings.DiagnosticsActivity
import me.damon.glasshome.ui.settings.SettingsActivity
import me.damon.glasshome.ui.wallpapers.WallpapersActivity

/**
 * The remote, as the home screen sees it: captured buttons first, then the long press, then the
 * system. A captured button does its action on the press's release; keys the system keeps for
 * itself never arrive, so a mapping simply does not exist for them.
 */
class RemoteInput(
    private val activity: ComponentActivity,
    private val remoteButtons: RemoteButtons,
    private val onCycleLayout: () -> Unit,
    private val onLongPress: () -> Unit
)
{
    private val longPress = RemoteLongPress(onLongPress)

    fun handle(event: KeyEvent): Boolean
    {
        if (runMappedButton(event)) return true
        if (longPress.handle(event)) return true
        return false
    }

    fun open(intent: Intent)
    {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try
        {
            activity.startActivity(intent)
        }
        catch (error: ActivityNotFoundException)
        {
            Log.w(TAG, "nothing handles $intent", error)
            Toast.makeText(activity, "Not available on this TV", Toast.LENGTH_SHORT).show()
        }
    }

    private fun runMappedButton(event: KeyEvent): Boolean
    {
        val action = remoteButtons.actionFor(event.keyCode)
        if (action == ButtonAction.None) return false
        // Swallow the press as well, so nothing else reacts to the button on its way down.
        if (event.action != KeyEvent.ACTION_UP) return true
        perform(action)
        return true
    }

    private fun perform(action: ButtonAction)
    {
        when (action)
        {
            ButtonAction.Settings -> openScreen(SettingsActivity::class.java)
            ButtonAction.Wallpapers -> openScreen(WallpapersActivity::class.java)
            ButtonAction.Diagnostics -> openScreen(DiagnosticsActivity::class.java)
            ButtonAction.CycleLayout -> onCycleLayout()
            is ButtonAction.LaunchApp -> open(Intent().setComponent(action.component))
            ButtonAction.None -> Unit
        }
    }

    private fun openScreen(screen: Class<*>)
    {
        activity.startActivity(Intent(activity, screen))
    }

    private companion object
    {
        private const val TAG = "MainActivity"
    }
}
