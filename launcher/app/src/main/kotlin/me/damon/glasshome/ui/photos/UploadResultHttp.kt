package me.damon.glasshome.ui.photos

import io.ktor.http.HttpStatusCode
import org.json.JSONArray
import org.json.JSONObject

/** HTTP representations of per-file upload outcomes. */
object UploadResultHttp
{
    fun status(result: UploadResult): HttpStatusCode =
        if (result.count == 0 && result.failures.isNotEmpty())
        {
            HttpStatusCode.UnprocessableEntity
        }
        else
        {
            HttpStatusCode.OK
        }

    fun json(result: UploadResult): JSONObject = JSONObject(result.manifest.toString())
        .put("uploaded", result.count)
        .put("published", JSONArray().apply { result.published.forEach(::put) })
        .put(
            "failures",
            JSONArray().apply {
                result.failures.forEach { failure ->
                    put(
                        JSONObject()
                            .put("index", failure.index)
                            .put("file", failure.file)
                            .put("message", failure.message)
                    )
                }
            }
        )

    /** Numeric positions keep the response header ASCII and let the browser retain only failures. */
    fun retentionEvent(result: UploadResult): String = JSONObject()
        .put(
            "glasshome:upload-retain-failed",
            JSONObject().put(
                "indexes",
                JSONArray().apply { result.failures.forEach { failure -> put(failure.index) } }
            )
        )
        .toString()
}
