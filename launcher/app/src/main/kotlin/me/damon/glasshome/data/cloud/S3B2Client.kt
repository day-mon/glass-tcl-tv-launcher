package me.damon.glasshome.data.cloud

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.model.DeleteObjectRequest
import aws.sdk.kotlin.services.s3.model.GetObjectRequest
import aws.sdk.kotlin.services.s3.model.HeadBucketRequest
import aws.sdk.kotlin.services.s3.model.PutObjectRequest
import aws.smithy.kotlin.runtime.auth.awscredentials.Credentials
import aws.smithy.kotlin.runtime.auth.awscredentials.CredentialsProvider
import aws.smithy.kotlin.runtime.collections.Attributes
import aws.smithy.kotlin.runtime.content.ByteStream
import aws.smithy.kotlin.runtime.content.writeToFile
import aws.smithy.kotlin.runtime.net.url.Url
import java.io.File

/** Native-suspend S3 operations against a private B2 bucket. */
class S3B2Client : B2Transport
{
    @Volatile private var cached: Session? = null

    override suspend fun verify(config: B2Config, key: B2Key)
    {
        client(config, key).headBucket(HeadBucketRequest { bucket = config.bucket })
    }

    override suspend fun put(config: B2Config, key: B2Key, file: File, objectKey: String)
    {
        client(config, key).putObject(PutObjectRequest {
            bucket = config.bucket
            this.key = objectKey
            body = ByteStream.fromBytes(file.readBytes())
            contentType = if (objectKey.endsWith(".json")) "application/json" else "image/jpeg"
        })
    }

    override suspend fun delete(config: B2Config, key: B2Key, objectKey: String)
    {
        client(config, key).deleteObject(DeleteObjectRequest {
            bucket = config.bucket
            this.key = objectKey
        })
    }

    override suspend fun text(config: B2Config, key: B2Key, objectKey: String): String?
    {
        val file = File.createTempFile("glasshome-object", ".json")
        return try
        {
            if (download(config, key, objectKey, file)) file.readText() else null
        }
        finally
        {
            file.delete()
        }
    }

    override suspend fun download(config: B2Config, key: B2Key, objectKey: String, destination: File): Boolean
    {
        destination.parentFile?.mkdirs()
        return try
        {
            client(config, key).getObject(GetObjectRequest {
                bucket = config.bucket
                this.key = objectKey
            }) { response -> response.body?.writeToFile(destination) }
            destination.isFile && destination.length() > 0L
        }
        catch (error: Exception)
        {
            destination.delete()
            false
        }
    }

    private fun client(config: B2Config, key: B2Key): S3Client
    {
        cached?.let { if (it.matches(config, key)) return it.client }
        return synchronized(this) {
            cached?.let { if (it.matches(config, key)) return it.client }
            val created = S3Client {
                region = config.endpoint.removePrefix("https://s3.").substringBefore(".backblazeb2.com")
                endpointUrl = Url.parse(config.endpoint)
                forcePathStyle = true
                credentialsProvider = StaticCredentials(key)
            }
            cached = Session(config, key, created)
            created
        }
    }

    private data class Session(val config: B2Config, val key: B2Key, val client: S3Client)
    {
        fun matches(other: B2Config, otherKey: B2Key): Boolean = config == other && key == otherKey
    }

    private class StaticCredentials(key: B2Key) : CredentialsProvider
    {
        private val credentials = Credentials(accessKeyId = key.id, secretAccessKey = key.secret)

        override suspend fun resolve(attributes: Attributes): Credentials = credentials
    }
}
