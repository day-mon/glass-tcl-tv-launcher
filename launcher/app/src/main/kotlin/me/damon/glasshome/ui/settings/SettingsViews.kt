package me.damon.glasshome.ui.settings

import android.app.Activity
import android.widget.LinearLayout
import android.widget.TextView
import me.damon.glasshome.R
import me.damon.glasshome.ext.dp
import me.damon.glasshome.ui.Motion

/** The label and chip shapes every settings row is built from. */
class SettingsViews(private val activity: Activity)
{
    fun label(text: String, sizeSp: Float = 13f, spacing: Float = 0.16f, colour: Int = 0x8CFFFFFF.toInt()) =
        TextView(activity).apply {
            this.text = text
            textSize = sizeSp
            letterSpacing = spacing
            setTextColor(colour)
            typeface = activity.resources.getFont(R.font.outfit)
            includeFontPadding = false
        }

    fun chip(text: String, outlined: Boolean = false) = TextView(activity).apply {
        this.text = text
        textSize = 17f
        typeface = activity.resources.getFont(R.font.outfit)
        setTextColor(activity.getColorStateList(R.color.chip_text))
        setBackgroundResource(if (outlined) R.drawable.chip_outline_bg else R.drawable.chip_bg)
        isFocusable = true
        isClickable = true
        setPadding(activity.dp(16f).toInt(), activity.dp(9f).toInt(), activity.dp(16f).toInt(), activity.dp(9f).toInt())
        setOnFocusChangeListener { view, focused ->
            val scale = if (focused) 1.02f else 1f
            view.animate().scaleX(scale).scaleY(scale)
                .setDuration(Motion.duration(activity, 140)).start()
        }
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.marginEnd = activity.dp(10f).toInt()
        layoutParams = params
    }

    /** A label wide enough to line up down the column. */
    fun rowLabel(text: String) = label(text).also { view ->
        view.layoutParams = LinearLayout.LayoutParams(
            activity.dp(180f).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    fun prettify(name: String): String = name.lowercase().replaceFirstChar { it.uppercase() }
}
