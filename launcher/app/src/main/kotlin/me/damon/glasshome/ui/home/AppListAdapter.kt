package me.damon.glasshome.ui.home

import android.content.Context
import android.os.Trace
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import me.damon.glasshome.R
import me.damon.glasshome.model.apps.AppEntry
import me.damon.glasshome.model.home.Appearance
import me.damon.glasshome.model.home.IconStyle
import me.damon.glasshome.model.home.LayoutMode
import me.damon.glasshome.ui.IconLibrary

private const val ALPHA_LABEL_IDLE = 0.44f
private const val ALPHA_ICON_IDLE = 0.50f
private const val ALPHA_MONOGRAM_IDLE = 0.38f

/**
 * Renders the entries the repository hands over. It never reads storage itself: appearance and the
 * list arrive from the activity, which collects them from the view model.
 */
class AppListAdapter(
    private val context: Context,
    private val focus: RowFocusListener,
    private val actions: AppActionListener
) : RecyclerView.Adapter<AppListAdapter.Holder>()
{
    internal var entries: List<AppEntry> = emptyList()
    private var appearance = Appearance()

    private val icons = RowIcons(context)

    /** Long press to pick a row up, d-pad to move it, OK to drop it. */
    val reorder: RowReorder by lazy(LazyThreadSafetyMode.NONE) { RowReorder(this) }

    internal val focusListener: RowFocusListener get() = focus

    fun submit(list: List<AppEntry>)
    {
        if (entries == list) return
        entries = list
        notifyDataSetChanged()
    }

    fun applyLook(value: Appearance)
    {
        if (appearance == value) return
        // A material change is drawn by the pill alone; rebinding rows for it would be wasted work.
        val relayout = appearance.layout != value.layout || appearance.icons != value.icons
        appearance = value
        if (!relayout) return
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int = appearance.layout.ordinal

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder
    {
        val layout = if (LayoutMode.entries[viewType] == LayoutMode.DOCK) R.layout.item_dock else R.layout.item_app
        return Holder(LayoutInflater.from(parent.context).inflate(layout, parent, false), this)
    }

    override fun onBindViewHolder(holder: Holder, position: Int)
    {
        Trace.beginSection("glasshome:bind")
        val entry = entries[position]
        holder.label.text = entry.label

        val showIcons = appearance.icons == IconStyle.GLYPHS
        val drawable = if (showIcons) icons.of(entry) else null
        holder.icon.visibility = if (drawable != null) View.VISIBLE else View.GONE
        holder.icon.setImageDrawable(drawable)
        holder.sizedIcon(IconLibrary.isWordmark(entry.packageName))

        holder.monogram.visibility = if (showIcons && drawable == null) View.VISIBLE else View.GONE
        holder.monogram.text = entry.label.take(1).uppercase()

        holder.setFocused(holder.content.hasFocus())
        holder.content.setOnClickListener { view ->
            if (reorder.moving) reorder.drop() else actions.onAppSelected(entry, view)
        }
        Trace.endSection()
    }

    override fun getItemCount(): Int = entries.size

    /** Loads and masks every icon ahead of time, so binding a row only ever reads the cache. */
    fun warm(list: List<AppEntry>)
    {
        if (appearance.icons != IconStyle.GLYPHS) return
        icons.warm(list)
    }

    /** Rebinds the rows so freshly warmed icons appear, without resetting the list. */
    fun refreshIcons()
    {
        if (itemCount > 0) notifyItemRangeChanged(0, itemCount)
    }

    fun entryAt(position: Int): AppEntry? = entries.getOrNull(position)

    class Holder(
        view: View,
        private val adapter: AppListAdapter
    ) : RecyclerView.ViewHolder(view)
    {
        val content: View = view.findViewById(R.id.content)
        val icon: ImageView = view.findViewById(R.id.icon)
        val monogram: TextView = view.findViewById(R.id.monogram)
        val label: TextView = view.findViewById(R.id.label)

        private val square: Int = view.resources.getDimensionPixelSize(R.dimen.icon_size)

        init
        {
            content.setOnKeyListener { _, keyCode, event -> handleKey(keyCode, event) }
            content.setOnFocusChangeListener { focusedView, focused ->
                setFocused(focused)
                if (focused) reportFocus(focusedView)
            }
        }

        /** Wordmarks are wide and short, so they get a wider box than the square marks. */
        fun sizedIcon(wordmark: Boolean)
        {
            val width = if (wordmark) (square * 1.7f).toInt() else square
            val params = icon.layoutParams
            if (params.width != width)
            {
                params.width = width
                icon.layoutParams = params
            }
        }

        fun setFocused(focused: Boolean)
        {
            label.animate().alpha(if (focused) 1f else ALPHA_LABEL_IDLE).setDuration(160).start()
            icon.animate().alpha(if (focused) 1f else ALPHA_ICON_IDLE).setDuration(160).start()
            monogram.animate().alpha(if (focused) 1f else ALPHA_MONOGRAM_IDLE).setDuration(160).start()
        }

        /** Focus can arrive before the row has been measured; report it once the size is known. */
        private fun reportFocus(focusedView: View)
        {
            focusedView.post { if (focusedView.hasFocus()) notifyFocused(focusedView) }
        }

        private fun notifyFocused(focusedView: View)
        {
            val position = bindingAdapterPosition
            if (position != RecyclerView.NO_POSITION) adapter.focusListener.onRowFocused(position, focusedView)
        }

        private fun handleKey(keyCode: Int, event: KeyEvent): Boolean
        {
            val position = bindingAdapterPosition
            if (position == RecyclerView.NO_POSITION) return false
            val down = event.action == KeyEvent.ACTION_DOWN
            if (keyCode == KeyEvent.KEYCODE_MENU && !adapter.reorder.moving)
            {
                if (!down) adapter.entryAt(position)?.let { adapter.actions.onAppMenu(it) }
                return true
            }
            if (adapter.reorder.moving) return moveKey(position, keyCode, down)
            return horizontalKey(position, keyCode, down)
        }

        /** While a row is picked up the d-pad reorders instead of moving focus. */
        private fun moveKey(position: Int, keyCode: Int, down: Boolean): Boolean = when (keyCode)
        {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_LEFT ->
            {
                if (down) adapter.reorder.move(position, -1)
                true
            }

            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT ->
            {
                if (down) adapter.reorder.move(position, 1)
                true
            }

            // Drop on release and swallow both halves, so finishing a move does not open the app.
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
            {
                if (!down) adapter.reorder.drop()
                true
            }

            else -> false
        }

        /** The dock owns Left/Right; only the list hands them to the corner links. */
        private fun horizontalKey(position: Int, keyCode: Int, down: Boolean): Boolean
        {
            if (adapter.appearance.layout != LayoutMode.LIST) return false
            if (!down) return false
            if (keyCode != KeyEvent.KEYCODE_DPAD_LEFT && keyCode != KeyEvent.KEYCODE_DPAD_RIGHT) return false
            return adapter.focusListener.onRowHorizontalKey(position, keyCode)
        }
    }
}

/** Maps the focused [content] view back to its adapter position. */
fun rowPositionOf(view: View?): Int
{
    val row = view?.parent as? View ?: return RecyclerView.NO_POSITION
    val list = row.parent as? RecyclerView ?: return RecyclerView.NO_POSITION
    return list.getChildViewHolder(row).bindingAdapterPosition
}
