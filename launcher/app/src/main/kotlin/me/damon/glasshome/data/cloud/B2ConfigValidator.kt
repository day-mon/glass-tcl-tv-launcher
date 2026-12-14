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
        publicUrl = config.publicUrl.trimEnd('/')
    )

    fun check(config: B2Config)
    {
        problemWith(config)?.let { throw it }
    }

    private fun problemWith(config: B2Config): PhotoManagerError? = when
    {
        !hasCredentials(config) -> PhotoManagerError("B2 key ID and application key are required")

        config.bucket.isBlank() -> PhotoManagerError("Bucket name is required")

        !isEndpoint(config.endpoint) ->
            PhotoManagerError("Use a B2 S3 endpoint like https://s3.us-west-001.backblazeb2.com")

        !config.publicUrl.startsWith("https://") -> PhotoManagerError("Public URL must use https")

        !isPrefix(config.prefix) ->
            PhotoManagerError("Prefix can contain letters, numbers, slashes, dashes and underscores")

        else -> null
    }

    private fun hasCredentials(config: B2Config): Boolean =
        config.keyId.isNotBlank() && config.applicationKey.isNotBlank()

    private fun isEndpoint(endpoint: String): Boolean = ENDPOINT.matches(endpoint)

    private fun isPrefix(prefix: String): Boolean = PREFIX.matches(prefix) && ".." !in prefix
}
