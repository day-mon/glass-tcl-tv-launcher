package me.damon.glasshome.data.cloud

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.model.DeleteObjectRequest
import aws.sdk.kotlin.services.s3.model.HeadBucketRequest
import aws.sdk.kotlin.services.s3.model.PutObjectRequest
import aws.smithy.kotlin.runtime.auth.awscredentials.Credentials
import aws.smithy.kotlin.runtime.auth.awscredentials.CredentialsProvider
import aws.smithy.kotlin.runtime.collections.Attributes
import aws.smithy.kotlin.runtime.content.ByteStream
import aws.smithy.kotlin.runtime.net.url.Url
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import org.json.JSONObject
import java.io.File

interface B2Transport
{
    suspend fun authorize(config: B2Config): B2Session

    suspend fun upload(session: B2Session, file: File, key: String)

    suspend fun delete(session: B2Session, key: String)

    suspend fun fetchText(url: String): String?
}

/** Native-suspend S3 operations for B2, plus unsigned public manifest downloads. */
class S3B2Client(
    private val httpClient: HttpClient = HttpClient(CIO) {
        install(HttpTimeout) {
            requestTimeoutMillis = REQUEST_TIMEOUT_MS
            connectTimeoutMillis = CONNECT_TIMEOUT_MS
            socketTimeoutMillis = REQUEST_TIMEOUT_MS
        }
    }
) : B2Transport
{
    @Volatile private var client: Pair<B2Config, S3Client>? = null

    override suspend fun authorize(config: B2Config): B2Session
    {
        client(config).headBucket(HeadBucketRequest { bucket = config.bucket })
        return B2Session(config)
    }

    override suspend fun upload(session: B2Session, file: File, key: String)
    {
        client(session.config).putObject(PutObjectRequest {
            bucket = session.config.bucket
            this.key = key
            body = ByteStream.fromBytes(file.readBytes())
            contentType = if (key.endsWith(".json")) "application/json" else "image/jpeg"
        })
    }

    override suspend fun delete(session: B2Session, key: String)
    {
        client(session.config).deleteObject(DeleteObjectRequest {
            bucket = session.config.bucket
            this.key = key
        })
    }

    override suspend fun fetchText(url: String): String?
    {
        val response = httpClient.get(url)
        if (response.status == HttpStatusCode.NotFound) return null
        val body = response.textOrThrow()
        if (body.length > MAX_MANIFEST_BYTES) throw PhotoManagerError("Manifest is too large", 502)
        return body
    }

    private fun client(config: B2Config): S3Client
    {
        client?.let { (existing, client) -> if (existing == config) return client }
        return synchronized(this) {
            client?.let { (existing, client) -> if (existing == config) return client }
            val created = S3Client {
                region = config.endpoint.removePrefix("https://s3.").substringBefore(".backblazeb2.com")
                endpointUrl = Url.parse(config.endpoint)
                forcePathStyle = true
                credentialsProvider = B2CredentialsProvider(config)
            }
            client = config to created
            created
        }
    }

    private suspend fun HttpResponse.textOrThrow(): String
    {
        val text = bodyAsText()
        if (status.value in 200..299) return text
        val message = try { JSONObject(text).optString("message") } catch (_: Exception) { "" }
        throw PhotoManagerError(message.ifBlank { "Download failed (${status.value})" }, 502)
    }

    private class B2CredentialsProvider(config: B2Config) : CredentialsProvider
    {
        private val credentials = Credentials(
            accessKeyId = config.keyId,
            secretAccessKey = config.applicationKey
        )

        override suspend fun resolve(attributes: Attributes): Credentials = credentials
    }

    private companion object
    {
        private const val CONNECT_TIMEOUT_MS = 15_000L
        private const val REQUEST_TIMEOUT_MS = 60_000L
        private const val MAX_MANIFEST_BYTES = 2 * 1024 * 1024
    }
}
