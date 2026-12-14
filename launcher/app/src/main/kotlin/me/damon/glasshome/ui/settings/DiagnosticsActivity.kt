package me.damon.glasshome.ui.settings

import android.os.Bundle
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import me.damon.glasshome.GlassHomeApplication
import me.damon.glasshome.R
import me.damon.glasshome.model.diagnostics.SystemStats

/**
 * What the TV is doing right now: storage, memory and CPU, read once a second while this screen is
 * open. Useful on a set whose CPU is shared with services the remote cannot switch off.
 */
class DiagnosticsActivity : ComponentActivity()
{
    private val reader
        get() = (application as GlassHomeApplication).container.systemStatsReader
    private val viewModel: DiagnosticsViewModel by viewModels { DiagnosticsViewModel.factory(reader) }
    private val rows by lazy(LazyThreadSafetyMode.NONE) { DiagnosticsRows(this) }

    private val storage by lazy(LazyThreadSafetyMode.NONE) {
        rows.row(findViewById(R.id.rows), R.string.diagnostics_storage, withBar = true)
    }
    private val memory by lazy(LazyThreadSafetyMode.NONE) {
        rows.row(findViewById(R.id.rows), R.string.diagnostics_memory, withBar = true)
    }
    private val cpu by lazy(LazyThreadSafetyMode.NONE) {
        rows.row(findViewById(R.id.rows), R.string.diagnostics_cpu, withBar = false)
    }
    private val launcher by lazy(LazyThreadSafetyMode.NONE) {
        rows.row(findViewById(R.id.rows), R.string.diagnostics_launcher, withBar = false)
    }
    private val uptime by lazy(LazyThreadSafetyMode.NONE) {
        rows.row(findViewById(R.id.rows), R.string.diagnostics_uptime, withBar = false)
    }

    override fun onCreate(savedInstanceState: Bundle?)
    {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_diagnostics)
        // Builds every row once, in order.
        listOf(storage, memory, cpu, launcher, uptime)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.stats.collect { render(it) }
            }
        }
    }

    private fun render(stats: SystemStats)
    {
        storage.show(
            value = getString(
                R.string.diagnostics_used_of, rows.size(stats.storageUsedBytes), rows.size(stats.storageTotalBytes)
            ),
            detail = getString(R.string.diagnostics_free, rows.size(stats.storageFreeBytes)),
            fraction = stats.storageUsedFraction
        )
        memory.show(
            value = getString(
                R.string.diagnostics_used_of, rows.size(stats.memoryUsedBytes), rows.size(stats.memoryTotalBytes)
            ),
            detail = getString(R.string.diagnostics_free, rows.size(stats.memoryFreeBytes)),
            fraction = stats.memoryUsedFraction
        )
        cpu.show(
            value = getString(R.string.diagnostics_percent, stats.cpuPercent.toInt()),
            detail = stats.loadAverage?.let { getString(R.string.diagnostics_load, it) }
                ?: getString(R.string.diagnostics_load_hidden)
        )
        launcher.show(
            value = rows.size(stats.appMemoryBytes),
            detail = getString(R.string.diagnostics_launcher_detail)
        )
        uptime.show(value = duration(stats.uptimeMillis), detail = getString(R.string.diagnostics_uptime_detail))
    }

    private fun duration(millis: Long): String
    {
        val minutes = millis / MILLIS_PER_MINUTE
        val hours = minutes / MINUTES_PER_HOUR
        val days = hours / HOURS_PER_DAY
        return when
        {
            days > 0 -> getString(R.string.diagnostics_days, days, hours % HOURS_PER_DAY)
            hours > 0 -> getString(R.string.diagnostics_hours, hours, minutes % MINUTES_PER_HOUR)
            else -> getString(R.string.diagnostics_minutes, minutes)
        }
    }

    private companion object
    {
        private const val MILLIS_PER_MINUTE = 60_000
        private const val MINUTES_PER_HOUR = 60
        private const val HOURS_PER_DAY = 24
    }
}
