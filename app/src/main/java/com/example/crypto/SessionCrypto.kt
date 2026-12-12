package com.example.crypto

import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Lightweight AES-GCM + ECDH P-256 session cryptography using built-in Android JCA providers.
 * Requires zero external native crypto libraries for maximum low-end Android compatibility.
 */
object SessionCrypto {
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128
    private val secureRandom = SecureRandom()

    fun generateRandomAesKey(): SecretKey {
        val bytes = ByteArray(16) // 128-bit AES-GCM for fast low-end CPU audio encryption
        secureRandom.nextBytes(bytes)
        return SecretKeySpec(bytes, "AES")
    }

    fun encodeKeyBase64(key: SecretKey): String =
        Base64.encodeToString(key.encoded, Base64.NO_WRAP)

    fun decodeKeyBase64(base64: String): SecretKey? = try {
        val raw = Base64.decode(base64, Base64.NO_WRAP)
        if (raw.size == 16 || raw.size == 32) SecretKeySpec(raw, "AES") else null
    } catch (_: Exception) {
        null
    }

    fun generateEcdhKeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        return kpg.generateKeyPair()
    }

    fun encodePublicKey(keyPair: KeyPair): String =
        Base64.encodeToString(keyPair.public.encoded, Base64.NO_WRAP)

    fun deriveSharedAesKey(localKeyPair: KeyPair, remotePublicKeyBase64: String, salt: String = ""): SecretKey {
        val remoteBytes = Base64.decode(remotePublicKeyBase64, Base64.NO_WRAP)
        val keySpec = X509EncodedKeySpec(remoteBytes)
        val remotePublic = KeyFactory.getInstance("EC").generatePublic(keySpec)

        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(localKeyPair.private)
        ka.doPhase(remotePublic, true)
        val sharedSecret = ka.generateSecret()

        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(sharedSecret)
        if (salt.isNotEmpty()) {
            digest.update(salt.toByteArray(Charsets.UTF_8))
        }
        val derived = digest.digest().copyOf(16)
        return SecretKeySpec(derived, "AES")
    }

    fun encryptString(plaintext: String, key: SecretKey): String {
        val encrypted = encryptBytes(plaintext.toByteArray(Charsets.UTF_8), key)
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    fun decryptString(ciphertextBase64: String, key: SecretKey): String? = try {
        val raw = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
        val plain = decryptBytes(raw, key) ?: return null
        String(plain, Charsets.UTF_8)
    } catch (_: Exception) {
        null
    }

    /**
     * Encrypts [plain] into [12-byte IV || ciphertext+GCM tag].
     */
    fun encryptBytes(plain: ByteArray, key: SecretKey, length: Int = plain.size): ByteArray {
        val iv = ByteArray(GCM_IV_LENGTH)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plain, 0, length)
        return ByteBuffer.allocate(GCM_IV_LENGTH + cipherBytes.size)
            .put(iv)
            .put(cipherBytes)
            .array()
    }

    /**
     * Decrypts [12-byte IV || ciphertext+GCM tag] back into plaintext bytes.
     */
    fun decryptBytes(packet: ByteArray, key: SecretKey, length: Int = packet.size): ByteArray? = try {
        if (length <= GCM_IV_LENGTH + 16) return null
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            key,
            GCMParameterSpec(GCM_TAG_BITS, packet, 0, GCM_IV_LENGTH)
        )
        cipher.doFinal(packet, GCM_IV_LENGTH, length - GCM_IV_LENGTH)
    } catch (_: Exception) {
        null
    }
}
