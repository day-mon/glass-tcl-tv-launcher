package me.damon.glasshome.data.cloud

/** Rejects an unusable B2 configuration before anything is written or uploaded. */
object B2ConfigValidator
{
    private val ENDPOINT = Regex("^https://s3\\.[a-z0-9-]+\\.backblazeb2\\.com/?$")
    private val PREFIX = Regex("^[A-Za-z0-9/_-]+$")

    /** Trims what the phone's form cannot be trusted to trim. */
    fun normalize(config: B2Config): B2Config = config.copy(
        endpoint = config.endpoint.trimEnd('/'),
        prefix = config.prefix.trim('/'),
        read = config.read.trimmed(),
        manager = config.manager?.trimmed()
    )

    fun check(config: B2Config)
    {
        problemWith(config)?.let { throw it }
    }

    private fun problemWith(config: B2Config): PhotoManagerError? = when
    {
        config.read.isBlank() -> PhotoManagerError("The read key ID and secret are required")

        config.bucket.isBlank() -> PhotoManagerError("Bucket name is required")

        !isEndpoint(config.endpoint) ->
            PhotoManagerError("Use a B2 S3 endpoint like https://s3.us-west-001.backblazeb2.com")

        !isPrefix(config.prefix) ->
            PhotoManagerError("Prefix can contain letters, numbers, slashes, dashes and underscores")

        config.manager != null && config.manager.isBlank() ->
            PhotoManagerError("The manager key needs both an ID and a secret, or leave both blank")

        else -> null
    }

    private fun B2Key.trimmed(): B2Key = B2Key(id.trim(), secret.trim())

    private fun isEndpoint(endpoint: String): Boolean = ENDPOINT.matches(endpoint)

    private fun isPrefix(prefix: String): Boolean = PREFIX.matches(prefix) && ".." !in prefix
}
