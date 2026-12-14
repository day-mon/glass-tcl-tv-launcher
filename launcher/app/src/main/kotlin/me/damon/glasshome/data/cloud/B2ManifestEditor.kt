package me.damon.glasshome.data.cloud

import android.util.Log
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File

/**
 * The album manifest, as published to the bucket. Every edit reads the published copy first, so two
 * devices editing at once cannot silently drop each other's albums.
 */
class B2ManifestEditor(
    private val connection: B2Connection,
    private val transport: B2Transport,
    private val cacheDir: File
)
{
    suspend fun read(): JSONObject
    {
        val paths = connection.paths()
        val text = transport.text(connection.require(), connection.readKey(), paths.manifestKey)
            ?: return empty()
        val manifest = try
        {
            JSONObject(text)
        }
        catch (error: JSONException)
        {
            Log.w(TAG, "published manifest is not JSON", error)
            throw CloudErrors.manifestUnreadable()
        }
        if (manifest.optInt(VERSION) != MANIFEST_VERSION || manifest.optJSONArray(ALBUMS) == null)
        {
            throw CloudErrors.manifestUnsupported()
        }
        return manifest
    }

    suspend fun publish(manifest: JSONObject): JSONObject
    {
        val file = File(cacheDir, "b2-upload/manifest.json")
        return try
        {
            file.parentFile?.mkdirs()
            file.writeText(manifest.toString())
            transport.put(connection.require(), connection.managerKey(), file, connection.paths().manifestKey)
            manifest
        }
        finally
        {
            file.delete()
        }
    }

    fun empty(): JSONObject = JSONObject()
        .put(VERSION, MANIFEST_VERSION)
        .put(ALBUMS, JSONArray())

    fun photosOf(album: JSONObject): JSONArray = album.getJSONArray(PHOTOS)

    /** The album with this id, added to the manifest when it does not exist yet. */
    fun albumOf(manifest: JSONObject, id: String, label: String): JSONObject
    {
        find(manifest, id)?.let { return it }
        return JSONObject()
            .put("id", id)
            .put("label", label.trim())
            .put(PHOTOS, JSONArray())
            .also { manifest.getJSONArray("albums").put(it) }
    }

    fun requireAlbum(manifest: JSONObject, id: String): JSONObject =
        find(manifest, id) ?: throw CloudErrors.albumNotFound()

    /** The position of the first entry whose [field] equals [value], or null. */
    fun indexOf(array: JSONArray, field: String, value: String): Int? =
        (0 until array.length()).firstOrNull { array.getJSONObject(it).getString(field) == value }

    private fun find(manifest: JSONObject, id: String): JSONObject?
    {
        val albums = manifest.optJSONArray(ALBUMS) ?: return null
        return (0 until albums.length()).map { albums.getJSONObject(it) }
            .firstOrNull { it.getString("id") == id }
    }

    private companion object
    {
        private const val TAG = "PhotoManager"
        private const val MANIFEST_VERSION = 1
        private const val VERSION = "version"
        private const val ALBUMS = "albums"
        private const val PHOTOS = "photos"
    }
}
