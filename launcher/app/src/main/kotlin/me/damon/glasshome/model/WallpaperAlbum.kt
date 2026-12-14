package me.damon.glasshome.model

/** A named set of photos, local or cloud. */
data class WallpaperAlbum(
    val id: String,
    val label: String,
    val photos: List<WallpaperPhoto>,
    val cloud: Boolean = false
)
