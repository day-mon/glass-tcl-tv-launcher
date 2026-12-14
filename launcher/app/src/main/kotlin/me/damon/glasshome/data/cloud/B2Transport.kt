package me.damon.glasshome.data.cloud

import java.io.File

/** What the photo manager needs from B2, so a test can answer without a network. */
interface B2Transport
{
    suspend fun authorize(config: B2Config): B2Session

    suspend fun upload(session: B2Session, file: File, key: String)

    suspend fun delete(session: B2Session, key: String)

    suspend fun fetchText(url: String): String?
}
