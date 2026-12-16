package org.droidflow.protocol

import java.util.Base64
import java.util.UUID
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SessionTest {
    private val server = UUID.randomUUID().toString()
    private val phone = UUID.randomUUID().toString()
    private val sid = UUID.randomUUID().toString()
    private val now = 1_760_000_000_000L
    private val nonce = Base64.getEncoder().encodeToString(ByteArray(32))
    private val code = PairingCode("1.0", server, "192.168.0.1", 443, "a".repeat(64), nonce, now + 120_000)

    private fun client(invite: PairingCode? = null) =
        MacSession(server, phone, "Test", ByteArray(65), { ByteArray(70) }, invite, now)

    private inline fun <reified T> message(type: String, sequence: Long, value: T) =
        wireJson.encodeToString(
            Envelope(
                type = type,
                deviceId = server,
                sessionId = sid,
                sequence = sequence,
                timestamp = now,
                payload = wireJson.encodeToJsonElement(value).jsonObject,
            ),
        ).toByteArray()

    private fun challenge(id: String = server) =
        message("auth.challenge", 1, Challenge(nonce, id, now + 15_000, listOf("1.0")))

    @Test
    fun expiredServerChallengeIsReportedBeforeSigning() {
        val expired = message("auth.challenge", 1, Challenge(nonce, server, now, listOf("1.0")))
        val failure = assertThrows(ProtocolException::class.java) { client(code).receive(expired, now) }
        assertEquals(WireError.EXPIRED, failure.reason)
    }

    @Test
    fun approvalHasItsOwnDeadlineAfterTheChallenge() {
        val session = client(code)
        session.receive(challenge(), now + 14_900)
        assertEquals(105_100L, session.nextWake(now + 14_900))
        assertThrows(ProtocolException::class.java) { session.poll(code.expiresAt) }
    }

    @Test
    fun wrongServerAndExpiredCodesAreRejectedBeforeSigning() {
        assertThrows(ProtocolException::class.java) { client().receive(challenge(phone), now) }
        assertThrows(ProtocolException::class.java) { client(code.copy(expiresAt = now)).receive(challenge(), now) }
    }

    @Test
    fun approvalCannotBeSkipped() {
        val session = client(code)
        session.receive(challenge(), now)
        assertThrows(ProtocolException::class.java) {
            session.receive(message("auth.accepted", 2, Accepted(listOf("device.info"))), now)
        }
    }

    @Test
    fun extraCapabilitiesCannotBeGranted() {
        val session = client()
        session.receive(challenge(), now)
        assertThrows(ProtocolException::class.java) {
            session.receive(message("auth.accepted", 2, Accepted(listOf("device.info", "sms.send"))), now)
        }
    }

    @Test
    fun retriesPreserveEnvelopeAndExpire() {
        val session = client()
        session.receive(challenge(), now)
        session.receive(message("auth.accepted", 2, Accepted(listOf("device.info"))), now)
        session.update(DeviceInfo("Test", "Test", "Test", "12", 60, false, "Wi-Fi", 3000, listOf("device.info")))
        assertEquals(30_000L, session.nextWake(now))
        val first = requireNotNull(session.poll(now))
        assertEquals(5_000L, session.nextWake(now))
        for (i in 1..3) assertEquals(first, session.poll(now + i * 5_000))
        assertThrows(ProtocolException::class.java) { session.poll(now + 20_000) }
    }

    @Test
    fun manualEndpointCannotRedirectToPublicHostOrLoopback() {
        listOf("127.0.0.1", "8.8.8.8", "10.0.0.256", "10.0.0.01", "mac.local", "192.168.1.2/path").forEach {
            assertThrows(ProtocolException::class.java) { PinnedServer.address(it) }
        }
        assertEquals("172.16.1.4", PinnedServer.address("172.16.1.4").hostAddress)
    }
}
