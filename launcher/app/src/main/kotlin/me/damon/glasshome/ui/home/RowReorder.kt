package me.damon.glasshome.ui.home

import androidx.recyclerview.widget.RecyclerView
import me.damon.glasshome.ext.move

/** Long press picks a row up, the d-pad moves it, OK drops it. */
class RowReorder(private val adapter: AppListAdapter)
{
    var moving: Boolean = false
        private set

    fun pickUp(position: Int)
    {
        if (position == RecyclerView.NO_POSITION || moving) return
        moving = true
        adapter.focusListener.onRowPickedUp(position)
    }

    fun drop()
    {
        if (!moving) return
        moving = false
        adapter.focusListener.onRowDropped(adapter.entries)
    }

    fun move(position: Int, direction: Int)
    {
        val list = adapter.entries.toMutableList()
        val target = (position + direction).coerceIn(0, list.lastIndex)
        if (!list.move(position, target)) return

        adapter.entries = list
        adapter.notifyItemMoved(position, target)
        adapter.focusListener.onRowMoved(target)
    }
}
