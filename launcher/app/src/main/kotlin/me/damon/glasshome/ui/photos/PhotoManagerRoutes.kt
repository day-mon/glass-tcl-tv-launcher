package me.damon.glasshome.ui.photos

import io.ktor.http.ContentType
import io.ktor.http.Cookie
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.Routing
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import me.damon.glasshome.data.cloud.B2Config
import me.damon.glasshome.data.cloud.B2Key
import me.damon.glasshome.data.cloud.B2PhotoService
import me.damon.glasshome.data.cloud.PhotoManagerError
import org.json.JSONObject

/** The management API: pairing, the B2 configuration, and the album manifest. */
class PhotoManagerRoutes(
    private val service: B2PhotoService,
    private val uploads: PhotoUploads,
    private val assets: PhotoAssets,
    private val token: String
)
{
    fun mount(app: Application)
    {
        app.install(StatusPages) {
            exception<PhotoManagerError> { call, error ->
                call.replyProblem(error.message, HttpStatusCode.fromValue(error.status))
            }
            exception<Exception> { call, error ->
                call.replyProblem(error.message ?: FAILED, HttpStatusCode.InternalServerError)
            }
        }
        app.intercept(ApplicationCallPipeline.Setup) {
            if (needsPairing(call))
            {
                call.reply(problem("Pair with the TV first"), HttpStatusCode.Unauthorized)
                finish()
            }
        }
        app.routing { installRoutes() }
    }

    private fun Routing.installRoutes()
    {
        get("/") { assets.respond(call, "index.html") }
        get("/styles.css") { assets.respond(call, "styles.css") }
        get("/app.js") { assets.respond(call, "app.js") }
        get("/htmx.min.js") { assets.respond(call, "htmx.min.js") }
        get("/response-targets.js") { assets.respond(call, "response-targets.js") }
        get("/outfit.ttf") { assets.respond(call, "outfit.ttf") }
        get("/pair") { pairUp(call) }
        get("/api/config") { call.reply(service.configJson()) }
        post("/api/config") { saveConfig(call) }
        get("/api/library") { call.reply(service.library()) }
        get("/api/photo") { call.respondBytes(service.photoBytes(call.request.queryParameters["key"].orEmpty())) }
        post("/api/upload") { call.respondUpload(uploads.receive(call)) }
        post("/api/album/rename") {
            val values = call.receiveParameters()
            call.reply(service.renameAlbum(values["id"].orEmpty(), values["label"].orEmpty()))
        }
        post("/api/photo/delete") {
            val values = call.receiveParameters()
            call.reply(service.deletePhoto(values["album"].orEmpty(), values["photo"].orEmpty()))
        }
        post("/api/album/delete") {
            val values = call.receiveParameters()
            call.reply(service.deleteAlbum(values["id"].orEmpty()))
        }
    }

    private fun needsPairing(call: ApplicationCall): Boolean =
        call.request.path().startsWith(API_PREFIX) && call.request.cookies[PAIR_COOKIE] != token

    private suspend fun pairUp(call: ApplicationCall)
    {
        if (call.request.queryParameters["token"] != token)
        {
            call.reply(problem("Invalid pairing link"), HttpStatusCode.Forbidden)
            return
        }
        call.response.cookies.append(
            Cookie(PAIR_COOKIE, token, path = "/", httpOnly = true, extensions = mapOf("SameSite" to "Strict"))
        )
        call.respondRedirect("/")
    }

    private suspend fun saveConfig(call: ApplicationCall)
    {
        val values = call.receiveParameters()
        val config = B2Config(
            endpoint = values["endpoint"].orEmpty().trim().trimEnd('/'),
            bucket = values["bucket"].orEmpty().trim(),
            prefix = values["prefix"]?.trim()?.ifBlank { DEFAULT_PREFIX } ?: DEFAULT_PREFIX,
            read = B2Key(values["readKeyId"].orEmpty(), values["readKeySecret"].orEmpty()),
            manager = managerKey(values)
        )
        call.reply(service.configure(config))
    }

    /** A blank pair means "keep publishing with the read key, if it is allowed to write". */
    private fun managerKey(values: io.ktor.http.Parameters): B2Key?
    {
        val secret = values["managerKeySecret"].orEmpty()
        val id = values["managerKeyId"].orEmpty()
        if (secret.isBlank() && id.isBlank()) return null
        return B2Key(id, secret)
    }

    private suspend fun ApplicationCall.reply(json: JSONObject, status: HttpStatusCode = HttpStatusCode.OK)
    {
        respondText(json.toString(), ContentType.Application.Json, status)
    }

    private suspend fun ApplicationCall.respondUpload(result: UploadResult)
    {
        val status = UploadResultHttp.status(result)
        if (request.headers["HX-Request"] == "true")
        {
            response.headers.append("HX-Trigger", UploadResultHttp.retentionEvent(result))
            val html = if (status == HttpStatusCode.OK)
            {
                PhotoLibraryHtml.uploaded(result)
            }
            else
            {
                UploadNoticeHtml.failed(result)
            }
            respondText(html, ContentType.Text.Html, status)
        }
        else
        {
            reply(UploadResultHttp.json(result), status)
        }
    }

    private suspend fun ApplicationCall.replyProblem(text: String, status: HttpStatusCode)
    {
        if (request.headers["HX-Request"] == "true")
        {
            respondText(UploadNoticeHtml.failed(text), ContentType.Text.Html, status)
        }
        else
        {
            reply(problem(text), status)
        }
    }

    private fun problem(text: String): JSONObject = JSONObject().put(MESSAGE, text)

    private companion object
    {
        private const val MESSAGE = "message"
        private const val FAILED = "Photo manager failed"
        private const val PAIR_COOKIE = "glasshome_pair"
        private const val API_PREFIX = "/api/"
        private const val DEFAULT_PREFIX = "glasshome"
    }
}
