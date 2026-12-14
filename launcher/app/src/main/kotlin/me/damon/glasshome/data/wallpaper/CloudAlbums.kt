package me.damon.glasshome.data.wallpaper

import me.damon.glasshome.data.cloud.B2Config
import me.damon.glasshome.data.cloud.B2ConfigStore
import me.damon.glasshome.data.cloud.B2Transport
import me.damon.glasshome.data.cloud.S3B2Client
import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import me.damon.glasshome.model.wallpaper.WallpaperState
import java.io.File

/** Reads the published manifest and the photo bytes with the read-only key. */
class CloudAlbums(
    private val store: B2ConfigStore,
    private val transport: B2Transport = S3B2Client()
)
{
    fun isConfigured(): Boolean = store.read() != null

    /** The published manifest, or null when it cannot be read or the bucket is not set up. */
    suspend fun manifestText(): String?
    {
        val config = store.read() ?: return null
        return transport.text(config, config.read, manifestKey(config))
    }

    /** Writes one cached object into [destination]; false leaves the caller showing what it had. */
    suspend fun download(photo: WallpaperPhoto, destination: File): Boolean
    {
        val config = store.read() ?: return false
        val key = photo.objectKey ?: return false
        return transport.download(config, config.read, key, destination)
    }

    private fun manifestKey(config: B2Config): String = "${config.prefix}/manifest.json"
}
