package me.damon.glasshome.data.cloud

import java.io.File

/** What the app needs from B2, so a test can answer without a network. */
interface B2Transport
{
    /** Throws when the key cannot reach the bucket. */
    suspend fun verify(config: B2Config, key: B2Key)

    suspend fun put(config: B2Config, key: B2Key, file: File, objectKey: String)

    suspend fun delete(config: B2Config, key: B2Key, objectKey: String)

    suspend fun text(config: B2Config, key: B2Key, objectKey: String): String?

    /** Writes the object to [destination]; false when it cannot be read. */
    suspend fun download(config: B2Config, key: B2Key, objectKey: String, destination: File): Boolean
}
