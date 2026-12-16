package org.droidflow.protocol

import java.util.Base64
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

// All calls belong to a single connection coroutine. Only device snapshots are retryable.
class MacSession(
    private val serverId: String,
    private val deviceId: String,
    private val name: String,
    private val key: ByteArray,
    private val sign: (ByteArray) -> ByteArray,
    private var invitation: PairingCode?,
    now: Long,
) {
    private enum class State { CHALLENGE, CONFIRM, ACCEPT, READY }

    private var state = State.CHALLENGE
    private var deadline = now + 15_000
    private var session = ""
    private var incoming: SessionGuard? = null
    private var sequence = 0L
    private var lastSend = now
    private var pending: Envelope? = null
    private var acknowledgedId: String? = null
    private var retryAt = 0L
    private var retries = 0
    private var latest: DeviceInfo? = null
    private var sent: DeviceInfo? = null
    val connected get() = state == State.READY
    val awaitingApproval get() = state == State.CONFIRM
    var lastAck: Long? = null
        private set

    private inline fun <reified T> frame(type: String, payload: T, now: Long): Envelope {
        lastSend = now
        return Envelope(
            deviceId = deviceId,
            sessionId = session,
            sequence = ++sequence,
            type = type,
            timestamp = now,
            payload = wireJson.encodeToJsonElement(payload).jsonObject,
        )
    }

    fun receive(data: ByteArray, now: Long): String? {
        if (now >= deadline) throw ProtocolException(WireError.EXPIRED)
        val message = Envelope.parse(data)
        if (state == State.CHALLENGE) {
            requireWire(message.type == "auth.challenge" && message.sequence == 1L)
            session = message.sessionId
            incoming = SessionGuard(serverId, session)
        }
        if (!checkNotNull(incoming).accept(message, now)) return null
        when (state) {
            State.CHALLENGE -> {
                val challenge = message.decode<Challenge>()
                if (challenge.serverId != serverId) throw ProtocolException(WireError.UNAUTHORIZED)
                if (now >= challenge.expiresAt) throw ProtocolException(WireError.EXPIRED)
                val code = invitation
                code?.validate(now)
                requireWire(code == null || code.serverId == serverId)
                val bytes = AuthenticationProof.data(serverId, session, challenge.nonce, deviceId)
                val encoder = Base64.getEncoder()
                val auth = Authentication(encoder.encodeToString(key), encoder.encodeToString(sign(bytes)), name, code?.secret)
                state = if (code == null) State.ACCEPT else State.CONFIRM
                deadline = code?.expiresAt ?: (now + 15_000)
                invitation = null
                return wireJson.encodeToString(frame(if (code == null) "auth.proof" else "pairing.request", auth, now))
            }
            State.CONFIRM -> {
                requireWire(message.type == "pairing.confirm" && message.decode<PairingConfirmation>().approved)
                state = State.ACCEPT
                deadline = now + 15_000
            }
            State.ACCEPT -> {
                requireWire(message.type == "auth.accepted")
                requireWire(message.decode<Accepted>().capabilities == listOf("device.info"))
                state = State.READY
                deadline = now + 75_000
            }
            State.READY -> {
                when (message.type) {
                    "heartbeat" -> Unit
                    "ack" -> {
                        val id = message.decode<Acknowledgement>().messageId
                        if (id == acknowledgedId) return null
                        requireWire(id == pending?.id)
                        acknowledgedId = id
                        lastAck = now
                        pending = null
                    }
                    else -> throw ProtocolException(WireError.UNSUPPORTED)
                }
                deadline = now + 75_000
            }
        }
        return null
    }

    fun update(snapshot: DeviceInfo) {
        snapshot.validate()
        latest = snapshot
    }

    fun nextWake(now: Long): Long {
        val limit = if (connected) minOf(deadline, lastSend + 30_000) else deadline
        val wake = if (pending == null) limit else minOf(limit, retryAt)
        return (wake - now).coerceAtLeast(0)
    }

    fun poll(now: Long): String? {
        if (now >= deadline) throw ProtocolException(WireError.EXPIRED)
        if (!connected) return null
        val outstanding = pending
        val snapshot = latest
        val message = when {
            outstanding != null && now >= retryAt -> {
                if (++retries > 3) throw ProtocolException(WireError.EXPIRED)
                retryAt = now + 5_000
                outstanding
            }
            outstanding == null && snapshot != null && snapshot != sent -> {
                sent = snapshot
                retries = 0
                retryAt = now + 5_000
                frame("device.info", snapshot, now).also { pending = it }
            }
            now - lastSend >= 30_000 -> frame("heartbeat", Heartbeat(now), now)
            else -> return null
        }
        return wireJson.encodeToString(message)
    }
}
