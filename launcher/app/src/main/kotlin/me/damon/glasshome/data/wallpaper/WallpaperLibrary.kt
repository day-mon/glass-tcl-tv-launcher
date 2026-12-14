package me.damon.glasshome.data.wallpaper

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import me.damon.glasshome.model.wallpaper.DEVICE_ALBUM_ID
import me.damon.glasshome.model.wallpaper.WallpaperAlbum
import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import me.damon.glasshome.model.wallpaper.WallpaperState
import java.io.File
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

/**
 * The album list, and the photo bytes behind it: which albums exist, which photo is showing, and
 * the cached cloud images. It also knows how to step to the next photo, since that needs the list.
 */
class WallpaperLibrary(
    private val albums: LocalAlbum,
    private val choices: AlbumChoices,
    private val shuffle: ShuffleSettings,
    private val manifest: WallpaperManifest,
    private val cache: WallpaperCache,
    private val scope: CoroutineScope
)
{
    private val inFlight = ConcurrentHashMap<String, Deferred<WallpaperPhoto?>>()

    fun read(): WallpaperState
    {
        val hidden = choices.hidden()
        val local = WallpaperAlbum(DEVICE_ALBUM_ID, "On this TV", albums.photos())
        val all = (listOf(local) + manifest.read()).map { album ->
            album.copy(photos = album.photos.filterNot { it.id in hidden })
        }
        val selected = all.firstOrNull { it.id == choices.selected() }?.id ?: DEVICE_ALBUM_ID
        val day = all.firstOrNull { it.id == choices.day() }?.id ?: selected
        val evening = all.firstOrNull { it.id == choices.evening() }?.id ?: selected
        val byTime = choices.byTime()
        val active = if (byTime && isEvening()) evening else if (byTime) day else selected
        val photos = all.firstOrNull { it.id == active }?.photos.orEmpty()
        return WallpaperState(
            photos = photos,
            current = albums.chosen(photos),
            shuffle = shuffle.on(),
            shuffleInterval = shuffle.interval(),
            albums = all,
            album = active,
            dayAlbum = day,
            eveningAlbum = evening,
            albumsByTime = byTime,
            hiddenPhotos = hidden.size
        )
    }

    /** Returns a cached or downloaded file; a failed remote photo leaves the current backdrop alone. */
    suspend fun image(photo: WallpaperPhoto): File?
    {
        if (photo.downloadUrl == null) return photo.file.takeIf { it.isFile }
        val deferred = inFlight.compute(photo.id) { _, existing ->
            existing ?: scope.async { cache.image(photo)?.let { photo } }
        }!!
        deferred.invokeOnCompletion { inFlight.remove(photo.id, deferred) }
        return deferred.await()?.file
    }

    /** Moves on to the next photo and records when that happened. */
    fun advance(current: WallpaperState)
    {
        val next = next(current.photos, current.current) ?: return
        albums.choose(next)
        shuffle.touch()
    }

    fun next(photos: List<WallpaperPhoto>, current: WallpaperPhoto?): WallpaperPhoto? =
        albums.next(photos, current)

    /** Warms the next photos in the background so a shuffle does not wait on the network. */
    fun prefetch(state: WallpaperState)
    {
        if (state.photos.all { it.downloadUrl == null }) return
        var photo = state.current
        repeat(PREFETCH_COUNT)
        {
            val next = albums.next(state.photos, photo) ?: return
            photo = next
            if (next.downloadUrl != null && !next.file.isFile) scope.launch { image(next) }
        }
    }

    private fun isEvening(): Boolean
    {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour >= EVENING_START_HOUR || hour < DAY_START_HOUR
    }

    private companion object
    {
        private const val PREFETCH_COUNT = 2
        private const val DAY_START_HOUR = 6
        private const val EVENING_START_HOUR = 18
    }
}
