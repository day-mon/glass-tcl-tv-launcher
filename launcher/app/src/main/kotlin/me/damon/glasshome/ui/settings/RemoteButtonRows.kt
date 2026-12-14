package me.damon.glasshome.ui.settings

import android.app.Activity
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import me.damon.glasshome.R
import me.damon.glasshome.data.settings.RemoteButtons
import me.damon.glasshome.ext.dp
import me.damon.glasshome.model.settings.ButtonAction
import me.damon.glasshome.ui.RemoteKeys

/**
 * The "Remote buttons" section: OK on "Add", then press a button on the remote; whatever keycode
 * arrives gets a row where its action is chosen. Buttons the system keeps for itself (power,
 * volume, and on some models YouTube) never arrive, so they cannot be captured.
 */
class RemoteButtonRows(
    private val activity: Activity,
    private val remoteButtons: RemoteButtons,
    private val views: SettingsViews,
    private val onPickAction: (keyCode: Int) -> Unit
)
{
    private val rows = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        clipChildren = false
        clipToPadding = false
    }
    private val actionChips = mutableMapOf<Int, TextView>()
    private var addButton: TextView? = null
    private var waiting = false

    val capturing: Boolean get() = waiting

    fun attach(container: LinearLayout)
    {
        container.addView(captureRow())
        container.addView(rows)
        render()
    }

    fun render(focusKey: Int? = null)
    {
        rows.removeAllViews()
        actionChips.clear()
        remoteButtons.read().forEach { (keyCode, action) -> rows.addView(buttonRow(keyCode, action)) }
        focusKey?.let { key -> rows.post { actionChips[key]?.requestFocus() } }
    }

    fun beginCapture()
    {
        waiting = true
        addButton?.text = activity.getString(R.string.settings_button_press)
    }

    fun stopCapture()
    {
        waiting = false
        addButton?.text = activity.getString(R.string.settings_button_add)
    }

    /** A new button starts as "do nothing" so the row exists; OK on its chip picks an action. */
    fun accept(keyCode: Int)
    {
        stopCapture()
        if (remoteButtons.has(keyCode))
        {
            toast(R.string.settings_button_exists)
            render(focusKey = keyCode)
            return
        }
        remoteButtons.set(keyCode, ButtonAction.None)
        render(focusKey = keyCode)
        toast(R.string.settings_button_captured)
    }

    private fun captureRow(): LinearLayout
    {
        val block = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        block.addView(views.rowLabel(activity.getString(R.string.settings_button_new)))
        val captureChip = views.chip(activity.getString(R.string.settings_button_add), outlined = true).also { view ->
            view.setOnClickListener { if (waiting) stopCapture() else beginCapture() }
        }
        addButton = captureChip
        block.addView(
            LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(activity.dp(4f).toInt(), activity.dp(8f).toInt(), 0, activity.dp(8f).toInt())
                clipChildren = false
                clipToPadding = false
                addView(captureChip)
            }
        )
        return block
    }

    private fun buttonRow(keyCode: Int, action: ButtonAction): LinearLayout
    {
        val block = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, activity.dp(ROW_GAP_DP).toInt())
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        block.addView(views.rowLabel(RemoteKeys.name(keyCode)))

        val strip = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(activity.dp(4f).toInt(), activity.dp(8f).toInt(), 0, activity.dp(8f).toInt())
            clipChildren = false
            clipToPadding = false
        }
        val actionChip = views.chip(ButtonActionActivity.labelOf(activity, action)).also { view ->
            view.setOnClickListener { onPickAction(keyCode) }
        }
        actionChips[keyCode] = actionChip
        strip.addView(actionChip)
        strip.addView(views.chip(activity.getString(R.string.settings_button_remove), outlined = true).also { view ->
            view.setOnClickListener {
                remoteButtons.remove(keyCode)
                render()
            }
        })
        block.addView(strip)
        return block
    }

    private fun toast(message: Int)
    {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
    }

    private companion object
    {
        private const val ROW_GAP_DP = 13f
    }
}
