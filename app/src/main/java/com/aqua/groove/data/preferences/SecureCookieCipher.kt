package com.aqua.groove.data.preferences

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive session cookies at rest using Android Keystore AES-256-GCM.
 *
 * Design guarantees:
 * - Backward compatible: legacy plaintext cookies saved prior to encryption continue
 *   working seamlessly and are automatically upgraded on the next session save.
 * - Safe fallback: if a device's Keystore is unavailable or invalidated, the app never
 *   crashes; invalid ciphertext degrades cleanly to an empty cookie (prompting re-login).
 */
object SecureCookieCipher {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "aqua_groove_cookie_aes_gcm_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    internal const val PREFIX_V1 = "enc_v1:"

    private val keyLock = Any()

    fun encrypt(plainText: String): String {
        if (plainText.isBlank()) return ""
        return runCatching {
            encryptWithKey(plainText, getOrCreateSecretKey())
        }.getOrElse {
            // Graceful fallback on broken OEM Keystore implementations so login never crashes
            plainText
        }
    }

    fun decrypt(storedValue: String): String {
        if (storedValue.isBlank()) return ""
        if (!storedValue.startsWith(PREFIX_V1)) {
            // Legacy plaintext value from earlier builds; preserve existing user session
            return storedValue
        }
        return runCatching {
            val secretKey = getExistingSecretKey() ?: return ""
            decryptWithKey(storedValue, secretKey)
        }.getOrDefault("")
    }

    internal fun encryptWithKey(plainText: String, secretKey: SecretKey): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        require(iv != null && iv.size in 1..255) { "Invalid GCM IV length" }
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

        val payload = ByteArray(1 + iv.size + cipherBytes.size)
        payload[0] = iv.size.toByte()
        System.arraycopy(iv, 0, payload, 1, iv.size)
        System.arraycopy(cipherBytes, 0, payload, 1 + iv.size, cipherBytes.size)

        return PREFIX_V1 + Base64.getEncoder().encodeToString(payload)
    }

    internal fun decryptWithKey(storedValue: String, secretKey: SecretKey): String {
        if (!storedValue.startsWith(PREFIX_V1)) return storedValue
        val encoded = storedValue.removePrefix(PREFIX_V1)
        val payload = Base64.getDecoder().decode(encoded)
        require(payload.size >= 2) { "Truncated encrypted payload" }

        val ivLen = payload[0].toInt() and 0xFF
        require(ivLen > 0 && payload.size > 1 + ivLen) { "Corrupted IV length" }

        val iv = payload.copyOfRange(1, 1 + ivLen)
        val cipherBytes = payload.copyOfRange(1 + ivLen, payload.size)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, Charsets.UTF_8)
    }

    private fun getExistingSecretKey(): SecretKey? = synchronized(keyLock) {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        ks.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateSecretKey(): SecretKey = synchronized(keyLock) {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        generator.generateKey()
    }
}
