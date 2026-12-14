package me.damon.glasshome.data.cloud

/** One B2 application key. Read and write are deliberately separate so a leak is bounded. */
data class B2Key(
    val id: String,
    val secret: String
)
{
    fun isBlank(): Boolean = id.isBlank() || secret.isBlank()
}

/** Where the wallpapers live. Access is by key, never by a public URL. */
data class B2Config(
    val endpoint: String,
    val bucket: String,
    val prefix: String,
    val read: B2Key,
    val manager: B2Key?
)
