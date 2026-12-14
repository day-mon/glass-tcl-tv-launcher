package me.damon.glasshome.data.wallpaper

import kotlinx.coroutines.runBlocking
import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class WallpaperCacheTest
{
    private lateinit var folder: File

    @Before
    fun setUp()
    {
        folder = File.createTempFile("wallpaper-cache", "").apply {
            delete()
            mkdirs()
        }
    }

    @After
    fun tearDown()
    {
        folder.deleteRecursively()
    }

    @Test
    fun `a downloaded photo is reused without another request`()
    {
        var downloads = 0
        val cache = WallpaperCache(folder) { photo, destination ->
            downloads += 1
            destination.writeBytes(ByteArray(photo.bytes.toInt()))
            true
        }
        val photo = photo("alps", 4)

        assertEquals(photo.file, runBlocking { cache.image(photo) })
        assertEquals(photo.file, runBlocking { cache.image(photo) })
        assertEquals(1, downloads)
    }

    @Test
    fun `the least recently used photo is evicted above the byte cap`()
    {
        val cache = WallpaperCache(folder, maxBytes = 5) { photo, destination ->
            destination.writeBytes(ByteArray(photo.bytes.toInt()))
            true
        }
        val first = photo("first", 3)
        val second = photo("second", 3)

        runBlocking { cache.image(first) }
        runBlocking { cache.image(second) }

        assertFalse(first.file.exists())
        assertTrue(second.file.exists())
        assertEquals(3L, folder.listFiles().orEmpty().sumOf { it.length() })
    }

    @Test
    fun `a failed download leaves neither a cached photo nor a partial file`()
    {
        val cache = WallpaperCache(folder) { photo, _ ->
            File(photo.file.parentFile, "${photo.file.name}.part").writeText("partial")
            false
        }

        assertNull(runBlocking { cache.image(photo("broken", 4)) })
        assertTrue(folder.listFiles().orEmpty().isEmpty())
    }

    private fun photo(id: String, bytes: Long): WallpaperPhoto = WallpaperPhoto(
        file = File(folder, "$id.jpg"),
        label = id,
        id = id,
        objectKey = "glasshome/$id.jpg",
        bytes = bytes
    )
}
