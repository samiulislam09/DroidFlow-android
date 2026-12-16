package org.droidflow.core.platform

import android.app.Application
import android.content.Intent
import android.net.Network
import android.os.Build
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.security.cert.CertificateException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateNotYetValidException
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import org.droidflow.protocol.DeviceInfo
import org.droidflow.protocol.IdentityException
import org.droidflow.protocol.IdentityFailure
import org.droidflow.protocol.MacSession
import org.droidflow.protocol.PairingCode
import org.droidflow.protocol.PinnedServer
import org.droidflow.protocol.ProtocolException
import org.droidflow.protocol.ReconnectPolicy
import org.droidflow.protocol.WireError
import org.droidflow.protocol.wireJson

interface TrustStorage {
    suspend fun read(): String?
    suspend fun write(value: String?)
}

data class LinkState(
    val status: String = "Loading trusted Mac…",
    val trusted: Mac? = null,
    val ready: Boolean = false,
    val running: Boolean = false,
    val preview: Mac? = null,
    val phoneFingerprint: String? = null,
    val lastSync: Long? = null,
)

@Singleton
class ConnectionManager @Inject constructor(
    private val app: Application,
    private val storage: TrustStorage,
    private val facts: DeviceInfoRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val state = MutableStateFlow(LinkState())
    val link = state.asStateFlow()
    private var code: PairingCode? = null
    private var expiry: Job? = null
    private var job: Job? = null
    private var target: Mac? = null
    private lateinit var keys: PhoneKeys

    init {
        scope.launch {
            try {
                keys = withContext(Dispatchers.IO) { PhoneKeys() }
                val trusted = storage.read()?.let { keys.decrypt(it) }
                state.value = LinkState("Disconnected", trusted, ready = true)
            } catch (_: Exception) {
                state.value = LinkState("Unable to read device keys. Unlock the phone and reopen DroidFlow.")
            }
        }
    }

    fun review(input: String, overrideHost: String) {
        if (!state.value.ready || state.value.running || state.value.trusted != null) return
        dismiss()
        try {
            require(input.length <= 2048)
            val parsed = wireJson.decodeFromString<PairingCode>(input)
            val selected = parsed.copy(host = overrideHost.ifBlank { parsed.host })
            selected.validate(System.currentTimeMillis())
            PinnedServer.address(selected.host)
            code = selected
            state.update {
                it.copy(
                    preview = Mac(selected.serverId, selected.host, selected.port, selected.certificateSHA256),
                    status = "Code scanned. Check the fingerprint and tap Trust and pair.",
                    phoneFingerprint = keys.fingerprint,
                )
            }
            expiry = scope.launch {
                delay((selected.expiresAt - System.currentTimeMillis()).coerceAtLeast(0))
                if (code === selected && !state.value.running) dismiss()
            }
        } catch (_: Exception) {
            status("Invalid or expired code. Check the address and both device clocks.")
        }
    }

    fun dismiss() {
        if (state.value.running) return
        expiry?.cancel()
        code = null
        state.update { it.copy(preview = null, phoneFingerprint = null, status = "Disconnected") }
    }

    fun connect(manual: String = "") {
        val ui = state.value
        if (!ui.ready || ui.running) return
        val mac = ui.preview ?: ui.trusted ?: return
        try {
            target = if (ui.trusted != null && manual.isNotBlank()) {
                val host = manual.substringBefore(':')
                val port = manual.substringAfter(':', "").toInt()
                PinnedServer.address(host)
                require(port in 1..65535)
                mac.copy(host = host, port = port)
            } else mac
            code?.validate(System.currentTimeMillis())
            expiry?.cancel()
            state.update { it.copy(running = true, preview = null, lastSync = null, status = "Starting sharing…") }
            app.startForegroundService(Intent(app, LinkService::class.java))
        } catch (_: Exception) {
            finish("Unable to start. Check the code or enter a private IP and port.")
        }
    }

    // Invoked only by the foreground service. The pairing secret stays in process memory.
    internal fun started(stopService: () -> Unit) {
        val first = target ?: return stopService()
        if (job?.isActive == true) return
        job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            var mac = first
            var pairing = code
            var stage = "Network selection"
            var proofSent = false
            code = null
            val expiryJob = pairing?.let { invite ->
                val expires = invite.expiresAt
                launch {
                    delay((expires - System.currentTimeMillis()).coerceAtLeast(0))
                    if (state.value.trusted == null) disconnect("Code expired. Pair again.")
                }
            }
            try {
                status("Waiting for Wi-Fi…")
                app.localNetworks().distinctUntilChanged().collectLatest { network ->
                    // A network change cancels the old exchange. Never replay a one-use proof.
                    if (pairing != null && proofSent) throw IOException()
                    if (network == null) {
                        status("Waiting for Wi-Fi…")
                        return@collectLatest
                    }
                    var attempt = 0
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        try {
                            stage = "Local discovery"
                            // Two Mac app instances can share a Keychain identity, but each
                            // invitation belongs only to the listener that displayed its QR.
                            val found = if (shouldDiscover(pairing != null, attempt, first == state.value.trusted)) {
                                app.discover(mac.serverId)
                            } else null
                            val endpoint = found?.let { mac.copy(host = it.host, port = it.port) } ?: mac
                            status("Connecting to ${endpoint.host}:${endpoint.port}…")
                            stage = "Secure connection"
                            exchange(network, endpoint, pairing, { stage = it }, { proofSent = true }) {
                                stage = "Saving trust"
                                if (endpoint != state.value.trusted) {
                                    withContext(Dispatchers.IO) { storage.write(keys.encrypt(endpoint)) }
                                }
                                currentCoroutineContext().ensureActive()
                                mac = endpoint
                                pairing = null
                                expiryJob?.cancel()
                                attempt = 0
                                stage = "Device sync"
                                state.update { it.copy(trusted = mac, phoneFingerprint = null, status = "Connected") }
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            if (!shouldRetry(failure, pairing != null, proofSent, attempt, stage)) throw failure
                            val next = if (pairing != null) "Retrying the scanned address…" else "Looking for the Mac again…"
                            status("${failureText(failure, stage)} $next")
                            delay((ReconnectPolicy.delaySeconds(attempt++, Random.nextDouble()) * 1000).toLong())
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                status(failureText(failure, stage))
            } finally {
                expiryJob?.cancel()
                if (state.value.running && job === currentCoroutineContext()[Job]) {
                    finish(state.value.status)
                    stopService()
                }
            }
        }
        job?.start()
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private suspend fun exchange(
        network: Network,
        mac: Mac,
        invite: PairingCode?,
        stage: (String) -> Unit,
        sentProof: () -> Unit,
        approved: suspend () -> Unit,
    ) = coroutineScope {
        SecureChannel(mac.host, mac.port, mac.pin, network.socketFactory).use { channel ->
            try {
                channel.awaitOpen()
            } catch (failure: Exception) {
                stage(channel.stage)
                throw failure
            }
            stage("Mac challenge")
            status("Secure WebSocket open. Waiting for the Mac…")
            val session = MacSession(mac.serverId, keys.deviceId, Build.MODEL, keys.publicKey, keys::sign, invite, System.currentTimeMillis())
            val changes = Channel<DeviceInfo>(Channel.CONFLATED)
            var observer: Job? = null
            while (true) {
                val data = select<ByteArray?> {
                    channel.frames.onReceive { it }
                    changes.onReceive { session.update(it); null }
                    onTimeout(session.nextWake(System.currentTimeMillis())) { null }
                }
                val now = System.currentTimeMillis()
                if (data != null) {
                    withContext(Dispatchers.IO) { session.receive(data, now) }?.let { proof ->
                        channel.send(proof)
                        sentProof()
                        stage(if (invite == null) "Authentication" else "Mac approval")
                    }
                    if (session.awaitingApproval) status("Approve this phone on the Mac.")
                    if (session.connected && observer == null) {
                        approved()
                        observer = launch {
                            facts.observe().distinctUntilChanged().collect { info ->
                                val level = info.batteryPercent ?: return@collect
                                val charging = info.charging ?: return@collect
                                changes.send(
                                    DeviceInfo(
                                        info.model, info.manufacturer, info.model, info.androidVersion,
                                        level, charging, info.network, info.availableStorage, listOf("device.info"),
                                    ),
                                )
                            }
                        }
                    }
                    if (session.lastAck != null) state.update { it.copy(lastSync = session.lastAck) }
                }
                session.poll(now)?.let(channel::send)
            }
        }
    }

    fun disconnect(reason: String = "Disconnected") {
        finish(reason)
        job?.cancel()
        app.stopService(Intent(app, LinkService::class.java))
    }

    fun forget() {
        disconnect()
        state.value = LinkState("Removing trust…")
        scope.launch {
            job?.cancelAndJoin()
            try {
                storage.write(null)
                withContext(Dispatchers.IO) {
                    keys.forget()
                    keys = PhoneKeys()
                }
                state.value = LinkState("Mac removed", ready = true)
            } catch (_: Exception) {
                state.value = LinkState("Couldn’t finish removing trust. Unlock and reopen the app.")
            }
        }
    }

    private fun status(text: String) = state.update { it.copy(status = text) }

    private fun finish(reason: String) {
        code = null
        target = null
        state.update { it.copy(status = reason, running = false, phoneFingerprint = null, preview = null) }
    }
}

internal fun shouldDiscover(pairing: Boolean, attempt: Int, savedEndpoint: Boolean): Boolean =
    !pairing && (savedEndpoint || attempt > 0)

internal fun shouldRetry(failure: Exception, pairing: Boolean, proofSent: Boolean, attempt: Int, stage: String): Boolean {
    if (failure is SSLException || failure is java.net.ProtocolException || stage == "Saving trust") return false
    if (pairing) return !proofSent && attempt < 1 && failure is IOException
    return failure is IOException || (failure is ProtocolException && failure.reason == WireError.EXPIRED)
}

// Never include exceptions' messages, URLs, peer-supplied close reasons or frame contents.
internal fun failureText(failure: Exception, stage: String): String = when {
    stage == "Saving trust" -> "Couldn’t save Mac trust. Unlock the phone and check storage."
    failure is SSLPeerUnverifiedException -> "Mac identity check failed. Verify the fingerprint and scan a new code."
    failure is SSLException -> tlsFailureText(failure, stage)
    failure is ConnectException -> "TCP connection failed. Check Mac sharing, the port and Local Network access."
    failure is NoRouteToHostException -> "No route to the Mac. Use the same private Wi-Fi and check VPN settings."
    failure is SocketTimeoutException && stage == "TCP" ->
        "TCP timed out. Check Mac Local Network access and use the same Wi-Fi without guest isolation."
    failure is SocketTimeoutException -> "$stage timed out. Check sharing on the Mac."
    failure is ProtocolException && failure.reason == WireError.EXPIRED ->
        "$stage expired. Check automatic time on both devices and scan a fresh code."
    failure is ProtocolException -> "$stage rejected (${failure.reason}). Check both app versions."
    failure is java.security.GeneralSecurityException -> "Phone key unavailable. Unlock the phone and try again."
    failure is SecurityException -> "$stage blocked. Check network permissions."
    stage == "Mac approval" -> "Connection closed during Mac approval. Check the Mac and scan a fresh code."
    else -> "$stage failed (${failure.javaClass.simpleName}). Check the Mac for details."
}

private fun tlsFailureText(failure: SSLException, stage: String): String {
    val causes = generateSequence<Throwable>(failure) { it.cause }.take(8).toList()
    val identity = causes.filterIsInstance<IdentityException>().firstOrNull()
    return when {
        identity?.reason == IdentityFailure.PIN -> "Mac fingerprint changed. Stop and verify the Mac before scanning again."
        identity != null -> "Mac certificate rejected (${identity.reason}). Check the Mac’s sharing identity."
        causes.any { it is CertificateExpiredException } -> "Mac certificate expired. Check the dates on both devices."
        causes.any { it is CertificateNotYetValidException } -> "Mac certificate isn’t valid yet. Check both device clocks."
        causes.any { it is CertificateException } -> "Android couldn’t validate the Mac certificate."
        causes.any { it is SocketTimeoutException } -> "$stage timed out. Check for a Keychain prompt on the Mac."
        causes.any { it is java.io.EOFException } -> "Mac closed the connection during $stage. Check its TLS status."
        else -> "$stage failed (${failure.javaClass.simpleName}). Check the Mac for a TLS error or Keychain prompt."
    }
}
