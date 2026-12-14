package me.damon.glasshome.ui.settings

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import me.damon.glasshome.R
import me.damon.glasshome.ext.dp
import me.damon.glasshome.model.home.Appearance

/** Builds the settings rows: a title on the left, chips on the right. */
class SettingsRows(
    private val activity: Activity,
    private val views: SettingsViews
)
{
    private val chipRows = mutableListOf<ChipRow>()
    private var firstChip: View? = null

    /** A row that picks one value out of [options]. */
    fun <T : Enum<T>> choiceRow(
        container: LinearLayout,
        titleRes: Int,
        options: List<T>,
        current: (Appearance) -> T,
        onChoose: (T) -> Unit
    )
    {
        val block = row()
        block.addView(views.rowLabel(activity.getString(titleRes)))

        val strip = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            // Room for the focus pop, which would otherwise be clipped at the top.
            setPadding(
                activity.dp(4f).toInt(), activity.dp(8f).toInt(), activity.dp(8f).toInt(), activity.dp(8f).toInt()
            )
            clipChildren = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val chips = LinkedHashMap<T, TextView>()
        options.forEach { option ->
            val chip = views.chip(views.prettify(option.name))
            chip.setOnClickListener { onChoose(option) }
            chips[option] = chip
            strip.addView(chip)
        }

        chipRows += ChipRow({ current(it) }, chips.entries.map { it.key as Enum<*> to it.value })
        firstChip = firstChip ?: chips.values.firstOrNull()
        block.addView(strip)
        container.addView(block)
    }

    /** A row that opens something else, rather than choosing a value in place. */
    fun actionRow(container: LinearLayout, titleRes: Int, chipRes: Int, onClick: () -> Unit)
    {
        val block = row()
        block.addView(views.rowLabel(activity.getString(titleRes)))
        block.addView(
            LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(activity.dp(4f).toInt(), activity.dp(8f).toInt(), 0, activity.dp(8f).toInt())
                clipChildren = false
                clipToPadding = false
                addView(views.chip(activity.getString(chipRes), outlined = true).also { view ->
                    view.setOnClickListener { onClick() }
                })
            }
        )
        container.addView(block)
    }

    fun sectionHeader(container: LinearLayout, titleRes: Int)
    {
        container.addView(views.label(activity.getString(titleRes).uppercase(), spacing = 0.18f).apply {
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = activity.dp(26f).toInt() }
        })
    }

    /** Puts focus on the first chip, once the rows have been laid out. */
    fun focusFirst(container: View)
    {
        container.post { firstChip?.requestFocus() }
    }

    fun render(appearance: Appearance)
    {
        chipRows.forEach { row ->
            val current = row.current(appearance)
            row.chips.forEach { (value, chip) -> chip.isSelected = value == current }
        }
    }

    private fun row(): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, 0, 0, activity.dp(ROW_GAP_DP).toInt())
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
        clipToPadding = false
    }

    private companion object
    {
        private const val ROW_GAP_DP = 13f
    }

    private class ChipRow(
        val current: (Appearance) -> Enum<*>,
        val chips: List<Pair<Enum<*>, TextView>>
    )
}
