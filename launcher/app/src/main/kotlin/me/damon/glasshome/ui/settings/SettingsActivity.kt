package me.damon.glasshome.ui.settings

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import me.damon.glasshome.GlassHomeApplication
import me.damon.glasshome.R
import me.damon.glasshome.data.RemoteButtons
import me.damon.glasshome.ext.dp
import me.damon.glasshome.model.Appearance
import me.damon.glasshome.model.ButtonAction
import me.damon.glasshome.model.persisted
import me.damon.glasshome.model.IconStyle
import me.damon.glasshome.model.LayoutMode
import me.damon.glasshome.model.PillMaterial
import me.damon.glasshome.ui.Motion
import me.damon.glasshome.ui.RemoteKeys
import me.damon.glasshome.ui.WallpaperBackdrop
import me.damon.glasshome.ui.wallpapers.WallpapersActivity

/**
 * Appearance options, chosen with the remote: Up/Down between rows, Left/Right between the choices
 * in a row, OK to apply. Choices are written to the repository, so the home screen behind this one
 * already agrees when you press Back.
 *
 * The "Remote buttons" section captures extra remote keys: OK on "Add", then press the button on
 * the remote; whatever keycode arrives gets a row where its action is chosen. Buttons the system
 * keeps for itself (power, volume, and on some models YouTube) never arrive, so they cannot be
 * captured — the screen simply stays waiting.
 */
class SettingsActivity : ComponentActivity()
{
    private val repository
        get() = (application as GlassHomeApplication).container.homeRepository
    private val remoteButtons
        get() = (application as GlassHomeApplication).container.remoteButtons
    private val viewModel: SettingsViewModel by viewModels { SettingsViewModel.factory(repository) }
    private val wallpapers
        get() = (application as GlassHomeApplication).container.wallpaperRepository

    private val chipRows = mutableListOf<ChipRow>()
    private var firstChip: View? = null

    private lateinit var buttonRows: LinearLayout
    private lateinit var addButton: TextView
    private val actionChips = mutableMapOf<Int, TextView>()
    private var capturing = false
    private var editingKey = 0

    private val chooseAction = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK)
        {
            result.data?.getStringExtra(ButtonActionActivity.EXTRA_ACTION)?.let { saved ->
                remoteButtons.set(editingKey, ButtonAction.parse(saved))
                renderButtonRows(focusKey = editingKey)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?)
    {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val container = findViewById<LinearLayout>(R.id.rows)
        addRow(container, R.string.settings_layout, LayoutMode.entries, { it.layout }) { viewModel.setLayout(it) }
        addRow(container, R.string.settings_material, PillMaterial.entries, { it.material }) { viewModel.setMaterial(it) }
        addRow(container, R.string.settings_icons, IconStyle.entries, { it.icons }) { viewModel.setIcons(it) }

        addSectionHeader(container, R.string.settings_section_buttons)
        addCaptureRow(container)
        buttonRows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        container.addView(buttonRows)
        renderButtonRows()

        addActionRow(container, R.string.settings_background, R.string.settings_photos) {
            startActivity(Intent(this, WallpapersActivity::class.java))
        }
        addActionRow(container, R.string.settings_diagnostics, R.string.settings_view) {
            startActivity(Intent(this, DiagnosticsActivity::class.java))
        }
        addActionRow(container, R.string.settings_system, R.string.settings_open) {
            startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        val backdrop = WallpaperBackdrop(this, findViewById(R.id.settingsWallpaper), restingAlpha = 0.55f)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                wallpapers.state.collect { backdrop.show(it) }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.appearance.collect { render(it) }
            }
        }

        container.post { firstChip?.requestFocus() }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean
    {
        if (capturing && event.action == KeyEvent.ACTION_DOWN)
        {
            when
            {
                event.keyCode == KeyEvent.KEYCODE_BACK -> stopCapture()
                RemoteKeys.mappable(event.keyCode) -> capture(event.keyCode)
                else -> return super.dispatchKeyEvent(event)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun startCapture()
    {
        capturing = true
        addButton.text = getString(R.string.settings_button_press)
    }

    private fun stopCapture()
    {
        capturing = false
        addButton.text = getString(R.string.settings_button_add)
    }

    private fun capture(keyCode: Int)
    {
        capturing = false
        addButton.text = getString(R.string.settings_button_add)
        if (remoteButtons.has(keyCode))
        {
            toast(R.string.settings_button_exists)
            renderButtonRows(focusKey = keyCode)
            return
        }
        // A new button starts as "do nothing" so the row exists; OK on its chip picks an action.
        remoteButtons.set(keyCode, ButtonAction.None)
        renderButtonRows(focusKey = keyCode)
        toast(R.string.settings_button_captured)
    }

    private fun renderButtonRows(focusKey: Int? = null)
    {
        buttonRows.removeAllViews()
        actionChips.clear()
        remoteButtons.read().forEach { (keyCode, action) ->
            val block = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 0, 0, dp(ROW_GAP_DP).toInt())
                gravity = Gravity.CENTER_VERTICAL
                clipChildren = false
                clipToPadding = false
            }
            block.addView(label(RemoteKeys.name(keyCode), 13f, 0.16f, 0x8CFFFFFF.toInt()).also { view ->
                view.layoutParams = LinearLayout.LayoutParams(dp(180f).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
            })

            val strip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4f).toInt(), dp(8f).toInt(), 0, dp(8f).toInt())
                clipChildren = false
                clipToPadding = false
            }

            val actionChip = chip(ButtonActionActivity.labelOf(this, action)).also { view ->
                view.setOnClickListener {
                    editingKey = keyCode
                    chooseAction.launch(
                        Intent(this, ButtonActionActivity::class.java)
                            .putExtra(ButtonActionActivity.EXTRA_ACTION, remoteButtons.actionFor(keyCode).persisted())
                    )
                }
            }
            actionChips[keyCode] = actionChip
            strip.addView(actionChip)
            strip.addView(chip(getString(R.string.settings_button_remove), outlined = true).also { view ->
                view.setOnClickListener {
                    remoteButtons.remove(keyCode)
                    renderButtonRows()
                }
            })
            block.addView(strip)
            buttonRows.addView(block)
        }
        focusKey?.let { key -> buttonRows.post { actionChips[key]?.requestFocus() } }
    }

    private fun addCaptureRow(container: LinearLayout)
    {
        val block = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        block.addView(label(getString(R.string.settings_button_new), 13f, 0.16f, 0x8CFFFFFF.toInt()).also { view ->
            view.layoutParams = LinearLayout.LayoutParams(dp(180f).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
        })

        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4f).toInt(), dp(8f).toInt(), 0, dp(8f).toInt())
            clipChildren = false
            clipToPadding = false
        }
        addButton = chip(getString(R.string.settings_button_add), outlined = true).also { view ->
            view.setOnClickListener { if (capturing) stopCapture() else startCapture() }
        }
        strip.addView(addButton)
        block.addView(strip)
        container.addView(block)
    }

    private fun addSectionHeader(container: LinearLayout, titleRes: Int)
    {
        container.addView(TextView(this).apply {
            text = getString(titleRes).uppercase()
            textSize = 12f
            letterSpacing = 0.18f
            setTextColor(0x8CFFFFFF.toInt())
            typeface = resources.getFont(R.font.outfit)
            includeFontPadding = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(26f).toInt() }
        })
    }

    private fun render(appearance: Appearance)
    {
        chipRows.forEach { row ->
            val current = row.current(appearance)
            row.chips.forEach { (value, chip) -> chip.isSelected = value == current }
        }
    }

    private fun <T : Enum<T>> addRow(
        container: LinearLayout,
        titleRes: Int,
        options: List<T>,
        current: (Appearance) -> T,
        onChoose: (T) -> Unit
    )
    {
        val block = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(ROW_GAP_DP).toInt())
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        block.addView(label(getString(titleRes), 13f, 0.16f, 0x8CFFFFFF.toInt()).also { view ->
            view.layoutParams = LinearLayout.LayoutParams(dp(180f).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
        })

        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            // Room for the focus pop, which would otherwise be clipped at the top.
            setPadding(dp(4f).toInt(), dp(8f).toInt(), dp(8f).toInt(), dp(8f).toInt())
            clipChildren = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val chips = LinkedHashMap<T, TextView>()
        options.forEach { option ->
            val chip = chip(prettify(option.name))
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
    private fun addActionRow(container: LinearLayout, titleRes: Int, chipRes: Int, onClick: () -> Unit)
    {
        val block = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        block.addView(label(getString(titleRes), 13f, 0.16f, 0x8CFFFFFF.toInt()).also { view ->
            view.layoutParams = LinearLayout.LayoutParams(dp(180f).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
        })

        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4f).toInt(), dp(8f).toInt(), 0, dp(8f).toInt())
            clipChildren = false
            clipToPadding = false
        }
        strip.addView(chip(getString(chipRes), outlined = true).also { view ->
            view.setOnClickListener { onClick() }
        })
        block.addView(strip)
        container.addView(block)
    }

    private fun label(text: String, sizeSp: Float, spacing: Float, colour: Int) = TextView(this).apply {
        this.text = text
        textSize = sizeSp
        letterSpacing = spacing
        setTextColor(colour)
        typeface = resources.getFont(R.font.outfit)
        includeFontPadding = false
    }

    private fun chip(text: String, outlined: Boolean = false) = TextView(this).apply {
        this.text = text
        textSize = 17f
        typeface = resources.getFont(R.font.outfit)
        setTextColor(getColorStateList(R.color.chip_text))
        setBackgroundResource(if (outlined) R.drawable.chip_outline_bg else R.drawable.chip_bg)
        isFocusable = true
        isClickable = true
        setPadding(dp(16f).toInt(), dp(9f).toInt(), dp(16f).toInt(), dp(9f).toInt())
        setOnFocusChangeListener { view, focused ->
            val scale = if (focused) 1.02f else 1f
            view.animate().scaleX(scale).scaleY(scale)
                .setDuration(Motion.duration(this@SettingsActivity, 140)).start()
        }
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.marginEnd = dp(10f).toInt()
        layoutParams = params
    }

    private fun toast(message: Int)
    {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun prettify(name: String): String = name.lowercase().replaceFirstChar { it.uppercase() }

    private companion object
    {
        private const val ROW_GAP_DP = 13f
    }

    private class ChipRow(
        val current: (Appearance) -> Enum<*>,
        val chips: List<Pair<Enum<*>, TextView>>
    )
}
