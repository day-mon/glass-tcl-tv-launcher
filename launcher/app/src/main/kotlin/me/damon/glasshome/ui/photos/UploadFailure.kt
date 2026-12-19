package me.damon.glasshome.ui.photos

/** One file that could not be published, with its position in the browser's original selection. */
data class UploadFailure(
    val index: Int,
    val file: String,
    val message: String
)
