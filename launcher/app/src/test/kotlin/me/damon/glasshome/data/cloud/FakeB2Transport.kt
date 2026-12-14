package me.damon.glasshome.data.cloud

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Answers B2 calls in memory, and records which key each kind of work used. */
class FakeB2Transport : B2Transport
{
    var manifest: JSONObject? = JSONObject().put("version", 1).put("albums", JSONArray())
    val objects = mutableMapOf<String, ByteArray>()
    val deleted = mutableListOf<String>()
    val readKeys = mutableListOf<B2Key>()
    val writeKeys = mutableListOf<B2Key>()
    val verifiedKeys = mutableListOf<B2Key>()

    override suspend fun verify(config: B2Config, key: B2Key)
    {
        verifiedKeys += key
    }

    override suspend fun put(config: B2Config, key: B2Key, file: File, objectKey: String)
    {
        writeKeys += key
        val bytes = file.readBytes()
        objects[objectKey] = bytes
        if (objectKey.endsWith("manifest.json")) manifest = JSONObject(String(bytes))
    }

    override suspend fun delete(config: B2Config, key: B2Key, objectKey: String)
    {
        writeKeys += key
        deleted += objectKey
        objects.remove(objectKey)
    }

    override suspend fun text(config: B2Config, key: B2Key, objectKey: String): String?
    {
        readKeys += key
        if (objectKey.endsWith("manifest.json")) return manifest?.toString()
        return objects[objectKey]?.let { String(it) }
    }

    override suspend fun download(config: B2Config, key: B2Key, objectKey: String, destination: File): Boolean
    {
        readKeys += key
        val bytes = objects[objectKey] ?: return false
        destination.writeBytes(bytes)
        return true
    }
}
