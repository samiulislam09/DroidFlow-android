package org.droidflow.core.platform

import java.io.IOException
import java.net.SocketTimeoutException
import java.security.cert.CertificateExpiredException
import javax.net.ssl.SSLHandshakeException
import org.droidflow.protocol.IdentityException
import org.droidflow.protocol.IdentityFailure
import org.droidflow.protocol.ProtocolException
import org.droidflow.protocol.WireError
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionFailureTest {
    @Test
    fun wrappedTlsFailuresReportSpecificChecksWithoutLeakingPeerDetails() {
        fun report(reason: Exception): String {
            val failure = SSLHandshakeException("private peer text")
            failure.initCause(IOException("private wrapper", reason))
            return failureText(failure, "TLS").also { assertFalse(it.contains("private")) }
        }
        assertTrue(report(CertificateExpiredException()).contains("expired"))
        assertTrue(report(IdentityException(IdentityFailure.PIN)).contains("fingerprint"))
        assertTrue(report(IdentityException(IdentityFailure.SERVER_AUTH)).contains("SERVER_AUTH"))
        assertTrue(report(SocketTimeoutException()).contains("timed out"))
    }

    @Test
    fun onlySavedTrustMayRediscoverADifferentListener() {
        for (attempt in 0..1) {
            assertFalse(shouldDiscover(pairing = true, attempt = attempt, savedEndpoint = false))
            assertFalse(shouldDiscover(pairing = true, attempt = attempt, savedEndpoint = true))
            assertTrue(shouldDiscover(pairing = false, attempt = attempt, savedEndpoint = true))
        }
        assertFalse(shouldDiscover(pairing = false, attempt = 0, savedEndpoint = false))
        assertTrue(shouldDiscover(pairing = false, attempt = 1, savedEndpoint = false))
    }

    @Test
    fun pairingRetriesOnceBeforeSendingProof() {
        val timeout = SocketTimeoutException()
        assertTrue(shouldRetry(timeout, true, false, 0, "TCP"))
        assertFalse(shouldRetry(timeout, true, false, 1, "TCP"))
        assertFalse(shouldRetry(timeout, true, true, 0, "Mac approval"))
        assertTrue(shouldRetry(timeout, false, true, 3, "Device sync"))
    }

    @Test
    fun trustAndProtocolErrorsDoNotTriggerNetworkRetries() {
        for (pairing in listOf(true, false)) {
            assertFalse(shouldRetry(SSLHandshakeException("pin"), pairing, false, 0, "TLS"))
            assertFalse(shouldRetry(ProtocolException(WireError.UNAUTHORIZED), pairing, false, 0, "Mac challenge"))
            assertFalse(shouldRetry(IOException(), pairing, false, 0, "Saving trust"))
        }
    }

    @Test
    fun transportDiagnosticsIdentifyTheStageWithoutExposingExceptionMessages() {
        for (stage in listOf("TCP", "TLS", "WebSocket upgrade", "Mac challenge")) {
            val text = failureText(SocketTimeoutException("private data"), stage)
            assertTrue(text.contains(stage))
            assertFalse(text.contains("private data"))
            assertFalse(failureText(IOException("private data"), stage).contains("private data"))
        }
    }
}
