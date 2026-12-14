package me.damon.glasshome.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import me.damon.glasshome.R
import me.damon.glasshome.ext.dp

/**
 * Fills the Inputs popup: HDMI ports with their connection state, then AV inputs and Live TV.
 * [InputsMenu] owns the window, this owns the rows.
 */
class InputRows(
    private val activity: Activity,
    private val rows: LinearLayout,
    private val popup: PopupWindow
)
{
    fun fill()
    {
        addInputs()
        addLiveTv()
    }

    private fun addInputs()
    {
        val manager = activity.getSystemService(Activity.TV_INPUT_SERVICE) as? TvInputManager ?: return
        var sawNonHdmi = false
        for (input in byHdmiFirst(manager))
        {
            val hdmi = input.type == TvInputInfo.TYPE_HDMI
            if (!hdmi && !sawNonHdmi)
            {
                if (rows.childCount > 0) addSeparator()
                sawNonHdmi = true
            }
            addInputRow(manager, input, hdmi)
        }
    }

    /** HDMI ports first, each group alphabetical, so the menu order matches the back of the TV. */
    private fun byHdmiFirst(manager: TvInputManager): List<TvInputInfo> =
        manager.tvInputList
            .filter { it.isPassthroughInput }
            .sortedWith(compareBy({ it.type != TvInputInfo.TYPE_HDMI }, { it.loadLabel(activity).toString() }))

    private fun addInputRow(manager: TvInputManager, input: TvInputInfo, hdmi: Boolean)
    {
        val label = input.loadLabel(activity)?.toString() ?: input.id
        // TVs label some ports "HDMI 1" and others just "1", so fill in what the row is missing.
        val title = if (hdmi && !label.uppercase().contains("HDMI")) "HDMI $label" else label
        val icon = if (hdmi) R.drawable.ic_input else R.drawable.ic_av
        val channel = Intent(Intent.ACTION_VIEW).setDataAndType(
            TvContract.buildChannelUriForPassthroughInput(input.id),
            "vnd.android.cursor.item/channel"
        )
        addRow(icon, title, manager.getInputState(input.id)) { open(channel) }
    }

    private fun addLiveTv()
    {
        val packageName = activity.getString(R.string.live_tv_package).trim()
        if (packageName.isEmpty()) return
        val intent = activity.packageManager.getLeanbackLaunchIntentForPackage(packageName) ?: return

        if (rows.childCount > 0) addSeparator()
        addRow(R.drawable.ic_livetv, activity.getString(R.string.live_tv), -1) { open(intent) }
    }

    private fun addSeparator()
    {
        val line = View(activity)
        line.setBackgroundColor(0x1FFFFFFF)
        val params = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, activity.dp(1f).toInt())
        val vertical = activity.dp(6f).toInt()
        val horizontal = activity.dp(12f).toInt()
        params.setMargins(horizontal, vertical, horizontal, vertical)
        rows.addView(line, params)
    }

    private fun addRow(iconRes: Int, title: String, state: Int, action: () -> Unit)
    {
        val row = activity.layoutInflater.inflate(R.layout.item_input, rows, false)
        row.findViewById<ImageView>(R.id.icon).setImageResource(iconRes)
        row.findViewById<TextView>(R.id.title).text = title
        showState(row, state)
        row.setOnClickListener {
            popup.dismiss()
            action()
        }
        rows.addView(row)
    }

    private fun showState(row: View, state: Int)
    {
        val status = row.findViewById<TextView>(R.id.status)
        val dot = row.findViewById<View>(R.id.dot)
        // This TV reports "standby" for every port whether or not something is plugged in, so only
        // definite states are shown.
        when (state)
        {
            TvInputManager.INPUT_STATE_CONNECTED ->
            {
                status.setText(R.string.connected)
                dot.visibility = View.VISIBLE
            }

            TvInputManager.INPUT_STATE_DISCONNECTED ->
            {
                status.setText(R.string.not_connected)
                dot.visibility = View.GONE
            }

            else ->
            {
                status.visibility = View.GONE
                dot.visibility = View.GONE
            }
        }
    }

    private fun open(intent: Intent)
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

    private companion object
    {
        private const val TAG = "InputsMenu"
    }
}
