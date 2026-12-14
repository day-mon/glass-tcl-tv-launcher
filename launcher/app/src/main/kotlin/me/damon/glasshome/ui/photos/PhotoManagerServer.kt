package me.damon.glasshome.ui.photos

import android.content.Context
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import me.damon.glasshome.data.cloud.B2PhotoService
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.UUID

/** A pairing-protected management server that exists only while its activity is visible. */
class PhotoManagerServer(
    private val context: Context,
    private val service: B2PhotoService,
    private val port: Int = PORT
)
{
    private val token = UUID.randomUUID().toString().replace("-", "")
    private var server: EmbeddedServer<*, *>? = null

    val pairUrl: String = "http://${localAddress()}:$port/pair?token=$token"

    fun start()
    {
        if (server != null) return
        val routes = PhotoManagerRoutes(service, PhotoUploads(context, service), PhotoAssets(context), token)
        server = embeddedServer(CIO, port = port, host = "0.0.0.0") { routes.mount(this) }
            .apply { start(wait = false) }
    }

    fun stop()
    {
        server?.stop(GRACE_MS, TIMEOUT_MS)
        server = null
    }

    /** The LAN address a phone can reach; fall back to loopback when the TV is offline. */
    private fun localAddress(): String = NetworkInterface.getNetworkInterfaces().toList()
        .flatMap { it.inetAddresses.toList() }
        .firstOrNull { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
        ?.hostAddress
        ?: "127.0.0.1"

    private companion object
    {
        private const val PORT = 8765
        private const val GRACE_MS = 500L
        private const val TIMEOUT_MS = 1_000L
    }
}
