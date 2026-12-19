package me.damon.glasshome.ui.photos

import android.content.Context
import android.util.Log
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import java.io.IOException

/** The small web app the phone loads from the APK. */
class PhotoAssets(private val context: Context)
{
    suspend fun respond(call: ApplicationCall, name: String)
    {
        call.response.headers.append(HttpHeaders.CacheControl, "no-cache")
        val bytes = try
        {
            context.assets.open("photo-manager/$name").use { it.readBytes() }
        }
        catch (error: IOException)
        {
            Log.w(TAG, "missing web asset: $name", error)
            call.respondText("Not found", status = HttpStatusCode.NotFound)
            return
        }
        call.respondBytes(bytes, contentTypeOf(name))
    }

    private fun contentTypeOf(name: String): ContentType = when (name.substringAfterLast('.'))
    {
        "css" -> ContentType.Text.CSS
        "js" -> ContentType.Text.JavaScript
        "ttf" -> ContentType("font", "ttf")
        else -> ContentType.Text.Html
    }

    private companion object
    {
        private const val TAG = "PhotoManager"
    }
}
