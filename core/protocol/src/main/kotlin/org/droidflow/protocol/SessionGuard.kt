package org.droidflow.protocol

import java.io.File
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import kotlin.math.min
import kotlin.math.pow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

class SessionGuard(private val deviceId: String, private val sessionId: String) {
    private var sequence = 0L
    private val seen = mutableMapOf<String, ByteArray>()
    private var windowStart = 0L
    private var count = 0

    fun accept(message: Envelope, now: Long): Boolean {
        if (message.deviceId != deviceId || message.sessionId != sessionId) fail(WireError.UNAUTHORIZED)
        if (message.timestamp < now - 120_000 || message.timestamp > now + 120_000) fail(WireError.EXPIRED)
        if (now - windowStart >= 1_000) {
            windowStart = now
            count = 0
        }
        count += 1
        if (count > 30) fail(WireError.RATE_LIMITED)
        val digest = MessageDigest.getInstance("SHA-256").digest(
            canonical(wireJson.parseToJsonElement(wireJson.encodeToString(message))).toString().toByteArray(),
        )
        seen[message.id]?.let {
            if (!MessageDigest.isEqual(it, digest)) fail(WireError.REPLAY)
            return false
        }
        if (message.sequence <= sequence) fail(WireError.REPLAY)
        if (seen.size >= 100_000) fail(WireError.EXPIRED)
        sequence = message.sequence
        seen[message.id] = digest
        return true
    }
}

private fun canonical(value: JsonElement): JsonElement = when (value) {
    is JsonObject -> JsonObject(value.toSortedMap().mapValues { canonical(it.value) })
    is JsonArray -> JsonArray(value.map(::canonical))
    else -> value
}

private fun fail(reason: WireError): Nothing = throw ProtocolException(reason)

object AuthenticationProof {
    fun data(serverId: String, sessionId: String, nonce: String, deviceId: String): ByteArray =
        "DroidFlow/1.0\n$serverId\n$sessionId\n$nonce\n$deviceId".toByteArray(Charsets.UTF_8)

    fun verify(publicKey: ByteArray, signature: ByteArray, message: ByteArray): Boolean = runCatching {
        require(publicKey.size == 65 && publicKey[0] == 4.toByte())
        // Standard ASN.1 SPKI header for an uncompressed NIST P-256 public key.
        val header = byteArrayOf(0x30, 0x59, 0x30, 0x13, 0x06, 0x07, 0x2a, 0x86.toByte(), 0x48, 0xce.toByte(), 0x3d, 0x02, 0x01, 0x06, 0x08, 0x2a, 0x86.toByte(), 0x48, 0xce.toByte(), 0x3d, 0x03, 0x01, 0x07, 0x03, 0x42, 0x00)
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(header + publicKey))
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(message)
            verify(signature)
        }
    }.getOrDefault(false)
}

object ReconnectPolicy {
    fun delaySeconds(attempt: Int, jitter: Double): Double =
        min(60.0, 2.0.pow(attempt.coerceIn(0, 6))) * (0.5 + jitter.coerceIn(0.0, 1.0) * 0.5)
}

object TransferSafety {
    fun validateFilename(name: String) {
        requireWire(name.isNotEmpty() && name.toByteArray().size <= 240 && !name.startsWith('.'))
        requireWire(name.none { it == '/' || it == '\\' || it == ':' || it.code < 32 || it.code == 127 })
    }

    fun sha256(file: File): String {
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(65_536)
            while (true) {
                val count = input.read(buffer)
                if (count == -1) break
                hash.update(buffer, 0, count)
            }
        }
        return hash.digest().joinToString("") { "%02x".format(it) }
    }
}
