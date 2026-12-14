package me.damon.glasshome.data.cloud

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun `configuration never returns a key secret to the browser`()
    {
        val json = service.configJson()

        assertFalse(READ_KEY.secret in json.toString())
        assertFalse(MANAGER_KEY.secret in json.toString())
        assertTrue(json.getBoolean("canPublish"))
    }

    @Test
    fun `publishing uses the manager key while reads use the read key`()
    {
        runBlocking { service.upload("Landscapes", "alps.jpg", photo()) }

        assertEquals(MANAGER_KEY, transport.writeKeys.last())
        assertTrue(READ_KEY in transport.readKeys)
        assertFalse(MANAGER_KEY in transport.readKeys)
        assertEquals(listOf(READ_KEY, MANAGER_KEY), transport.verifiedKeys)
    }

    @Test
    fun `uploading records a bucket key and no public url`()
    {
        val manifest = runBlocking { service.upload("Landscapes", "alps.jpg", photo()) }
        val album = manifest.getJSONArray("albums").getJSONObject(0)
        val entry = album.getJSONArray("photos").getJSONObject(0)

        assertEquals("landscapes", album.getString("id"))
        assertTrue(entry.getString("key").startsWith("glasshome/landscapes/"))
        assertFalse(entry.has("url"))
        assertTrue(entry.getLong("bytes") > 0)
        assertFalse(File(context.cacheDir, "b2-upload").listFiles().orEmpty().any { it.isFile })
    }

    @Test
    fun `a photo preview outside the prefix is refused`()
    {
        val error = runCatching { runBlocking { service.photoBytes("other-prefix/alps.jpg") } }.exceptionOrNull()

        assertTrue(error is PhotoManagerError)
        assertNull(transport.objects["other-prefix/alps.jpg"])
    }

    @Test
    fun `without a manager key publishing is refused but reads still work`()
    {
        runBlocking { service.configure(config().copy(manager = null)) }

        val error = runCatching { runBlocking { service.upload("Trips", "alps.jpg", photo()) } }.exceptionOrNull()

        assertTrue(error is PhotoManagerError)
        runBlocking { service.library() }
    }

    private fun config() = B2Config(
        endpoint = "https://s3.us-west-004.backblazeb2.com",
        bucket = "damon-glasshome",
        prefix = "glasshome",
        read = READ_KEY,
        manager = MANAGER_KEY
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

    private companion object
    {
        private val READ_KEY = B2Key("read-id", "read-secret")
        private val MANAGER_KEY = B2Key("manager-id", "manager-secret")
    }
}
