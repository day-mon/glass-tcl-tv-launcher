package me.damon.glasshome.data.wallpaper

import me.damon.glasshome.model.wallpaper.WallpaperAlbum
import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Parses the published album manifest, whose photos are read by bucket key. */
class WallpaperManifest(
    private val file: File,
    private val cacheFolder: File
)
{
    fun read(): List<WallpaperAlbum>
    {
        if (!file.isFile) return emptyList()
        return try
        {
            parse(JSONObject(file.readText()))
        } catch (ignored: Exception)
        {
            emptyList()
        }
    }

    private fun parse(root: JSONObject): List<WallpaperAlbum>
    {
        if (root.optInt("version") != VERSION) return emptyList()
        return root.getJSONArray("albums").let { albums ->
            (0 until albums.length()).mapNotNull { index -> album(albums.getJSONObject(index)) }
        }
    }

    private fun album(json: JSONObject): WallpaperAlbum?
    {
        val id = json.optString("id")
        if (!ALBUM_ID.matches(id)) return null
        val photos = json.getJSONArray("photos").let { items ->
            (0 until items.length()).mapNotNull { index -> photo(id, items.getJSONObject(index)) }
                .distinctBy { it.id }
        }
        if (photos.isEmpty()) return null
        return WallpaperAlbum(id, json.optString("label").ifBlank { id }, photos, cloud = true)
    }

    private fun photo(albumId: String, json: JSONObject): WallpaperPhoto?
    {
        val name = json.optString("id")
        val objectKey = json.optString("key")
        val bytes = json.optLong("bytes")
        if (name.isBlank() || bytes !in 1L..MAX_PHOTO_BYTES) return null
        if (!isBucketKey(objectKey)) return null

        val id = "$albumId/$name"
        val extension = name.substringAfterLast('.', "jpg").lowercase()
            .takeIf { it in IMAGE_EXTENSIONS } ?: "jpg"
        val cached = File(cacheFolder, "${sha256(id)}.$extension")
        val label = json.optString("label").ifBlank { name.substringBeforeLast('.') }
        return WallpaperPhoto(cached, label, id, albumId, objectKey, bytes)
    }

    /** A bucket key: relative, no traversal, nothing that could escape the configured prefix. */
    private fun isBucketKey(key: String): Boolean =
        key.isNotBlank() && ".." !in key && !key.startsWith("/") && IMAGE_KEY.matches(key)

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray())
        .joinToString("") { "%02x".format(it) }

    companion object
    {
        private const val VERSION = 1
        private const val MAX_PHOTO_BYTES = 32L * 1024 * 1024
        private val ALBUM_ID = Regex("[a-z0-9][a-z0-9-]{0,63}")
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
        private val IMAGE_KEY = Regex("^[A-Za-z0-9._/ -]+$")

        fun isValid(text: String): Boolean = try
        {
            val root = JSONObject(text)
            root.optInt("version") == VERSION && root.optJSONArray("albums") != null
        }
        catch (_: Exception)
        {
            false
        }

        fun fileFor(folder: File): File = File(folder, "cloud/manifest.json")

        fun cacheFolderFor(folder: File): File = File(folder, "cloud/cache")
    }
}
