package me.damon.glasshome.ui

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.Toast
import me.damon.glasshome.R
import me.damon.glasshome.ext.dp
import kotlin.math.max

/** The Inputs dropdown window. The rows themselves come from [InputRows]. */
class InputsMenu(
    private val activity: Activity,
    private val root: ViewGroup
)
{
    fun show(anchor: View)
    {
        val panel = activity.layoutInflater.inflate(R.layout.popup_inputs, root, false)
        val rows = panel.findViewById<LinearLayout>(R.id.rows)
        val popup = buildPopup(anchor, panel)
        InputRows(activity, rows, popup).fill()

        if (rows.childCount == 0)
        {
            Toast.makeText(activity, R.string.no_inputs, Toast.LENGTH_SHORT).show()
            popup.dismiss()
            return
        }

        unfold(anchor, panel, popup)
        rows.getChildAt(0).requestFocus()
    }

    private fun buildPopup(anchor: View, panel: View): PopupWindow
    {
        val popup = PopupWindow(
            panel, max(anchor.width, activity.dp(150f).toInt()), ViewGroup.LayoutParams.WRAP_CONTENT, true
        )
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT)) // needed for Back to dismiss
        popup.isOutsideTouchable = true
        popup.animationStyle = 0
        popup.elevation = 0f
        popup.setOnDismissListener { anchor.requestFocus() }
        return popup
    }

    private fun unfold(anchor: View, panel: View, popup: PopupWindow)
    {
        panel.alpha = 0f
        panel.pivotY = 0f
        panel.scaleY = 0.92f
        panel.translationY = -activity.dp(8f)
        popup.showAsDropDown(anchor, -activity.dp(40f).toInt(), activity.dp(10f).toInt(), Gravity.START)
        panel.animate().alpha(1f).scaleY(1f).translationY(0f).setDuration(220)
            .setInterpolator(android.view.animation.DecelerateInterpolator(1.6f)).start()
    }
}
