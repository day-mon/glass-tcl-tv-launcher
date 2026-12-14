package me.damon.glasshome.ui.home

import android.view.View
import me.damon.glasshome.model.apps.AppEntry

interface AppActionListener
{
    /** A row was chosen; [content] is the row to animate before the intent goes out. */
    fun onAppSelected(entry: AppEntry, content: View)

    fun onAppMenu(entry: AppEntry)
}
