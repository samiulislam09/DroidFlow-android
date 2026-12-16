package org.droidflow.core.platform

import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.droidflow.protocol.PinnedServer

// OkHttp 4 disables EventListener for WebSockets. Its layered socket is created
// only after TCP connects. Keep the original TLS provider and all pin checks.
private class ObservedTls(private val factory: SSLSocketFactory) : SSLSocketFactory() {
    @Volatile var stage = "TCP"
        private set

    override fun createSocket(socket: Socket, host: String, port: Int, autoClose: Boolean): Socket {
        stage = "TLS"
        val tls = factory.createSocket(socket, host, port, autoClose) as SSLSocket
        tls.addHandshakeCompletedListener { stage = "WebSocket upgrade" }
        return tls
    }

    override fun getDefaultCipherSuites() = factory.defaultCipherSuites
    override fun getSupportedCipherSuites() = factory.supportedCipherSuites
    override fun createSocket() = factory.createSocket()
    override fun createSocket(host: String, port: Int) = factory.createSocket(host, port)
    override fun createSocket(host: InetAddress, port: Int) = factory.createSocket(host, port)
    override fun createSocket(host: String, port: Int, local: InetAddress, bindPort: Int) =
        factory.createSocket(host, port, local, bindPort)
    override fun createSocket(host: InetAddress, port: Int, local: InetAddress, bindPort: Int) =
        factory.createSocket(host, port, local, bindPort)
}

class SecureChannel(host: String, port: Int, pin: String, sockets: javax.net.SocketFactory) : AutoCloseable {
    private val opened = CompletableDeferred<Unit>()
    private val transport: ObservedTls
    private val verifier = PinnedServer(pin)
    internal val stage get() = if (verifier.verified && transport.stage == "TLS") "TLS after certificate verification" else transport.stage
    private val messages = Channel<ByteArray>(capacity = 16)
    private val socket: WebSocket
    private val client: OkHttpClient

    init {
        val address = PinnedServer.address(host)
        val tls = SSLContext.getInstance("TLS").apply { init(null, arrayOf(verifier), null) }
        transport = ObservedTls(tls.socketFactory)
        client = OkHttpClient.Builder()
            .sslSocketFactory(transport, verifier)
            .connectionSpecs(listOf(ConnectionSpec.RESTRICTED_TLS))
            .proxy(Proxy.NO_PROXY)
            .socketFactory(sockets)
            .dns(object : okhttp3.Dns {
                override fun lookup(hostname: String): List<java.net.InetAddress> {
                    require(hostname == PinnedServer.HOST)
                    return listOf(address)
                }
            })
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder().url("wss://droidflow.local:$port/v1").build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                opened.complete(Unit)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text.length > 65_536 || messages.trySend(text.toByteArray()).isFailure) {
                    messages.close(IOException())
                    webSocket.cancel()
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                messages.close(IOException())
                webSocket.cancel()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                opened.completeExceptionally(t)
                messages.close(t)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                messages.close(IOException())
            }
        })
    }

    internal val frames: kotlinx.coroutines.channels.ReceiveChannel<ByteArray> get() = messages

    internal suspend fun awaitOpen() {
        withTimeoutOrNull(15_000) { opened.await() } ?: throw SocketTimeoutException()
    }

    fun send(value: String) {
        if (!socket.send(value)) throw IOException()
    }

    override fun close() {
        opened.cancel()
        socket.cancel()
        messages.cancel()
        client.connectionPool.evictAll()
        client.dispatcher.executorService.shutdown()
    }
}
