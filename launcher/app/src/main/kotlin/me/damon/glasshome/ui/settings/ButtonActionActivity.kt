package me.damon.glasshome.ui.settings

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import me.damon.glasshome.GlassHomeApplication
import me.damon.glasshome.R
import me.damon.glasshome.ext.dp
import me.damon.glasshome.model.apps.AppEntry
import me.damon.glasshome.model.settings.ButtonAction
import me.damon.glasshome.model.settings.persisted
import me.damon.glasshome.ui.Motion
import me.damon.glasshome.ui.RemoteKeys

/**
 * Chooses what one captured remote button does. The current action arrives as an extra so the
 * screen opens on it; the choice goes back as a result string, and Settings does the writing.
 */
class ButtonActionActivity : ComponentActivity()
{
    private val repository
        get() = (application as GlassHomeApplication).container.homeRepository

    private val current by lazy { ButtonAction.parse(intent.getStringExtra(EXTRA_ACTION)) }
    private var rendered = false

    override fun onCreate(savedInstanceState: Bundle?)
    {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_button_action)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Apps can be empty when this screen is somehow reached before the scan ran.
                if (repository.state.value.entries.isEmpty()) repository.refresh()
                repository.state.collect { render(it.entries) }
            }
        }
    }

    private fun render(entries: List<AppEntry>)
    {
        val container = findViewById<LinearLayout>(R.id.buttonActionRows)
        container.removeAllViews()

        val options = builtIns() + entries.map { ButtonAction.LaunchApp(it.component) to it.label }
        var focused: View? = null
        options.forEach { (action, label) ->
            val row = row(label, action == current)
            row.setOnClickListener { choose(action) }
            if (action == current) focused = row
            container.addView(row)
        }
        if (!rendered)
        {
            rendered = true
            container.post { (focused ?: container.getChildAt(0))?.requestFocus() }
        }
    }

    private fun builtIns(): List<Pair<ButtonAction, String>> = listOf(
        ButtonAction.None to getString(R.string.button_action_none),
        ButtonAction.Settings to getString(R.string.button_action_settings),
        ButtonAction.Wallpapers to getString(R.string.button_action_wallpapers),
        ButtonAction.Diagnostics to getString(R.string.button_action_diagnostics),
        ButtonAction.CycleLayout to getString(R.string.button_action_layout)
    )

    private fun choose(action: ButtonAction)
    {
        setResult(RESULT_OK, Intent().putExtra(EXTRA_ACTION, action.persisted()))
        finish()
    }

    private fun row(text: String, selected: Boolean) = TextView(this).apply {
        this.text = text
        textSize = 17f
        typeface = resources.getFont(R.font.outfit)
        setTextColor(getColorStateList(R.color.chip_text))
        setBackgroundResource(R.drawable.chip_bg)
        isSelected = selected
        isFocusable = true
        isClickable = true
        setPadding(dp(16f).toInt(), dp(9f).toInt(), dp(16f).toInt(), dp(9f).toInt())
        setOnFocusChangeListener { view, focused ->
            val scale = if (focused) 1.02f else 1f
            view.animate().scaleX(scale).scaleY(scale)
                .setDuration(Motion.duration(this@ButtonActionActivity, 140)).start()
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6f).toInt() }
        // Chips focus on their own, so the label column of Settings does not apply here.
        gravity = Gravity.CENTER_VERTICAL
    }

    companion object
    {
        const val EXTRA_ACTION = "action"

        /** The setting row label for an action, or the app's own name when it launches one. */
        fun labelOf(context: android.content.Context, action: ButtonAction): String = when (action)
        {
            ButtonAction.None -> context.getString(R.string.button_action_none)

            ButtonAction.Settings -> context.getString(R.string.button_action_settings)

            ButtonAction.Wallpapers -> context.getString(R.string.button_action_wallpapers)

            ButtonAction.Diagnostics -> context.getString(R.string.button_action_diagnostics)

            ButtonAction.CycleLayout -> context.getString(R.string.button_action_layout)

            is ButtonAction.LaunchApp -> runCatching {
                context.packageManager.getActivityInfo(action.component, 0).loadLabel(context.packageManager).toString()
            }.getOrDefault(action.component.packageName)
        }
    }
}
