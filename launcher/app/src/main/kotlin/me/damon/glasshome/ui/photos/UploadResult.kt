package me.damon.glasshome.ui.photos

import org.json.JSONObject

/** The published library after one multipart request, plus what the browser should announce. */
data class UploadResult(
    val manifest: JSONObject,
    val album: String,
    val count: Int
)
