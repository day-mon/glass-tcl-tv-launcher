package me.damon.glasshome.data.cloud

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * What the photo manager on the phone talks to: the B2 configuration, and the album manifest it
 * edits. The manifest work lives in [B2ManifestEditor], the session in [B2Connection].
 */
class B2PhotoService(
    context: Context,
    private val transport: B2Transport = S3B2Client(),
    private val store: B2ConfigStore = B2ConfigStore(context),
    private val onManifestUrl: (B2Config) -> Unit = {}
)
{
    private val appContext = context.applicationContext
    private val mutationLock = Mutex()
    private val connection = B2Connection(store, transport)
    private val editor = B2ManifestEditor(connection, transport, appContext.cacheDir)

    fun config(): B2Config? = connection.saved()

    fun configJson(): JSONObject
    {
        val saved = config()
        return JSONObject()
            .put("configured", saved != null)
            .put("endpoint", saved?.endpoint.orEmpty())
            .put("bucket", saved?.bucket.orEmpty())
            .put("prefix", saved?.prefix.orEmpty())
            .put("readKeyId", saved?.read?.id.orEmpty())
            .put("managerKeyId", saved?.manager?.id.orEmpty())
            .put("canPublish", saved?.manager != null)
    }

    suspend fun configure(config: B2Config): JSONObject = withContext(Dispatchers.IO) {
        val cleaned = B2ConfigValidator.normalize(config)
        B2ConfigValidator.check(cleaned)
        connection.verify(cleaned)
        store.write(cleaned)
        onManifestUrl(cleaned)
        configJson()
    }

    suspend fun library(): JSONObject = withContext(Dispatchers.IO) {
        mutationLock.withLock { editor.read() }
    }

    suspend fun upload(albumName: String, label: String, source: File): JSONObject =
        withContext(Dispatchers.IO) {
            val paths = B2Paths(connection.require())
            val albumId = AlbumSlug.of(albumName)
            val filename = "${UUID.randomUUID()}.jpg"
            val key = paths.photoKey(albumId, filename)
            val bytes = send(source, key)

            mutationLock.withLock {
                val manifest = editor.read()
                editor.photosOf(editor.albumOf(manifest, albumId, albumName)).put(
                    JSONObject()
                        .put("id", filename)
                        .put("label", label.substringBeforeLast('.'))
                        .put("bytes", bytes)
                        .put("key", key)
                )
                editor.publish(manifest)
            }
        }

    suspend fun renameAlbum(id: String, label: String): JSONObject = withContext(Dispatchers.IO) {
        if (label.isBlank()) throw CloudErrors.albumNameRequired()
        mutationLock.withLock {
            val manifest = editor.read()
            editor.requireAlbum(manifest, id).put("label", label.trim())
            editor.publish(manifest)
        }
    }

    suspend fun deletePhoto(albumId: String, photoId: String): JSONObject = withContext(Dispatchers.IO) {
        mutationLock.withLock {
            val manifest = editor.read()
            val photos = editor.requireAlbum(manifest, albumId).getJSONArray("photos")
            val index = editor.indexOf(photos, "id", photoId) ?: throw CloudErrors.photoNotFound()
            val photo = photos.getJSONObject(index)
            photos.remove(index)
            val published = editor.publish(manifest)
            forget(photo.optString("key"))
            published
        }
    }

    suspend fun deleteAlbum(id: String): JSONObject = withContext(Dispatchers.IO) {
        mutationLock.withLock {
            val manifest = editor.read()
            val albums = manifest.getJSONArray("albums")
            val index = editor.indexOf(albums, "id", id) ?: throw CloudErrors.albumNotFound()
            val album = albums.getJSONObject(index)
            albums.remove(index)
            val published = editor.publish(manifest)
            val photos = album.getJSONArray("photos")
            for (photoIndex in 0 until photos.length())
            {
                forget(photos.getJSONObject(photoIndex).optString("key"))
            }
            published
        }
    }

    /** One photo's bytes for the browser preview, read with the read key. */
    suspend fun photoBytes(objectKey: String): ByteArray = withContext(Dispatchers.IO) {
        val config = connection.require()
        if (!objectKey.startsWith("${config.prefix}/") || ".." in objectKey) throw CloudErrors.photoNotFound()
        val file = File(appContext.cacheDir, "b2-preview/${UUID.randomUUID()}.jpg")
        try
        {
            if (!transport.download(config, connection.readKey(), objectKey, file)) throw CloudErrors.photoUnreadable()
            file.readBytes()
        }
        finally
        {
            file.delete()
        }
    }

    /** Resizes into the cache first, so a failed upload never leaves a half-written object behind. */
    private suspend fun send(source: File, key: String): Long
    {
        val processed = File(appContext.cacheDir, "b2-upload/${key.substringAfterLast('/')}")
        return try
        {
            PhotoResizer.prepare(source, processed)
            transport.put(connection.require(), connection.managerKey(), processed, key)
            processed.length()
        }
        finally
        {
            processed.delete()
        }
    }

    private suspend fun forget(key: String)
    {
        if (key.isBlank()) return
        transport.delete(connection.require(), connection.managerKey(), key)
    }
}
