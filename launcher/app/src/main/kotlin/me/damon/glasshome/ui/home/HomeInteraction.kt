package me.damon.glasshome.ui.home

import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.recyclerview.widget.RecyclerView
import me.damon.glasshome.R
import me.damon.glasshome.data.home.HomeRepository
import me.damon.glasshome.model.apps.AppEntry
import me.damon.glasshome.ui.AppActions
import me.damon.glasshome.ui.Motion

/**
 * What a row does when the remote touches it: focus, reorder, open, or offer the menu. It owns the
 * adapter so the two listener interfaces it implements have something to talk to.
 */
class HomeInteraction(
    private val activity: ComponentActivity,
    private val viewModel: HomeViewModel,
    private val repository: HomeRepository,
    private val rows: () -> HomeRows
) : RowFocusListener, AppActionListener
{
    val adapter: AppListAdapter by lazy(LazyThreadSafetyMode.NONE) {
        AppListAdapter(activity, this, this)
    }

    private val list: RecyclerView by lazy(LazyThreadSafetyMode.NONE) { activity.findViewById(R.id.appList) }

    override fun onRowFocused(position: Int, content: View)
    {
        rows().focusedRow(position, content)
    }

    override fun onRowHorizontalKey(position: Int, keyCode: Int): Boolean
    {
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)
        {
            activity.findViewById<View>(R.id.btnInputs).requestFocus()
        }
        return true
    }

    override fun onRowPickedUp(position: Int)
    {
        Toast.makeText(activity, R.string.rearranging, Toast.LENGTH_SHORT).show()
    }

    override fun onRowMoved(position: Int)
    {
        rows().focusRow(position)
    }

    override fun onRowDropped(entries: List<AppEntry>)
    {
        viewModel.saveOrder(entries)
        Toast.makeText(activity, R.string.order_saved, Toast.LENGTH_SHORT).show()
    }

    override fun onAppSelected(entry: AppEntry, content: View)
    {
        if (!Motion.enabled(activity))
        {
            AppLauncher.launch(activity, entry)
            return
        }

        // The tile presses in and the list steps back, so the intent has something to land on.
        val press = Motion.duration(activity, 120)
        content.animate().scaleX(0.94f).scaleY(0.94f).setDuration(press).start()
        list.animate().alpha(DIM_ALPHA).setDuration(press).start()
        list.postDelayed({ AppLauncher.launch(activity, entry) }, press)
    }

    override fun onAppMenu(entry: AppEntry)
    {
        AppActions.show(activity, entry, hidden = false) { shouldHide ->
            repository.setAppHidden(entry.packageName, shouldHide)
            list.post { rows().focusLastRow() }
        }
    }

    /** The long press on a row starts a reorder. */
    fun pickUpFocusedRow()
    {
        val position = rowPositionOf(activity.currentFocus)
        if (position != RecyclerView.NO_POSITION) adapter.reorder.pickUp(position)
    }

    private companion object
    {
        /** How far the list steps back while an app is launching. */
        private const val DIM_ALPHA = 0.82f
    }
}
