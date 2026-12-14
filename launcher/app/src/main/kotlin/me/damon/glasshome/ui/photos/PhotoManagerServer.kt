package me.damon.glasshome.ui.photos

import android.content.Context
import android.util.Log
import io.ktor.http.ContentType
import io.ktor.http.Cookie
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.request.receiveMultipart
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.jvm.javaio.toInputStream
import me.damon.glasshome.data.cloud.B2Config
import me.damon.glasshome.data.cloud.B2PhotoService
import me.damon.glasshome.data.cloud.PhotoManagerError
import org.json.JSONObject
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.UUID

/** A pairing-protected management server that exists only while its activity is visible. */
class PhotoManagerServer(
    private val context: Context,
    private val service: B2PhotoService,
    private val port: Int = PORT
)
{
    private val token = UUID.randomUUID().toString().replace("-", "")
    private var server: io.ktor.server.engine.EmbeddedServer<*, *>? = null

    val pairUrl: String = "http://${localAddress()}:$port/pair?token=$token"

    fun start()
    {
        if (server != null) return
        server = embeddedServer(CIO, port = port, host = "0.0.0.0") { module() }
            .apply { start(wait = false) }
    }

    fun stop()
    {
        server?.stop(GRACE_MS, TIMEOUT_MS)
        server = null
    }

    private fun Application.module()
    {
        install(StatusPages) {
            exception<PhotoManagerError> { call, error ->
                call.respondJson(
                    JSONObject().put("message", error.message),
                    HttpStatusCode(error.status, error.message)
                )
            }
            exception<Exception> { call, error ->
                call.respondJson(
                    JSONObject().put("message", error.message ?: "Photo manager failed"),
                    HttpStatusCode.InternalServerError
                )
            }
        }
        intercept(ApplicationCallPipeline.Setup) {
            if (call.request.path().startsWith("/api/") && call.request.cookies[PAIR_COOKIE] != token)
            {
                call.respondJson(JSONObject().put("message", "Pair with the TV first"), HttpStatusCode.Unauthorized)
                finish()
            }
        }
        routing {
            get("/") { call.respondAsset("index.html") }
            get("/styles.css") { call.respondAsset("styles.css") }
            get("/app.js") { call.respondAsset("app.js") }
            get("/outfit.ttf") { call.respondAsset("outfit.ttf") }
            get("/pair") {
                if (call.request.queryParameters["token"] != token)
                {
                    call.respondJson(JSONObject().put("message", "Invalid pairing link"), HttpStatusCode.Forbidden)
                    return@get
                }
                call.response.cookies.append(
                    Cookie(PAIR_COOKIE, token, path = "/", httpOnly = true, extensions = mapOf("SameSite" to "Strict"))
                )
                call.respondRedirect("/")
            }
            get("/api/config") { call.respondJson(service.configJson()) }
            post("/api/config") {
                val values = call.receiveParameters()
                val config = B2Config(
                    keyId = values["keyId"].orEmpty().trim(),
                    applicationKey = values["applicationKey"].orEmpty().trim(),
                    endpoint = values["endpoint"].orEmpty().trim().trimEnd('/'),
                    bucket = values["bucket"].orEmpty().trim(),
                    prefix = values["prefix"]?.trim()?.ifBlank { "glasshome" } ?: "glasshome",
                    publicUrl = values["publicUrl"].orEmpty().trim().trimEnd('/')
                )
                call.respondJson(service.configure(config))
            }
            get("/api/library") { call.respondJson(service.library()) }
            post("/api/upload") { call.respondJson(upload(call)) }
            post("/api/album/rename") {
                val values = call.receiveParameters()
                call.respondJson(service.renameAlbum(values["id"].orEmpty(), values["label"].orEmpty()))
            }
            post("/api/photo/delete") {
                val values = call.receiveParameters()
                call.respondJson(service.deletePhoto(values["album"].orEmpty(), values["photo"].orEmpty()))
            }
            post("/api/album/delete") {
                val values = call.receiveParameters()
                call.respondJson(service.deleteAlbum(values["id"].orEmpty()))
            }
        }
    }

    private suspend fun upload(call: io.ktor.server.application.ApplicationCall): JSONObject
    {
        val multipart = call.receiveMultipart()
        val original = File(context.cacheDir, "b2-original/${UUID.randomUUID()}.upload")
        var album = ""
        var label = "photo.jpg"
        var received = false
        return try
        {
            multipart.forEachPart { part ->
                when (part)
                {
                    is PartData.FormItem -> if (part.name == "album") album = part.value

                    is PartData.FileItem -> {
                        if (received) throw PhotoManagerError("Upload one photo per request", 413)
                        received = true
                        label = part.originalFileName ?: label
                        original.parentFile?.mkdirs()
                        part.provider().toInputStream().use { input ->
                            original.outputStream().buffered().use { output -> copyLimited(input, output) }
                        }
                    }

                    else -> Unit
                }
                part.dispose()
            }
            if (!received) throw PhotoManagerError("Choose a photo first")
            service.upload(album, label, original)
        }
        finally
        {
            original.delete()
        }
    }

    private fun copyLimited(input: java.io.InputStream, output: java.io.OutputStream)
    {
        val buffer = ByteArray(BUFFER_BYTES)
        var total = 0L
        while (true)
        {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_UPLOAD_BYTES) throw PhotoManagerError("Photos are limited to 32 MB each", 413)
            output.write(buffer, 0, read)
        }
    }

    private suspend fun io.ktor.server.application.ApplicationCall.respondAsset(name: String)
    {
        val bytes = try
        {
            context.assets.open("photo-manager/$name").use { it.readBytes() }
        }
        catch (error: java.io.IOException)
        {
            Log.w(TAG, "missing web asset: $name", error)
            respondText("Not found", status = HttpStatusCode.NotFound)
            return
        }
        respondBytes(bytes, contentTypeOf(name))
    }

    private fun contentTypeOf(name: String): ContentType = when (name.substringAfterLast('.'))
    {
        "css" -> ContentType.Text.CSS
        "js" -> ContentType.Text.JavaScript
        "ttf" -> ContentType("font", "ttf")
        else -> ContentType.Text.Html
    }

    private fun localAddress(): String = NetworkInterface.getNetworkInterfaces().toList()
        .flatMap { it.inetAddresses.toList() }
        .firstOrNull { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
        ?.hostAddress
        ?: "127.0.0.1"

    private suspend fun io.ktor.server.application.ApplicationCall.respondJson(
        json: JSONObject,
        status: HttpStatusCode = HttpStatusCode.OK
    )
    {
        respondText(json.toString(), ContentType.Application.Json, status)
    }

    private companion object
    {
        private const val TAG = "GlassHome"
        private const val PORT = 8765
        private const val PAIR_COOKIE = "glasshome_pair"
        private const val MAX_UPLOAD_BYTES = 32L * 1024 * 1024
        private const val BUFFER_BYTES = 64 * 1024
        private const val GRACE_MS = 500L
        private const val TIMEOUT_MS = 1_000L
    }
}
