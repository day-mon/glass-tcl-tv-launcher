package me.damon.glasshome.data.cloud

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class FakeB2Transport : B2Transport
{
    var manifest: JSONObject? = JSONObject().put("version", 1).put("albums", JSONArray())
    var rawResponse: String? = null
    val uploads = mutableMapOf<String, ByteArray>()
    val deleted = mutableListOf<String>()

    override suspend fun authorize(config: B2Config): B2Session = B2Session(config)

    override suspend fun upload(session: B2Session, file: File, key: String)
    {
        val bytes = file.readBytes()
        uploads[key] = bytes
        if (key.endsWith("manifest.json")) manifest = JSONObject(String(bytes))
    }

    override suspend fun delete(session: B2Session, key: String)
    {
        deleted += key
    }

    override suspend fun fetchText(url: String): String? = rawResponse ?: manifest?.toString()
}
