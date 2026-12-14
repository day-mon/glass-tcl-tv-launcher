package me.damon.glasshome.data.cloud

import java.net.URLEncoder

/** Bucket keys and public URLs for one configuration, with every segment made URL-safe. */
class B2Paths(private val config: B2Config)
{
    val manifestKey: String = "${config.prefix}/manifest.json"

    val manifestUrl: String = "${config.publicUrl}/$manifestKey"

    fun photoKey(album: String, filename: String): String = "${config.prefix}/$album/$filename"

    fun photoUrl(key: String): String = "${config.publicUrl}/${encoded(key)}"

    private fun encoded(key: String): String = key.split('/').joinToString("/") { segment ->
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
    }
}
