package org.droidflow.core.platform

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import org.droidflow.protocol.wireJson


@Serializable
data class Mac(val serverId: String, val host: String, val port: Int, val pin: String)

class PhoneKeys {
    private val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private val signing = "droidflow.sign.v1"
    private val encryption = "droidflow.storage.v1"

    init {
        if (!store.containsAlias(signing)) {
            KeyPairGenerator.getInstance("EC", "AndroidKeyStore").apply {
                initialize(
                    KeyGenParameterSpec.Builder(signing, KeyProperties.PURPOSE_SIGN)
                        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .build(),
                )
                generateKeyPair()
            }
        }
    }

    val publicKey = store.getCertificate(signing).publicKey.encoded.takeLast(65).toByteArray()
    private val hash = MessageDigest.getInstance("SHA-256").digest(publicKey)
    val fingerprint = hash.joinToString("") { "%02x".format(it) }
    val deviceId = java.nio.ByteBuffer.wrap(hash).let { UUID(it.long, it.long).toString() }

    fun sign(data: ByteArray): ByteArray = Signature.getInstance("SHA256withECDSA").run {
        initSign(store.getKey(signing, null) as PrivateKey)
        update(data)
        sign()
    }

    private fun storageKey(): SecretKey {
        if (store.containsAlias(encryption)) return store.getKey(encryption, null) as SecretKey
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(encryption, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }
    }

    fun encrypt(mac: Mac): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, storageKey())
        check(cipher.iv.size == 12)
        val bytes = cipher.iv + cipher.doFinal(wireJson.encodeToString(mac).toByteArray())
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun decrypt(encoded: String): Mac {
        val bytes = Base64.getDecoder().decode(encoded)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, storageKey(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        return wireJson.decodeFromString(String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8))
    }

    fun forget() {
        store.deleteEntry(signing)
        store.deleteEntry(encryption)
    }
}
