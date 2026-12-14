package me.damon.glasshome.data.cloud

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class B2PhotoServiceTest
{
    private lateinit var context: Context
    private lateinit var transport: FakeB2Transport
    private lateinit var service: B2PhotoService

    @Before
    fun setUp()
    {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("b2_photo_manager", Context.MODE_PRIVATE).edit().clear().commit()
        transport = FakeB2Transport()
        service = B2PhotoService(context, transport)
        runBlocking { service.configure(config()) }
    }

    @Test
    fun `configuration never returns the application key to the browser`()
    {
        val json = service.configJson().toString()

        assertFalse(config().applicationKey in json)
        assertEquals(B2Paths(config()).manifestUrl, service.configJson().getString("manifestUrl"))
    }

    @Test
    fun `uploading publishes the resized photo and its manifest entry`()
    {
        val source = photo()

        val manifest = runBlocking { service.upload("Landscapes", source.name, source) }
        val album = manifest.getJSONArray("albums").getJSONObject(0)
        val photo = album.getJSONArray("photos").getJSONObject(0)
        val bytes = transport.uploads.getValue(photo.getString("key"))

        assertEquals("landscapes", album.getString("id"))
        assertEquals(bytes.size.toLong(), photo.getLong("bytes"))
        assertTrue(photo.getString("url").startsWith(config().publicUrl))
        assertFalse(config().applicationKey in manifest.toString())
        assertFalse(File(context.cacheDir, "b2-upload").listFiles().orEmpty().any { it.isFile })
    }

    @Test
    fun `renaming and deleting edit the published library`()
    {
        val source = photo()
        val uploaded = runBlocking { service.upload("Landscapes", source.name, source) }
        val photo = uploaded.getJSONArray("albums").getJSONObject(0)
            .getJSONArray("photos").getJSONObject(0)

        runBlocking {
            service.renameAlbum("landscapes", "Trips")
            service.deletePhoto("landscapes", photo.getString("id"))
        }

        assertTrue(transport.deleted.single().endsWith(".jpg"))
        val albums = transport.manifest?.getJSONArray("albums")
        assertEquals("Trips", albums?.getJSONObject(0)?.getString("label"))
        assertEquals(0, albums?.getJSONObject(0)?.getJSONArray("photos")?.length())
    }

    private fun config() = B2Config(
        keyId = "key-id",
        applicationKey = "secret-application-key",
        endpoint = "https://s3.us-west-001.backblazeb2.com",
        bucket = "wallpapers",
        prefix = "glasshome",
        publicUrl = "https://f001.backblazeb2.com/file/wallpapers"
    )

    private fun photo(): File
    {
        val bitmap = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        val file = File(context.cacheDir, "source.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        bitmap.recycle()
        return file
    }
}
