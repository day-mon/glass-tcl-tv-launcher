package me.damon.glasshome.data.cloud

import android.content.Context
import android.content.SharedPreferences
import java.net.URLEncoder

data class B2Config(
    val keyId: String,
    val applicationKey: String,
    val endpoint: String,
    val bucket: String,
    val prefix: String,
    val publicUrl: String
)
{
    val manifestKey: String = "$prefix/manifest.json"
    val manifestUrl: String = "$publicUrl/$manifestKey"

    fun photoKey(album: String, filename: String): String = "$prefix/$album/$filename"

    fun photoUrl(key: String): String = "$publicUrl/${key.pathSegments()}"

    private fun String.pathSegments(): String = split('/').joinToString("/") { segment ->
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
    }
}

data class B2Session(val config: B2Config)

class B2ConfigStore(context: Context)
{
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): B2Config?
    {
        val keyId = prefs.getString(KEY_ID, null) ?: return null
        val applicationKey = prefs.getString(KEY_APPLICATION, null) ?: return null
        val endpoint = prefs.getString(KEY_ENDPOINT, null) ?: return null
        val bucket = prefs.getString(KEY_BUCKET, null) ?: return null
        val publicUrl = prefs.getString(KEY_PUBLIC_URL, null) ?: return null
        return B2Config(
            keyId = keyId,
            applicationKey = applicationKey,
            endpoint = endpoint,
            bucket = bucket,
            prefix = prefs.getString(KEY_PREFIX, null) ?: DEFAULT_PREFIX,
            publicUrl = publicUrl.trimEnd('/')
        )
    }

    fun write(config: B2Config)
    {
        prefs.edit()
            .putString(KEY_ID, config.keyId)
            .putString(KEY_APPLICATION, config.applicationKey)
            .putString(KEY_ENDPOINT, config.endpoint)
            .putString(KEY_BUCKET, config.bucket)
            .putString(KEY_PREFIX, config.prefix)
            .putString(KEY_PUBLIC_URL, config.publicUrl)
            .apply()
    }

    fun clear()
    {
        prefs.edit().clear().apply()
    }

    private companion object
    {
        private const val PREFS_NAME = "b2_photo_manager"
        private const val DEFAULT_PREFIX = "glasshome"
        private const val KEY_ID = "key_id"
        private const val KEY_APPLICATION = "application_key"
        private const val KEY_ENDPOINT = "endpoint"
        private const val KEY_BUCKET = "bucket"
        private const val KEY_PREFIX = "prefix"
        private const val KEY_PUBLIC_URL = "public_url"
    }
}
