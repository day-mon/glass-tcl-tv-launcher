package me.damon.glasshome.ui.photos

import android.content.Context
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveMultipart
import io.ktor.utils.io.jvm.javaio.toInputStream
import me.damon.glasshome.data.cloud.B2PhotoService
import me.damon.glasshome.data.cloud.PhotoManagerError
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/** One photo per request, streamed to the cache with a hard size ceiling. */
class PhotoUploads(
    private val context: Context,
    private val service: B2PhotoService
)
{
    suspend fun receive(call: ApplicationCall): JSONObject
    {
        val original = File(context.cacheDir, "b2-original/${UUID.randomUUID()}.upload")
        return try
        {
            val sent = readParts(call, original)
            service.upload(sent.album, sent.label, original)
        }
        finally
        {
            original.delete()
        }
    }

    private suspend fun readParts(call: ApplicationCall, original: File): Sent
    {
        val sent = Sent()
        call.receiveMultipart().forEachPart { part ->
            absorb(part, sent, original)
            part.dispose()
        }
        if (!sent.saved) throw PhotoManagerError("Choose a photo first")
        return sent
    }

    private suspend fun absorb(part: PartData, sent: Sent, original: File)
    {
        when (part)
        {
            is PartData.FormItem -> if (part.name == "album") sent.album = part.value
            is PartData.FileItem -> save(part, sent, original)
            else -> Unit
        }
    }

    private suspend fun save(part: PartData.FileItem, sent: Sent, original: File)
    {
        if (sent.saved) throw PhotoManagerError(ONE_AT_A_TIME, HttpStatusCode.PayloadTooLarge.value)
        sent.saved = true
        sent.label = part.originalFileName ?: sent.label
        original.parentFile?.mkdirs()
        part.provider().toInputStream().use { input ->
            original.outputStream().buffered().use { output -> copyLimited(input, output) }
        }
    }

    private fun copyLimited(input: InputStream, output: OutputStream)
    {
        val buffer = ByteArray(BUFFER_BYTES)
        var total = 0L
        while (true)
        {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_UPLOAD_BYTES) throw PhotoManagerError(TOO_LARGE, HttpStatusCode.PayloadTooLarge.value)
            output.write(buffer, 0, read)
        }
    }

    /** What a request carried: the album name, the file's own name, and whether a file arrived. */
    private class Sent
    {
        var album = ""
        var label = DEFAULT_LABEL
        var saved = false
    }

    private companion object
    {
        private const val DEFAULT_LABEL = "photo.jpg"
        private const val ONE_AT_A_TIME = "Upload one photo per request"
        private const val TOO_LARGE = "Photos are limited to 32 MB each"
        private const val MAX_UPLOAD_BYTES = 32L * 1024 * 1024
        private const val BUFFER_BYTES = 64 * 1024
    }
}
