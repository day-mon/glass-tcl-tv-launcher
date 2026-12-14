package me.damon.glasshome.ui.wallpapers

import android.content.Intent
import android.view.View
import android.widget.TextView
import me.damon.glasshome.R
import me.damon.glasshome.data.wallpaper.WallpaperRepository
import me.damon.glasshome.model.wallpaper.AlbumSlot
import me.damon.glasshome.model.wallpaper.DEVICE_ALBUM_ID
import me.damon.glasshome.model.wallpaper.ShuffleInterval
import me.damon.glasshome.model.wallpaper.WallpaperState
import me.damon.glasshome.ui.photos.PhotoManagerActivity

/** The album, shuffle and photo buttons above the wallpaper grid. */
class WallpaperControls(
    private val activity: android.app.Activity,
    private val repository: WallpaperRepository
)
{
    private val text = WallpaperText(activity)

    fun bind()
    {
        button(R.id.album).setOnClickListener { cycleAlbum(AlbumSlot.SELECTED) }
        button(R.id.dayAlbum).setOnClickListener { cycleAlbum(AlbumSlot.DAY) }
        button(R.id.eveningAlbum).setOnClickListener { cycleAlbum(AlbumSlot.EVENING) }
        button(R.id.albumSchedule).setOnClickListener {
            repository.albums.setByTime(!repository.state.value.albumsByTime)
        }
        button(R.id.shuffle).setOnClickListener {
            repository.setShuffle(!repository.state.value.shuffle)
        }
        button(R.id.shuffleInterval).setOnClickListener { cycleInterval() }
        button(R.id.hidePhoto).setOnClickListener { repository.hideCurrent() }
        button(R.id.restorePhotos).setOnClickListener { repository.albums.restoreHidden() }
        button(R.id.photoManager).setOnClickListener {
            activity.startActivity(Intent(activity, PhotoManagerActivity::class.java))
        }
    }

    fun render(state: WallpaperState)
    {
        renderAlbums(state)
        renderShuffle(state)
        renderPhoto(state)
    }

    private fun renderAlbums(state: WallpaperState)
    {
        val byTime = state.albumsByTime
        setAlbumButton(
            R.id.album, visible = !byTime,
            activity.getString(R.string.wallpaper_album, text.albumLabel(state.album, state))
        )
        setAlbumButton(
            R.id.dayAlbum, visible = byTime,
            activity.getString(R.string.wallpaper_day_album, text.albumLabel(state.dayAlbum, state))
        )
        setAlbumButton(
            R.id.eveningAlbum, visible = byTime,
            activity.getString(R.string.wallpaper_evening_album, text.albumLabel(state.eveningAlbum, state))
        )
        button(R.id.albumSchedule).text = activity.getString(
            if (byTime) R.string.wallpaper_schedule_on else R.string.wallpaper_schedule_off
        )
    }

    private fun setAlbumButton(id: Int, visible: Boolean, label: String)
    {
        button(id).apply {
            visibility = if (visible) View.VISIBLE else View.GONE
            text = label
        }
    }

    private fun renderShuffle(state: WallpaperState)
    {
        button(R.id.shuffle).apply {
            isSelected = state.shuffle
            text = activity.getString(
                if (state.shuffle) R.string.wallpaper_shuffle_on else R.string.wallpaper_shuffle_off
            )
        }
        button(R.id.shuffleInterval).text = activity.getString(
            R.string.wallpaper_change_interval, text.intervalLabel(state.shuffleInterval)
        )
    }

    private fun renderPhoto(state: WallpaperState)
    {
        button(R.id.hidePhoto).apply {
            isEnabled = state.current != null
            alpha = if (isEnabled) 1f else 0.4f
        }
        button(R.id.restorePhotos).visibility = if (state.hiddenPhotos > 0) View.VISIBLE else View.GONE
        val empty = state.photos.isEmpty()
        activity.findViewById<TextView>(R.id.wallpaperSubtitle).text = text.albumLabel(state.album, state)
        activity.findViewById<TextView>(R.id.wallpaperEmpty).apply {
            visibility = if (empty) View.VISIBLE else View.GONE
            text = activity.getString(emptyMessage(state))
        }
    }

    private fun cycleAlbum(slot: AlbumSlot)
    {
        val state = repository.state.value
        if (state.albums.isEmpty()) return
        val current = when (slot)
        {
            AlbumSlot.SELECTED -> state.album
            AlbumSlot.DAY -> state.dayAlbum
            AlbumSlot.EVENING -> state.eveningAlbum
        }
        val index = state.albums.indexOfFirst { it.id == current }.coerceAtLeast(0)
        repository.albums.select(slot, state.albums[(index + 1) % state.albums.size].id)
    }

    private fun cycleInterval()
    {
        val intervals = ShuffleInterval.entries
        val current = repository.state.value.shuffleInterval
        repository.setShuffleInterval(intervals[(current.ordinal + 1) % intervals.size])
    }

    private fun emptyMessage(state: WallpaperState): Int =
        if (state.album == DEVICE_ALBUM_ID) R.string.wallpaper_empty else R.string.wallpaper_album_empty

    private fun button(id: Int): TextView = activity.findViewById(id)
}
