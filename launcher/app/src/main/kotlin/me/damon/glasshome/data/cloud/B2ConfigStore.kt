package me.damon.glasshome.data.cloud

import android.content.Context
import android.content.SharedPreferences

/** Where the B2 configuration is kept between runs. The secrets never leave this store. */
class B2ConfigStore(context: Context)
{
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): B2Config?
    {
        val endpoint = prefs.getString(KEY_ENDPOINT, null) ?: return null
        val bucket = prefs.getString(KEY_BUCKET, null) ?: return null
        val read = key(KEY_READ_ID, KEY_READ_SECRET) ?: return null
        return B2Config(
            endpoint = endpoint,
            bucket = bucket,
            prefix = prefs.getString(KEY_PREFIX, null) ?: DEFAULT_PREFIX,
            read = read,
            manager = key(KEY_MANAGER_ID, KEY_MANAGER_SECRET)
        )
    }

    fun write(config: B2Config)
    {
        prefs.edit()
            .putString(KEY_ENDPOINT, config.endpoint)
            .putString(KEY_BUCKET, config.bucket)
            .putString(KEY_PREFIX, config.prefix)
            .putString(KEY_READ_ID, config.read.id)
            .putString(KEY_READ_SECRET, config.read.secret)
            .putString(KEY_MANAGER_ID, config.manager?.id)
            .putString(KEY_MANAGER_SECRET, config.manager?.secret)
            .apply()
    }

    fun clear()
    {
        prefs.edit().clear().apply()
    }

    private fun key(idName: String, secretName: String): B2Key?
    {
        val id = prefs.getString(idName, null) ?: return null
        val secret = prefs.getString(secretName, null) ?: return null
        return B2Key(id, secret)
    }

    private companion object
    {
        private const val PREFS_NAME = "b2_photo_manager"
        private const val DEFAULT_PREFIX = "glasshome"
        private const val KEY_ENDPOINT = "endpoint"
        private const val KEY_BUCKET = "bucket"
        private const val KEY_PREFIX = "prefix"
        private const val KEY_READ_ID = "read_key_id"
        private const val KEY_READ_SECRET = "read_secret"
        private const val KEY_MANAGER_ID = "manager_key_id"
        private const val KEY_MANAGER_SECRET = "manager_secret"
    }
}
