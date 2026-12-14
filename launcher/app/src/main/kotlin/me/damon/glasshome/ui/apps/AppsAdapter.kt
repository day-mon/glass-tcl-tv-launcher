package me.damon.glasshome.ui.apps

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import me.damon.glasshome.R
import me.damon.glasshome.model.apps.AppEntry
import me.damon.glasshome.model.home.HomeState

/** Every user-manageable app, including the ones hidden from home. */
class AppsAdapter(
    private val onActions: (AppEntry, Boolean) -> Unit
) : RecyclerView.Adapter<AppsAdapter.Holder>()
{
    private var entries: List<AppEntry> = emptyList()
    private var hidden: Set<String> = emptySet()

    fun submit(state: HomeState)
    {
        entries = state.allEntries
        hidden = state.hiddenPackages
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = entries.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_manage_app, parent, false)
    )

    override fun onBindViewHolder(holder: Holder, position: Int)
    {
        val entry = entries[position]
        val isHidden = entry.packageName in hidden
        holder.label.text = entry.label
        holder.status.setText(if (isHidden) R.string.apps_hidden else R.string.apps_visible)
        holder.itemView.isSelected = isHidden
        holder.itemView.setOnClickListener { onActions(entry, isHidden) }
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view)
    {
        val label: TextView = view.findViewById(R.id.appLabel)
        val status: TextView = view.findViewById(R.id.appStatus)
    }
}
