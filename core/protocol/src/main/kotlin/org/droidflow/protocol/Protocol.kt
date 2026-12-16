package org.droidflow.protocol

import java.util.Base64
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

enum class WireError { OVERSIZED, MALFORMED, VERSION, EXPIRED, REPLAY, UNAUTHORIZED, RATE_LIMITED, UNSUPPORTED }

class ProtocolException(val reason: WireError) : IllegalArgumentException(reason.name)

val wireJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

@Serializable
data class Envelope(
    val protocolVersion: String = "1.0",
    val id: String = UUID.randomUUID().toString(),
    val type: String,
    val timestamp: Long = System.currentTimeMillis(),
    val deviceId: String,
    val sessionId: String,
    val sequence: Long,
    val payload: JsonObject,
) {
    inline fun <reified T> decode(): T = wireJson.decodeFromJsonElement(payload)

    fun validatePayload() {
        when (type) {
            "auth.challenge" -> decode<Challenge>().also {
                requireWire(it.nonce.bytes()?.size == 32 && validUUID(it.serverId) && "1.0" in it.versions)
            }
            "auth.proof", "pairing.request" -> decode<Authentication>().also {
                requireWire(it.publicKey.bytes()?.size == 65)
                val signature = it.signature.bytes()
                requireWire(signature != null && signature.size in 8..80)
                requireWire(it.name.isNotEmpty() && it.name.toByteArray().size <= 128)
                requireWire(it.secret == null || it.secret.bytes()?.size == 32)
                requireWire(type != "pairing.request" || it.secret != null)
            }
            "auth.accepted" -> requireWire(decode<Accepted>().capabilities.size <= 32)
            "pairing.confirm" -> decode<PairingConfirmation>()
            "device.info" -> decode<DeviceInfo>().validate()
            "device.capabilities" -> requireWire(decode<Capabilities>().enabled.size <= 32)
            "heartbeat" -> decode<Heartbeat>()
            "ack" -> requireWire(validUUID(decode<Acknowledgement>().messageId))
            "error" -> requireWire(decode<ProtocolFailure>().code.toByteArray().size <= 64)
            else -> throw ProtocolException(WireError.UNSUPPORTED)
        }
    }

    companion object {
        fun parse(data: ByteArray): Envelope {
            if (data.size > 65_536) throw ProtocolException(WireError.OVERSIZED)
            val objectValue = wireJson.parseToJsonElement(data.decodeToString(throwOnInvalidSequence = true)) as? JsonObject
                ?: throw ProtocolException(WireError.MALFORMED)
            requireWire(objectValue.keys.containsAll(listOf("protocolVersion", "id", "type", "timestamp", "deviceId", "sessionId", "sequence", "payload")))
            val value = wireJson.decodeFromJsonElement<Envelope>(objectValue)
            if (value.protocolVersion != "1.0") throw ProtocolException(WireError.VERSION)
            requireWire(validUUID(value.id) && validUUID(value.deviceId) && validUUID(value.sessionId))
            requireWire(value.sequence in 1..9_007_199_254_740_991L && value.type.toByteArray().size <= 64)
            value.validatePayload()
            return value
        }
    }
}

fun requireWire(condition: Boolean) {
    if (!condition) throw ProtocolException(WireError.MALFORMED)
}

fun validUUID(value: String): Boolean =
    value.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))

fun String.bytes(): ByteArray? = runCatching { Base64.getDecoder().decode(this) }.getOrNull()

@Serializable
data class Challenge(val nonce: String, val serverId: String, val expiresAt: Long, val versions: List<String>)

@Serializable
data class Authentication(val publicKey: String, val signature: String, val name: String, val secret: String? = null)

@Serializable
data class Accepted(val capabilities: List<String>)

@Serializable
data class PairingConfirmation(val approved: Boolean)

@Serializable
data class Heartbeat(val sentAt: Long)

@Serializable
data class Acknowledgement(val messageId: String)

@Serializable
data class ProtocolFailure(val code: String, val messageId: String? = null)

@Serializable
data class Capabilities(val enabled: List<String>)

@Serializable
data class DeviceInfo(
    val name: String,
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val batteryPercent: Int,
    val charging: Boolean,
    val network: String,
    val availableStorage: Long,
    val capabilities: List<String>,
) {
    fun validate() {
        requireWire(batteryPercent in 0..100 && availableStorage >= 0)
        requireWire(listOf(name, manufacturer, model, androidVersion, network).all { it.toByteArray().size <= 256 })
        requireWire(capabilities.size <= 32)
    }
}

@Serializable
data class PairingCode(
    val version: String,
    val serverId: String,
    val host: String,
    val port: Int,
    val certificateSHA256: String,
    val secret: String,
    val expiresAt: Long,
) {
    fun validate(now: Long) {
        requireWire(version == "1.0" && validUUID(serverId) && port in 1..65535)
        requireWire(host.isNotEmpty() && host.toByteArray().size <= 253 && host.none { it in "/?#@\r\n" })
        requireWire(certificateSHA256.matches(Regex("[0-9a-fA-F]{64}")) && secret.bytes()?.size == 32)
        if (expiresAt <= now || expiresAt - now > 300_000) throw ProtocolException(WireError.EXPIRED)
    }
}
