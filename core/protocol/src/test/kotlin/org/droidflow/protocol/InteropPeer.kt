package org.droidflow.protocol

import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.UUID

// Runs only as an explicit test task. The peer uses ephemeral keys and no sockets.
fun main() {
    val executable = requireNotNull(System.getenv("DF_SWIFT_TEST_PEER"))
    val process = ProcessBuilder(executable).redirectError(ProcessBuilder.Redirect.INHERIT).start()
    try {
        val reader = process.inputStream.bufferedReader()
        val writer = process.outputStream.bufferedWriter()
        fun receive(): String = checkNotNull(reader.readLine())
        fun send(value: String?) {
            writer.write(requireNotNull(value))
            writer.newLine()
            writer.flush()
        }
        val now = System.currentTimeMillis()
        val code = wireJson.decodeFromString<PairingCode>(receive())
        code.validate(now)
        val der = Base64.getDecoder().decode(receive())
        val cert = CertificateFactory.getInstance("X.509").generateCertificate(der.inputStream()) as X509Certificate
        PinnedServer(code.certificateSHA256).checkServerTrusted(arrayOf(cert), "ECDSA")
        val wrong = MessageDigest.getInstance("SHA-256").digest(der + 1.toByte()).joinToString("") { "%02x".format(it) }
        val failure = runCatching { PinnedServer(wrong).checkServerTrusted(arrayOf(cert), "ECDSA") }.exceptionOrNull()
        check(failure is IdentityException && failure.reason == IdentityFailure.PIN)
        val keys = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val device = UUID.randomUUID().toString()
        fun sign(bytes: ByteArray) = Signature.getInstance("SHA256withECDSA").run {
            initSign(keys.private)
            update(bytes)
            sign()
        }
        fun session(invitation: PairingCode?) =
            MacSession(code.serverId, device, "Synthetic phone", keys.public.encoded.takeLast(65).toByteArray(), ::sign, invitation, now)

        val pairing = session(code)
        val challenge = receive().toByteArray()
        send(pairing.receive(challenge, now))
        check(pairing.awaitingApproval)
        val snapshot = DeviceInfo("Test", "Test", "Test", "12", 55, true, "Wi-Fi", 12000, listOf("device.info"))
        pairing.update(snapshot)
        check(pairing.poll(now) == null)
        val approval = receive().toByteArray()
        val accepted = receive().toByteArray()
        val premature = session(code)
        premature.receive(challenge, now)
        check(runCatching { premature.receive(accepted, now) }.isFailure)
        pairing.receive(approval, now)
        pairing.receive(accepted, now)
        check(pairing.connected)
        val first = requireNotNull(pairing.poll(now))
        send(first)
        val retry = pairing.poll(now + 5_000)
        check(retry == first)
        send(retry)
        repeat(2) { pairing.receive(receive().toByteArray(), now + 5_000) }
        check(pairing.lastAck != null && pairing.poll(now + 11_000) == null)
        val reconnect = session(null)
        send(reconnect.receive(receive().toByteArray(), now))
        reconnect.receive(receive().toByteArray(), now)
        check(reconnect.connected)
        send(reconnect.poll(now + 31_000))
        reconnect.receive(receive().toByteArray(), now + 31_000)
        check(runCatching { reconnect.poll(now + 107_000) }.isFailure)
        send(session(null).receive(receive().toByteArray(), now))
        check(receive() == "revoked")
        check(process.waitFor() == 0)
        println("PASS: Swift/Kotlin certificate pin, approval, snapshot, duplicate ACK, reconnect, heartbeat, expiry and revocation")
    } finally {
        process.destroy()
    }
}
