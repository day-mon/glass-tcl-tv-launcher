package me.damon.glasshome.data.wallpaper

import android.util.Log
import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Downloads one public photo, rejecting incomplete or oversized responses. */
class CloudWallpaperClient
{
    fun download(photo: WallpaperPhoto, destination: File): Boolean
    {
        val url = photo.downloadUrl ?: return false
        val partial = File(destination.parentFile, "${destination.name}.part")
        partial.delete()
        return try
        {
            val connection = URL(url).openConnection() as HttpURLConnection
            try
            {
                download(connection, photo, partial, destination)
            }
            finally
            {
                connection.disconnect()
            }
        }
        catch (error: IOException)
        {
            Log.w(TAG, "cloud photo download failed: ${photo.id}", error)
            false
        }
        catch (error: SecurityException)
        {
            Log.w(TAG, "cloud photo download refused: ${photo.id}", error)
            false
        }
        finally
        {
            if (!destination.exists()) partial.delete()
        }
    }

    private fun download(
        connection: HttpURLConnection,
        photo: WallpaperPhoto,
        partial: File,
        destination: File
    ): Boolean
    {
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.instanceFollowRedirects = true
        if (connection.responseCode != HttpURLConnection.HTTP_OK || connection.contentLengthLong > photo.bytes)
        {
            return false
        }

        val total = copy(connection, photo, partial)
        if (total != photo.bytes) return false
        destination.delete()
        return partial.renameTo(destination)
    }

    private fun copy(connection: HttpURLConnection, photo: WallpaperPhoto, partial: File): Long
    {
        connection.inputStream.use { input ->
            partial.outputStream().buffered().use { output -> transfer(input, output, photo.bytes) }
        }.let { return it }
    }

    /** Stops at [limit] bytes: a server that sends more than the manifest promised is cut off. */
    private fun transfer(input: InputStream, output: OutputStream, limit: Long): Long
    {
        val buffer = ByteArray(BUFFER_BYTES)
        var total = 0L
        while (true)
        {
            val read = input.read(buffer)
            if (read < 0) return total
            total += read
            if (total > limit) throw IOException("cloud photo exceeds its manifest size")
            output.write(buffer, 0, read)
        }
    }

    private companion object
    {
        private const val TAG = "GlassHome"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val BUFFER_BYTES = 64 * 1024
    }
}
