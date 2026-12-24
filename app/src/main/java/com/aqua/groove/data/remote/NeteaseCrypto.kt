package com.aqua.groove.data.remote

import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure Kotlin/JVM implementation of Netease Cloud Music weapi & eapi encryption.
 * Allows direct client-to-Netease requests on Android with zero external backend server.
 */
object NeteaseCrypto {

    private const val WEAPI_PRESET_KEY = "0CoJUm6Qyw8W8jud"
    private const val WEAPI_IV = "0102030405060708"
    private const val EAPI_KEY = "e82ckenh8dichen8"
    private const val BASE62 = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

    private val RSA_MODULUS = BigInteger(
        "00e0b509f6259df8642dbc35662901477df22677ec152b5ff68ace615bb7b7251" +
            "52b3ab17a876aea8a5aa76d2e417629ec4ee341f56135fccf695280104e0312e" +
            "cbda92557c93870114af6c9d05c4f7f0c3685b7a46bee255932575cce10b424d" +
            "813cfe4875d3e82047b97ddef52741d546b8e289dc6935b3ece0462db0a22b8e7",
        16
    )
    private val RSA_EXPONENT = BigInteger("010001", 16)
    private val secureRandom = SecureRandom()

    data class WeapiPayload(
        val params: String,
        val encSecKey: String
    )

    fun weapiEncrypt(jsonText: String, fixedSecretKey: String? = null): WeapiPayload {
        val secretKey = fixedSecretKey ?: randomBase62Key(16)
        val firstPass = aesCbcBase64(jsonText, WEAPI_PRESET_KEY, WEAPI_IV)
        val params = aesCbcBase64(firstPass, secretKey, WEAPI_IV)
        val encSecKey = rsaNoPaddingHex(secretKey.reversed())
        return WeapiPayload(params = params, encSecKey = encSecKey)
    }

    /**
     * Encrypts an eapi payload for https://interface3.music.163.com/eapi/...
     * @param apiPath must start with "/api/..." (e.g. "/api/song/enhance/player/url/v1")
     */
    fun eapiEncrypt(apiPath: String, jsonText: String): String {
        val message = "nobody${apiPath}use${jsonText}md5forencrypt"
        val digest = md5HexLower(message)
        val plain = "${apiPath}-36cd479b6b5-${jsonText}-36cd479b6b5-${digest}"
        return aesEcbHexUpper(plain, EAPI_KEY)
    }

    private fun randomBase62Key(length: Int): String = buildString(length) {
        repeat(length) {
            append(BASE62[secureRandom.nextInt(BASE62.length)])
        }
    }

    private fun aesCbcBase64(text: String, key: String, iv: String): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        val keySpec = SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES")
        val ivSpec = IvParameterSpec(iv.toByteArray(Charsets.UTF_8))
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec)
        val encrypted = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(encrypted)
    }

    private fun aesEcbHexUpper(text: String, key: String): String {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        val keySpec = SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec)
        val encrypted = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return encrypted.joinToString("") { "%02X".format(it) }
    }

    /**
     * Netease weapi uses unpadded raw RSA modular exponentiation on the reversed 16-byte key,
     * left-padded to 256 hexadecimal characters.
     */
    private fun rsaNoPaddingHex(reversedKey: String): String {
        val input = BigInteger(1, reversedKey.toByteArray(Charsets.UTF_8))
        val encrypted = input.modPow(RSA_EXPONENT, RSA_MODULUS)
        return encrypted.toString(16).padStart(256, '0')
    }

    internal fun md5HexLower(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
