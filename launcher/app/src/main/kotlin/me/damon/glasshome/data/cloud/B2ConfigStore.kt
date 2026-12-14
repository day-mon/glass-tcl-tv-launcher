package me.damon.glasshome.data.cloud

import android.content.Context
import android.content.SharedPreferences

/** Where the B2 configuration is kept between runs. */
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
