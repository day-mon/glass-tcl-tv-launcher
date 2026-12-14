package me.damon.glasshome.ui.settings

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import me.damon.glasshome.GlassHomeApplication
import me.damon.glasshome.R
import me.damon.glasshome.data.settings.RemoteButtons
import me.damon.glasshome.model.home.Appearance
import me.damon.glasshome.model.home.IconStyle
import me.damon.glasshome.model.home.LayoutMode
import me.damon.glasshome.model.home.PillMaterial
import me.damon.glasshome.model.settings.ButtonAction
import me.damon.glasshome.model.settings.persisted
import me.damon.glasshome.ui.RemoteKeys
import me.damon.glasshome.ui.WallpaperBackdrop
import me.damon.glasshome.ui.apps.AppsActivity
import me.damon.glasshome.ui.wallpapers.WallpapersActivity

/**
 * Appearance options, chosen with the remote: Up/Down between rows, Left/Right between the choices
 * in a row, OK to apply. Choices are written to the repository, so the home screen behind this one
 * already agrees when you press Back.
 *
 * The "Remote buttons" section lives in [RemoteButtonRows]; this class wires the screen and owns
 * the key-capture loop that runs while that section is waiting for a press.
 */
class SettingsActivity : ComponentActivity()
{
    private val repository
        get() = (application as GlassHomeApplication).container.homeRepository
    private val remoteButtons: RemoteButtons
        get() = (application as GlassHomeApplication).container.remoteButtons
    private val viewModel: SettingsViewModel by viewModels { SettingsViewModel.factory(repository) }
    private val wallpapers
        get() = (application as GlassHomeApplication).container.wallpaperRepository

    private val views by lazy(LazyThreadSafetyMode.NONE) { SettingsViews(this) }
    private val settingsRows by lazy(LazyThreadSafetyMode.NONE) { SettingsRows(this, views) }
    private val remoteRows by lazy(LazyThreadSafetyMode.NONE) {
        RemoteButtonRows(this, remoteButtons, views) { keyCode -> pickAction(keyCode) }
    }

    private var editingKey = 0

    private val chooseAction = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK)
        {
            result.data?.getStringExtra(ButtonActionActivity.EXTRA_ACTION)?.let { saved ->
                remoteButtons.set(editingKey, ButtonAction.parse(saved))
                remoteRows.render(focusKey = editingKey)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?)
    {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val container = findViewById<LinearLayout>(R.id.rows)
        settingsRows.choiceRow(container, R.string.settings_layout, LayoutMode.entries, { it.layout }) {
            viewModel.setLayout(it)
        }
        settingsRows.choiceRow(container, R.string.settings_material, PillMaterial.entries, { it.material }) {
            viewModel.setMaterial(it)
        }
        settingsRows.choiceRow(container, R.string.settings_icons, IconStyle.entries, { it.icons }) {
            viewModel.setIcons(it)
        }

        settingsRows.actionRow(container, R.string.settings_apps, R.string.settings_manage) {
            startActivity(Intent(this, AppsActivity::class.java))
        }
        settingsRows.actionRow(container, R.string.settings_background, R.string.settings_photos) {
            startActivity(Intent(this, WallpapersActivity::class.java))
        }
        settingsRows.actionRow(container, R.string.settings_diagnostics, R.string.settings_view) {
            startActivity(Intent(this, DiagnosticsActivity::class.java))
        }
        settingsRows.actionRow(container, R.string.settings_system, R.string.settings_open) {
            startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        settingsRows.sectionHeader(container, R.string.settings_section_buttons)
        remoteRows.attach(container)

        val backdrop = WallpaperBackdrop(this, findViewById(R.id.settingsWallpaper), restingAlpha = 0.55f)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                wallpapers.state.collect { backdrop.show(it) }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.appearance.collect { settingsRows.render(it) }
            }
        }

        settingsRows.focusFirst(container)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean
    {
        if (!remoteRows.capturing) return super.dispatchKeyEvent(event)
        if (event.action != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(event)
        when
        {
            event.keyCode == KeyEvent.KEYCODE_BACK -> remoteRows.stopCapture()
            RemoteKeys.mappable(event.keyCode) -> remoteRows.accept(event.keyCode)
            else -> return super.dispatchKeyEvent(event)
        }
        return true
    }

    private fun pickAction(keyCode: Int)
    {
        editingKey = keyCode
        chooseAction.launch(
            Intent(this, ButtonActionActivity::class.java)
                .putExtra(ButtonActionActivity.EXTRA_ACTION, remoteButtons.actionFor(keyCode).persisted())
        )
    }
}
