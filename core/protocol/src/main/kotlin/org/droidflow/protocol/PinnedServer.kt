package org.droidflow.protocol

import java.net.InetAddress
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.X509TrustManager

enum class IdentityFailure { CHAIN, PIN, CA, KEY_USAGE, SERVER_AUTH, HOSTNAME, SIGNATURE }

class IdentityException(val reason: IdentityFailure, cause: Throwable? = null) :
    CertificateException(reason.name, cause)

// A single, explicitly provisioned leaf is the entire trust store for one Mac.
// Hostname verification remains enabled in OkHttp, using the certificate's DNS SAN.
class PinnedServer(fingerprint: String) : X509TrustManager {
    @Volatile var verified = false
        private set
    private val pin = fingerprint.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    init {
        require(fingerprint.matches(Regex("[a-fA-F0-9]{64}")))
    }

    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
        verified = false
        val leaf = chain.singleOrNull() ?: throw IdentityException(IdentityFailure.CHAIN)
        val digest = MessageDigest.getInstance("SHA-256").digest(leaf.encoded)
        if (!MessageDigest.isEqual(pin, digest)) throw IdentityException(IdentityFailure.PIN)
        leaf.checkValidity()
        if (leaf.basicConstraints != -1) throw IdentityException(IdentityFailure.CA)
        if (leaf.keyUsage?.firstOrNull() != true) throw IdentityException(IdentityFailure.KEY_USAGE)
        if (leaf.extendedKeyUsage?.contains("1.3.6.1.5.5.7.3.1") != true) {
            throw IdentityException(IdentityFailure.SERVER_AUTH)
        }
        if (leaf.subjectAlternativeNames?.any { it[0] == 2 && it[1] == HOST } != true) {
            throw IdentityException(IdentityFailure.HOSTNAME)
        }
        try {
            leaf.verify(leaf.publicKey)
        } catch (failure: java.security.GeneralSecurityException) {
            throw IdentityException(IdentityFailure.SIGNATURE, failure)
        }
        verified = true
    }

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
        throw CertificateException("No client certificates accepted")
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

    companion object {
        const val HOST = "droidflow.local"

        fun address(host: String): InetAddress {
            val parts = host.split('.')
            requireWire(parts.size == 4 && parts.all { it.toIntOrNull()?.let { n -> n in 0..255 && n.toString() == it } == true })
            return InetAddress.getByAddress(parts.map { it.toInt().toByte() }.toByteArray()).also {
                requireWire(it.isSiteLocalAddress)
            }
        }
    }
}
