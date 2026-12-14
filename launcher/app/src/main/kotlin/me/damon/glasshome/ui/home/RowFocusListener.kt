package me.damon.glasshome.ui.home

import android.view.View
import me.damon.glasshome.model.apps.AppEntry

interface RowFocusListener
{
    fun onRowFocused(position: Int, content: View)

    fun onRowHorizontalKey(position: Int, keyCode: Int): Boolean

    fun onRowPickedUp(position: Int)

    fun onRowMoved(position: Int)

    fun onRowDropped(entries: List<AppEntry>)
}
