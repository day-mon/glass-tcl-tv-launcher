package me.damon.glasshome.model.wallpaper

import java.io.File

/** One photo in an album, either on this device or cached from [downloadUrl]. */
data class WallpaperPhoto(
    val file: File,
    val label: String,
    val id: String = file.name,
    val albumId: String = DEVICE_ALBUM_ID,
    val downloadUrl: String? = null,
    val bytes: Long = file.length()
)
