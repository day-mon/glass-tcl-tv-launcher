package me.damon.glasshome.data.cloud

/** Everything needed to reach one B2 bucket, and to serve its photos over https. */
data class B2Config(
    val keyId: String,
    val applicationKey: String,
    val endpoint: String,
    val bucket: String,
    val prefix: String,
    val publicUrl: String
)
