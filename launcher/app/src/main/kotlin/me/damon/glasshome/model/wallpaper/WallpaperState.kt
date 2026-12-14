package me.damon.glasshome.model.wallpaper

/** What the wallpaper picker and the home screen both read. */
data class WallpaperState(
    val photos: List<WallpaperPhoto> = emptyList(),
    val current: WallpaperPhoto? = null,
    val shuffle: Boolean = false,
    val shuffleInterval: ShuffleInterval = ShuffleInterval.ON_RETURN,
    val albums: List<WallpaperAlbum> = emptyList(),
    val album: String = DEVICE_ALBUM_ID,
    val dayAlbum: String = DEVICE_ALBUM_ID,
    val eveningAlbum: String = DEVICE_ALBUM_ID,
    val albumsByTime: Boolean = false,
    val hiddenPhotos: Int = 0
)
