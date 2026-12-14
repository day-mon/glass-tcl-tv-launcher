package me.damon.glasshome.data.cloud

/** Bucket keys for one configuration. Nothing here is a URL: every read is signed. */
class B2Paths(private val config: B2Config)
{
    val manifestKey: String = "${config.prefix}/manifest.json"

    fun photoKey(album: String, filename: String): String = "${config.prefix}/$album/$filename"
}
