package me.damon.glasshome.data.wallpaper

import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import java.io.File

/** A small least-recently-used window onto a much larger cloud album. */
class WallpaperCache(
    private val folder: File,
    private val maxBytes: Long = MAX_CACHE_BYTES,
    private val downloader: (WallpaperPhoto, File) -> Boolean = CloudWallpaperClient()::download
)
{
    init
    {
        folder.mkdirs()
        folder.listFiles().orEmpty().filter { it.name.endsWith(".part") }.forEach { it.delete() }
    }

    fun image(photo: WallpaperPhoto): File?
    {
        if (photo.downloadUrl == null) return photo.file.takeIf { it.isFile }
        if (photo.bytes <= 0L || photo.bytes > maxBytes) return null
        if (photo.file.isFile)
        {
            photo.file.setLastModified(System.currentTimeMillis())
            return photo.file
        }
        if (folder.usableSpace - photo.bytes < MIN_FREE_BYTES) return null
        val partial = File(folder, "${photo.file.name}.part")
        partial.delete()
        if (!downloader(photo, photo.file))
        {
            partial.delete()
            photo.file.delete()
            return null
        }

        photo.file.setLastModified(System.currentTimeMillis())
        trim(except = photo.file)
        return photo.file.takeIf { it.isFile }
    }

    private fun trim(except: File)
    {
        val files = folder.listFiles().orEmpty()
            .filter { it.isFile && !it.name.endsWith(".part") }
            .sortedBy { it.lastModified() }
            .toMutableList()
        var total = files.sumOf { it.length() }
        for (file in files)
        {
            if (total <= maxBytes) return
            if (file == except) continue
            val bytes = file.length()
            if (file.delete()) total -= bytes
        }
    }

    companion object
    {
        const val MAX_CACHE_BYTES = 200L * 1024 * 1024
        private const val MIN_FREE_BYTES = 500L * 1024 * 1024
    }
}
