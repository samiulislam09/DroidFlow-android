package org.droidflow.core.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull
import org.droidflow.protocol.PinnedServer

internal data class Endpoint(val host: String, val port: Int)

internal fun Context.localNetworks() = callbackFlow<Network?> {
    val manager = requireNotNull(getSystemService(ConnectivityManager::class.java))
    val request = NetworkRequest.Builder()
        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
        .build()
    val available = linkedSetOf<Network>()
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            available.add(network)
            trySend(available.last())
        }

        override fun onLost(network: Network) {
            available.remove(network)
            trySend(available.lastOrNull())
        }
    }
    manager.registerNetworkCallback(request, callback)
    awaitClose { manager.unregisterNetworkCallback(callback) }
}

// The older resolver also works on API 31 and 32. Never use discovery as trust.
@Suppress("DEPRECATION")
internal suspend fun Context.discover(serverId: String): Endpoint? = withTimeoutOrNull(4_000) {
    callbackFlow<Endpoint> {
        val manager = requireNotNull(getSystemService(NsdManager::class.java))
        val resolver = object : NsdManager.ResolveListener {
            override fun onResolveFailed(service: NsdServiceInfo, code: Int) { close() }

            override fun onServiceResolved(service: NsdServiceInfo) {
                val host = service.host?.hostAddress
                if (host != null && service.port in 1..65535 && runCatching { PinnedServer.address(host) }.isSuccess) {
                    trySend(Endpoint(host, service.port))
                }
                close()
            }
        }
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) = Unit
            override fun onDiscoveryStopped(type: String) = Unit
            override fun onStartDiscoveryFailed(type: String, code: Int) { close() }
            override fun onStopDiscoveryFailed(type: String, code: Int) = Unit
            override fun onServiceLost(service: NsdServiceInfo) = Unit
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceName == "DroidFlow-$serverId") {
                    runCatching { manager.resolveService(service, resolver) }.onFailure { close() }
                }
            }
        }
        try {
            manager.discoverServices("_droidflow._tcp.", NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: IllegalArgumentException) {
            close()
            return@callbackFlow
        }
        awaitClose { runCatching { manager.stopServiceDiscovery(listener) } }
    }.firstOrNull()
}
