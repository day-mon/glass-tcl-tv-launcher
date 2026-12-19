package me.damon.glasshome.ui.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import me.damon.glasshome.data.cloud.B2Config
import me.damon.glasshome.data.cloud.B2Key
import me.damon.glasshome.data.cloud.B2PhotoService
import me.damon.glasshome.data.cloud.FakeB2Transport
import me.damon.glasshome.data.cloud.PhotoManagerError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class PhotoUploadsTest
{
    private lateinit var context: Context
    private lateinit var transport: FakeB2Transport
    private lateinit var service: B2PhotoService

    @Before
    fun setUp()
    {
        context = ApplicationProvider.getApplicationContext()
        transport = FakeB2Transport()
        service = B2PhotoService(context, transport)
        runBlocking { service.configure(config()) }
    }

    @Test
    fun `one htmx request publishes several photos and returns the updated library`() = testApplication {
        application { routing { uploadRoute() } }

        val response = client.post("/api/upload") {
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append("album", "Landscapes")
                        appendPhoto("one.jpg")
                        appendPhoto("two.jpg")
                    }
                )
            )
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val albums = transport.manifest!!.getJSONArray("albums")
        assertEquals(2, albums.getJSONObject(0).getJSONArray("photos").length())
        assertEquals(2, transport.objects.keys.count { it.endsWith(".jpg") })
        assertTrue(File(context.cacheDir, "b2-original").listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `an unreadable middle photo does not stop later files or hide the outcomes`() = testApplication {
        application { routing { uploadRoute() } }

        val response = client.post("/api/upload") {
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append("album", "Landscapes")
                        appendPhoto("one.jpg")
                        appendFile("broken.heic", ByteArray(0))
                        appendPhoto("two.jpg")
                    }
                )
            )
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.bodyAsText()
        assertTrue("Published 2 photos" in body)
        assertTrue("1 failure" in body)
        assertTrue("one.jpg" in body)
        assertTrue("two.jpg" in body)
        assertTrue("broken.heic" in body)
        assertTrue("That file is not a readable photo" in body)
        assertTrue("\"indexes\":[1]" in response.headers["HX-Trigger"].orEmpty())
        val albums = transport.manifest!!.getJSONArray("albums")
        assertEquals(2, albums.getJSONObject(0).getJSONArray("photos").length())
    }

    @Test
    fun `an entirely failed batch names every failure and keeps their indexes`() = testApplication {
        application { routing { uploadRoute() } }

        val response = client.post("/api/upload") {
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append("album", "Landscapes")
                        appendFile("broken.png", ByteArray(0))
                    }
                )
            )
        }

        assertEquals(HttpStatusCode.UnprocessableEntity, response.status)
        assertTrue("No photos published" in response.bodyAsText())
        assertTrue("broken.png" in response.bodyAsText())
        assertTrue("\"indexes\":[0]" in response.headers["HX-Trigger"].orEmpty())
    }

    private fun Route.uploadRoute()
    {
        post("/api/upload") {
            val result = PhotoUploads(context, service) { album, label, file ->
                if (label.startsWith("broken"))
                {
                    throw PhotoManagerError("That file is not a readable photo", 415)
                }
                service.upload(album, label, file)
            }.receive(call)
            val status = UploadResultHttp.status(result)
            val html = if (status == HttpStatusCode.OK)
            {
                PhotoLibraryHtml.uploaded(result)
            }
            else
            {
                UploadNoticeHtml.failed(result)
            }
            call.response.headers.append("HX-Trigger", UploadResultHttp.retentionEvent(result))
            call.respondText(html, ContentType.Text.Html, status)
        }
    }

    private fun io.ktor.client.request.forms.FormBuilder.appendPhoto(filename: String)
    {
        appendFile(filename, photoBytes())
    }

    private fun io.ktor.client.request.forms.FormBuilder.appendFile(filename: String, bytes: ByteArray)
    {
        append(
            "file",
            bytes,
            Headers.build {
                append(HttpHeaders.ContentDisposition, "filename=\"$filename\"")
                append(HttpHeaders.ContentType, ContentType.Image.JPEG.toString())
            }
        )
    }

    private fun photoBytes(): ByteArray
    {
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        val file = File(context.cacheDir, "source-${System.nanoTime()}.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        bitmap.recycle()
        return file.readBytes().also { file.delete() }
    }

    private fun config() = B2Config(
        endpoint = "https://s3.us-east-005.backblazeb2.com",
        bucket = "damon-glasshome",
        prefix = "glasshome",
        read = B2Key("read-id", "read-secret"),
        manager = B2Key("manager-id", "manager-secret")
    )
}
