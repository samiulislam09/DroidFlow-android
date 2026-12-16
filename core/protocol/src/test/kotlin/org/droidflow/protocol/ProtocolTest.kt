package org.droidflow.protocol

import java.io.File
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolTest {
    private val device = "11111111-1111-4111-8111-111111111111"
    private val session = "22222222-2222-4222-8222-222222222222"
    private val now = 1_760_000_000_000L

    @Serializable
    private data class Fixture(val file: String, val valid: Boolean)

    private fun message(sequence: Long = 1): Envelope = Envelope(
        type = "heartbeat",
        timestamp = now,
        deviceId = device,
        sessionId = session,
        sequence = sequence,
        payload = buildJsonObject { put("sentAt", now) },
    )

    @Test
    fun sharedContractFixtures() {
        val directory = File(requireNotNull(System.getProperty("droidflow.contracts")))
        val cases = wireJson.decodeFromString<List<Fixture>>(File(directory, "cases.json").readText())
        cases.forEach { fixture ->
            val result = runCatching { Envelope.parse(File(directory, fixture.file).readBytes()) }
            assertEquals(fixture.file, fixture.valid, result.isSuccess)
        }
    }

    @Test
    fun roundTrip() {
        assertEquals("heartbeat", Envelope.parse(wireJson.encodeToString(message()).toByteArray()).type)
    }

    @Test
    fun oversizedRejected() {
        assertThrows(ProtocolException::class.java) { Envelope.parse(ByteArray(65_537)) }
    }

    @Test
    fun duplicateNotAppliedTwice() {
        val guard = SessionGuard(device, session)
        val value = message()
        assertTrue(guard.accept(value, now))
        assertFalse(guard.accept(value, now))
    }

    @Test
    fun alteredDuplicateRejected() {
        val guard = SessionGuard(device, session)
        val value = message()
        guard.accept(value, now)
        assertThrows(ProtocolException::class.java) { guard.accept(value.copy(sequence = 2), now) }
    }

    @Test
    fun wrongDeviceRejected() {
        assertThrows(ProtocolException::class.java) { SessionGuard(UUID.randomUUID().toString(), session).accept(message(), now) }
    }

    @Test
    fun wrongSessionRejected() {
        assertThrows(ProtocolException::class.java) { SessionGuard(device, UUID.randomUUID().toString()).accept(message(), now) }
    }

    @Test
    fun staleRejected() {
        assertThrows(ProtocolException::class.java) { SessionGuard(device, session).accept(message(), now + 120_001) }
    }

    @Test
    fun futureRejected() {
        assertThrows(ProtocolException::class.java) { SessionGuard(device, session).accept(message(), now - 120_001) }
    }

    @Test
    fun outOfOrderRejected() {
        val guard = SessionGuard(device, session)
        guard.accept(message(2), now)
        assertThrows(ProtocolException::class.java) { guard.accept(message(1), now) }
    }

    @Test
    fun rateLimitAndRecovery() {
        val guard = SessionGuard(device, session)
        (1L..30L).forEach { guard.accept(message(it), now) }
        assertThrows(ProtocolException::class.java) { guard.accept(message(31), now) }
        assertTrue(guard.accept(message(32), now + 1_000))
    }

    @Test
    fun signatureBindsChallenge() {
        val keys = KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair()
        }
        val proof = AuthenticationProof.data(device, session, "nonce", device)
        val signature = Signature.getInstance("SHA256withECDSA").run {
            initSign(keys.private)
            update(proof)
            sign()
        }
        val rawKey = keys.public.encoded.takeLast(65).toByteArray()
        assertTrue(AuthenticationProof.verify(rawKey, signature, proof))
        assertFalse(AuthenticationProof.verify(rawKey, signature, proof + byteArrayOf(0)))
    }

    @Test
    fun malformedSignatureRejected() {
        assertFalse(AuthenticationProof.verify(byteArrayOf(), byteArrayOf(), byteArrayOf()))
    }

    @Test
    fun backoffBounded() {
        assertEquals(0.5, ReconnectPolicy.delaySeconds(0, 0.0), 0.0)
        assertEquals(60.0, ReconnectPolicy.delaySeconds(100, 1.0), 0.0)
    }

    @Test
    fun pathsRejected() {
        listOf("../secret", "/tmp/file", "a\\b", ".hidden", "a:b", "", "..", "a\u0000b").forEach {
            assertThrows(ProtocolException::class.java) { TransferSafety.validateFilename(it) }
        }
        TransferSafety.validateFilename("photo 1.jpg")
    }

    @Test
    fun streamingFileIntegrity() {
        val file = File.createTempFile("droidflow-test", ".bin")
        try {
            file.writeText("abc")
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", TransferSafety.sha256(file))
        } finally {
            file.delete()
        }
    }
}
