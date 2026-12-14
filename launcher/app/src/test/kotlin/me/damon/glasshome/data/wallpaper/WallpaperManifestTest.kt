package me.damon.glasshome.data.wallpaper

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class WallpaperManifestTest
{
    private lateinit var folder: File

    @Before
    fun setUp()
    {
        folder = File.createTempFile("wallpaper-manifest", "").apply {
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
    fun `cloud albums become photos with stable ids and private cache paths`()
    {
        val manifest = manifest(
            """
            {"version":1,"albums":[{"id":"landscapes","label":"Landscapes","photos":[
              {"id":"alps.jpg","label":"Alps","url":"https://cdn.example.com/alps.jpg","bytes":1234}
            ]}]}
            """.trimIndent()
        )

        val albums = WallpaperManifest(manifest, File(folder, "cache")).read()

        assertEquals(listOf("landscapes"), albums.map { it.id })
        val photo = albums.single().photos.single()
        assertEquals("landscapes/alps.jpg", photo.id)
        assertEquals("https://cdn.example.com/alps.jpg", photo.downloadUrl)
        assertEquals(1234L, photo.bytes)
        assertEquals(File(folder, "cache"), photo.file.parentFile)
        assertTrue(photo.file.name.endsWith(".jpg"))
    }

    @Test
    fun `unsafe or incomplete remote entries are not offered`()
    {
        val manifest = manifest(
            """
            {"version":1,"albums":[{"id":"landscapes","photos":[
              {"id":"http.jpg","url":"http://cdn.example.com/http.jpg","bytes":10},
              {"id":"huge.jpg","url":"https://cdn.example.com/huge.jpg","bytes":999999999},
              {"id":"missing.jpg","url":"https://cdn.example.com/missing.jpg","bytes":0}
            ]}]}
            """.trimIndent()
        )

        assertTrue(WallpaperManifest(manifest, File(folder, "cache")).read().isEmpty())
    }

    @Test
    fun `a damaged manifest leaves the local album available`()
    {
        val manifest = manifest("not json")

        assertTrue(WallpaperManifest(manifest, File(folder, "cache")).read().isEmpty())
    }

    private fun manifest(json: String): File = File(folder, "manifest.json").apply { writeText(json) }
}
