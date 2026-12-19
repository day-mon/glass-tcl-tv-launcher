package me.damon.glasshome.ui.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.response.respondText
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import me.damon.glasshome.data.cloud.B2Config
import me.damon.glasshome.data.cloud.B2Key
import me.damon.glasshome.data.cloud.B2PhotoService
import me.damon.glasshome.data.cloud.FakeB2Transport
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
        application {
            routing {
                post("/api/upload") {
                    val result = PhotoUploads(context, service).receive(call)
                    call.respondText(PhotoLibraryHtml.uploaded(result), ContentType.Text.Html)
                }
            }
        }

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

    private fun io.ktor.client.request.forms.FormBuilder.appendPhoto(filename: String)
    {
        append(
            "file",
            photoBytes(),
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
