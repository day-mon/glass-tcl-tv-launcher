package me.damon.glasshome.data.cloud

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import me.damon.glasshome.data.wallpaper.WallpaperStore

/** B2 authentication and atomic-from-the-reader's-perspective manifest edits. */
class B2PhotoService(
    context: Context,
    private val transport: B2Transport = S3B2Client(),
    private val store: B2ConfigStore = B2ConfigStore(context)
)
{
    private val appContext = context.applicationContext
    private val mutationLock = Mutex()

    @Volatile private var authorized: B2Session? = null

    fun config(): B2Config? = store.read()

    fun configJson(): JSONObject
    {
        val saved = config()
        return JSONObject()
            .put("configured", saved != null)
            .put("keyId", saved?.keyId.orEmpty())
            .put("endpoint", saved?.endpoint.orEmpty())
            .put("bucket", saved?.bucket.orEmpty())
            .put("prefix", saved?.prefix.orEmpty())
            .put("publicUrl", saved?.publicUrl.orEmpty())
            .put("manifestUrl", saved?.manifestUrl.orEmpty())
    }

    suspend fun configure(config: B2Config): JSONObject = withContext(Dispatchers.IO) {
        val existing = config()
        val credentials = if (config.applicationKey.isBlank() && existing?.keyId == config.keyId)
        {
            config.copy(applicationKey = existing.applicationKey)
        }
        else config
        val cleaned = credentials.copy(
            endpoint = credentials.endpoint.trimEnd('/'),
            prefix = credentials.prefix.trim('/'),
            publicUrl = credentials.publicUrl.trimEnd('/')
        )
        validate(cleaned)
        val session = transport.authorize(cleaned)
        store.write(cleaned)
        WallpaperStore(WallpaperStore.folderFor(appContext), WallpaperStore.preferences(appContext))
            .choices.setManifestUrl(cleaned.manifestUrl)
        authorized = session
        configJson()
    }

    suspend fun library(): JSONObject = withContext(Dispatchers.IO) {
        mutationLock.withLock { readManifest() }
    }

    suspend fun upload(albumName: String, label: String, source: File): JSONObject =
        withContext(Dispatchers.IO) {
            val config = requireConfig()
            val albumId = albumId(albumName)
            val filename = "${UUID.randomUUID()}.jpg"
            val key = config.photoKey(albumId, filename)
            val processed = File(appContext.cacheDir, "b2-upload/$filename")
            var bytes = 0L
            try
            {
                PhotoResizer.prepare(source, processed)
                bytes = processed.length()
                session().let { transport.upload(it, processed, key) }
            }
            finally
            {
                processed.delete()
            }

            mutationLock.withLock {
                val manifest = readManifest()
                val album = manifest.album(albumId, albumName)
                album.getJSONArray("photos").put(
                    JSONObject()
                        .put("id", filename)
                        .put("label", label.substringBeforeLast('.'))
                        .put("url", config.photoUrl(key))
                        .put("bytes", bytes)
                        .put("key", key)
                )
                publish(manifest)
            }
        }

    suspend fun renameAlbum(id: String, label: String): JSONObject = withContext(Dispatchers.IO) {
        if (label.isBlank()) throw PhotoManagerError("Album name is required")
        mutationLock.withLock {
            val manifest = readManifest()
            manifest.findAlbum(id).put("label", label.trim())
            publish(manifest)
        }
    }

    suspend fun deletePhoto(albumId: String, photoId: String): JSONObject = withContext(Dispatchers.IO) {
        mutationLock.withLock {
            val manifest = readManifest()
            val album = manifest.findAlbum(albumId)
            val photos = album.getJSONArray("photos")
            val index = (0 until photos.length()).firstOrNull {
                photos.getJSONObject(it).getString("id") == photoId
            } ?: throw PhotoManagerError("Photo not found", 404)
            val photo = photos.getJSONObject(index)
            photos.remove(index)
            val published = publish(manifest)
            photo.optString("key").takeIf { it.isNotBlank() }?.let { key ->
                session().let { transport.delete(it, key) }
            }
            published
        }
    }

    suspend fun deleteAlbum(id: String): JSONObject = withContext(Dispatchers.IO) {
        mutationLock.withLock {
            val manifest = readManifest()
            val albums = manifest.getJSONArray("albums")
            val index = (0 until albums.length()).firstOrNull {
                albums.getJSONObject(it).getString("id") == id
            } ?: throw PhotoManagerError("Album not found", 404)
            val album = albums.getJSONObject(index)
            albums.remove(index)
            val published = publish(manifest)
            val photos = album.getJSONArray("photos")
            for (photoIndex in 0 until photos.length())
            {
                val photo = photos.getJSONObject(photoIndex)
                photo.optString("key").takeIf { it.isNotBlank() }?.let { key ->
                    session().let { transport.delete(it, key) }
                }
            }
            published
        }
    }

    private suspend fun readManifest(): JSONObject
    {
        val text = transport.fetchText(requireConfig().manifestUrl) ?: return emptyManifest()
        val manifest = try { JSONObject(text) } catch (_: Exception) { null }
            ?: throw PhotoManagerError("The published manifest is not valid JSON", 502)
        if (manifest.optInt("version") != 1 || manifest.optJSONArray("albums") == null)
        {
            throw PhotoManagerError("The published manifest has an unsupported format", 502)
        }
        return manifest
    }

    private suspend fun publish(manifest: JSONObject): JSONObject
    {
        val config = requireConfig()
        val file = File(appContext.cacheDir, "b2-upload/manifest.json")
        return try
        {
            file.parentFile?.mkdirs()
            file.writeText(manifest.toString())
            session().let { transport.upload(it, file, config.manifestKey) }
            manifest
        }
        finally
        {
            file.delete()
        }
    }

    private suspend fun session(): B2Session
    {
        val config = requireConfig()
        return authorized?.takeIf { it.config == config }
            ?: transport.authorize(config).also { authorized = it }
    }

    private fun requireConfig(): B2Config = config()
        ?: throw PhotoManagerError("Connect Backblaze B2 first", 409)

    private fun emptyManifest(): JSONObject = JSONObject()
        .put("version", 1)
        .put("albums", JSONArray())

    private fun JSONObject.album(id: String, label: String): JSONObject
    {
        val existing = optJSONArray("albums")?.let { albums ->
            (0 until albums.length()).map { albums.getJSONObject(it) }
                .firstOrNull { it.getString("id") == id }
        }
        if (existing != null) return existing
        return JSONObject()
            .put("id", id)
            .put("label", label.trim())
            .put("photos", JSONArray())
            .also { getJSONArray("albums").put(it) }
    }

    private fun JSONObject.findAlbum(id: String): JSONObject
    {
        val albums = getJSONArray("albums")
        return (0 until albums.length()).map { albums.getJSONObject(it) }
            .firstOrNull { it.getString("id") == id }
            ?: throw PhotoManagerError("Album not found", 404)
    }

    private fun albumId(label: String): String
    {
        val id = label.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        if (id.isEmpty()) throw PhotoManagerError("Album name is required")
        return id
    }

    private fun validate(config: B2Config)
    {
        if (config.keyId.isBlank() || config.applicationKey.isBlank())
        {
            throw PhotoManagerError("B2 key ID and application key are required")
        }
        if (config.bucket.isBlank()) throw PhotoManagerError("Bucket name is required")
        if (!ENDPOINT.matches(config.endpoint))
        {
            throw PhotoManagerError("Use a B2 S3 endpoint like https://s3.us-west-001.backblazeb2.com")
        }
        if (!config.publicUrl.startsWith("https://"))
        {
            throw PhotoManagerError("Public URL must use https")
        }
        if (!PREFIX.matches(config.prefix) || ".." in config.prefix)
        {
            throw PhotoManagerError("Prefix can contain letters, numbers, slashes, dashes and underscores")
        }
    }

    private companion object
    {
        private val PREFIX = Regex("[a-zA-Z0-9][a-zA-Z0-9/_-]{0,127}")
        private val ENDPOINT = Regex("https://s3\\.[a-z0-9-]+\\.backblazeb2\\.com")
    }
}
