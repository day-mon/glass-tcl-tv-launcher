package me.damon.glasshome.ui.settings

import android.text.format.Formatter
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import me.damon.glasshome.R
import me.damon.glasshome.ext.dp

/**
 * The rows of the diagnostics screen: a label on the left, a big value and a detail line on the
 * right, and a bar under the two that have a fraction to show.
 */
class DiagnosticsRows(private val activity: ComponentActivity)
{
    fun row(container: LinearLayout, titleRes: Int, withBar: Boolean): StatRow
    {
        val block = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, activity.dp(ROW_GAP_DP).toInt())
        }
        val value = valueView()
        val detail = detailView()
        val bar = if (withBar) bar() else null

        block.addView(labelView(titleRes))
        block.addView(
            LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(value)
                addView(detail)
                bar?.let { addView(it) }
            }
        )
        container.addView(block)
        return StatRow(value, detail, bar)
    }

    /** Storage and memory both read as "used of total" plus a free line. */
    fun size(bytes: Long): String = Formatter.formatFileSize(activity, bytes)

    private fun labelView(titleRes: Int) = TextView(activity).apply {
        text = activity.getString(titleRes)
        textSize = 13f
        letterSpacing = 0.16f
        setTextColor(0x8CFFFFFF.toInt())
        typeface = activity.resources.getFont(R.font.outfit)
        includeFontPadding = false
        layoutParams = LinearLayout.LayoutParams(
            activity.dp(LABEL_WIDTH_DP).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    private fun valueView() = TextView(activity).apply {
        textSize = 24f
        setTextColor(0xF2FFFFFF.toInt())
        typeface = activity.resources.getFont(R.font.outfit)
        fontVariationSettings = "'wght' 350"
        includeFontPadding = false
        fontFeatureSettings = "tnum"
    }

    private fun detailView() = TextView(activity).apply {
        textSize = 13f
        setTextColor(0x99FFFFFF.toInt())
        typeface = activity.resources.getFont(R.font.outfit)
        includeFontPadding = false
        setPadding(0, activity.dp(4f).toInt(), 0, 0)
    }

    private fun bar() = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = PERCENT_STEPS
        progressTintList = android.content.res.ColorStateList.valueOf(0xE6FFFFFF.toInt())
        progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0x33FFFFFF.toInt())
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, activity.dp(3f).toInt()
        ).apply { topMargin = activity.dp(9f).toInt() }
    }

    class StatRow(
        private val value: TextView,
        private val detail: TextView,
        private val bar: ProgressBar?
    )
    {
        fun show(value: String, detail: String, fraction: Float = 0f)
        {
            // Re-setting identical text costs a measure pass on every tick, and CPU load changes by
            // the percent, so most ticks have nothing to say.
            if (this.value.text != value) this.value.text = value
            if (this.detail.text != detail) this.detail.text = detail
            val progress = (fraction * PERCENT_STEPS).toInt().coerceIn(0, PERCENT_STEPS)
            if (bar != null && bar.progress != progress) bar.progress = progress
        }
    }

    private companion object
    {
        private const val ROW_GAP_DP = 16f
        private const val LABEL_WIDTH_DP = 200f
        private const val PERCENT_STEPS = 1000
    }
}
