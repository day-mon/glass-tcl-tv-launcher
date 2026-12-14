package me.damon.glasshome.data.wallpaper

import android.content.Context
import android.os.SystemClock
import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.damon.glasshome.data.cloud.B2Transport
import me.damon.glasshome.data.cloud.PhotoManagerError
import me.damon.glasshome.data.cloud.S3B2Client
import me.damon.glasshome.model.wallpaper.ShuffleInterval
import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import me.damon.glasshome.model.wallpaper.WallpaperState
import java.io.File
import java.io.IOException

/** The wallpaper state the screens read, and the actions the owner can take on it. */
class WallpaperRepository(context: Context, manifestTransport: B2Transport? = null)
{
    private val folder = WallpaperStore.folderFor(context)
    private val manifestTransport = lazy(LazyThreadSafetyMode.NONE) { manifestTransport ?: S3B2Client() }
    private var lastSyncAt = 0L
    private val store = WallpaperStore(folder, WallpaperStore.preferences(context)) { refresh() }
    private val library = WallpaperLibrary(
        albums = store.albums,
        choices = store.choices,
        shuffle = store.shuffle,
        manifest = WallpaperManifest(WallpaperManifest.fileFor(folder), WallpaperManifest.cacheFolderFor(folder)),
        cache = WallpaperCache(WallpaperManifest.cacheFolderFor(folder)),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    )

    /** Album choices the owner makes: which album, the day/evening pair, hidden photos. */
    val albums: AlbumChoices get() = store.choices

    /** Where the published manifest is read from. */
    val manifestSource: ManifestSource get() = store.manifest

    private val _state = MutableStateFlow(library.read())
    val state: StateFlow<WallpaperState> = _state.asStateFlow()

    init
    {
        library.prefetch(_state.value)
    }

    fun refresh()
    {
        _state.value = library.read()
        library.prefetch(_state.value)
    }

    /** Fetches the published manifest; an offline or invalid response leaves the last one intact. */
    suspend fun sync(force: Boolean = false): Boolean
    {
        val url = store.manifest.url()
        if (url.isBlank()) return false
        val now = SystemClock.elapsedRealtime()
        if (isThrottled(force, now)) return true
        return try
        {
            val text = manifestTransport.value.fetchText(url) ?: return false
            if (!WallpaperManifest.isValid(text)) return false
            val target = WallpaperManifest.fileFor(folder)
            target.parentFile?.mkdirs()
            val atomic = AtomicFile(target)
            val output = atomic.startWrite()
            output.write(text.toByteArray())
            atomic.finishWrite(output)
            lastSyncAt = now
            refresh()
            true
        }
        catch (error: IOException)
        {
            Log.w(TAG, "cloud manifest sync failed", error)
            false
        }
        catch (error: PhotoManagerError)
        {
            Log.w(TAG, "cloud manifest sync refused", error)
            false
        }
    }

    /** One sync a minute is enough, unless the owner asked for one. */
    private fun isThrottled(force: Boolean, now: Long): Boolean
    {
        if (force) return false
        if (lastSyncAt <= 0L) return false
        return now - lastSyncAt < SYNC_THROTTLE_MS
    }

    fun choose(photo: WallpaperPhoto?)
    {
        store.albums.choose(photo)
        store.shuffle.setOn(false)
        store.shuffle.touch()
        refresh()
    }

    fun setShuffle(on: Boolean)
    {
        store.shuffle.setOn(on)
        store.shuffle.touch()
        refresh()
    }

    fun setShuffleInterval(interval: ShuffleInterval)
    {
        store.shuffle.setInterval(interval)
        store.shuffle.touch()
        refresh()
    }

    /** Hides the photo that is showing and moves to the next one that is left. */
    fun hideCurrent()
    {
        val current = _state.value.current ?: return
        store.choices.hide(current)
        val remaining = _state.value.photos.filterNot { it.id == current.id }
        store.albums.choose(remaining.firstOrNull())
        store.shuffle.touch()
        refresh()
    }

    /** Called after a real absence; timed intervals still decide whether they are due. */
    fun advance()
    {
        val current = _state.value
        if (!current.shuffle) return
        if (current.shuffleInterval == ShuffleInterval.ON_RETURN)
        {
            library.advance(current)
            refresh()
            return
        }
        advanceIfDue()
    }

    fun advanceIfDue()
    {
        val current = _state.value
        if (!current.shuffle) return
        if (current.shuffleInterval == ShuffleInterval.ON_RETURN) return
        val lastChanged = store.shuffle.changedAt()
        if (lastChanged > 0L && System.currentTimeMillis() - lastChanged < current.shuffleInterval.millis) return
        library.advance(current)
        refresh()
    }

    /** The photo bytes, from the cache or the network. */
    suspend fun image(photo: WallpaperPhoto): File? = library.image(photo)

    private companion object
    {
        private const val TAG = "GlassHome"
        private const val SYNC_THROTTLE_MS = 30_000L
    }
}
