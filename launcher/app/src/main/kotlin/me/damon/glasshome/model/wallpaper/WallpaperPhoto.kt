package me.damon.glasshome.model.wallpaper

import java.io.File

/** One photo in an album: on this device, or a cached copy of [objectKey] in the bucket. */
data class WallpaperPhoto(
    val file: File,
    val label: String,
    val id: String = file.name,
    val albumId: String = DEVICE_ALBUM_ID,
    val objectKey: String? = null,
    val bytes: Long = file.length()
)
