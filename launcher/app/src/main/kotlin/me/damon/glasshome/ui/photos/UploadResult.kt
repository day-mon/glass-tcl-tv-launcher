package me.damon.glasshome.ui.photos

import org.json.JSONObject

/** The actual library and per-file outcomes after one multipart request. */
data class UploadResult(
    val manifest: JSONObject,
    val album: String,
    val published: List<String>,
    val failures: List<UploadFailure>
)
{
    val count: Int
        get() = published.size
}
