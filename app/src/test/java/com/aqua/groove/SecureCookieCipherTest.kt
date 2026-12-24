package com.aqua.groove

import com.aqua.groove.data.preferences.SecureCookieCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.KeyGenerator

class SecureCookieCipherTest {

    private fun testAesKey() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun encryptAndDecryptWithKey_roundTripsCookieSafely() {
        val key = testAesKey()
        val sample = "os=pc; appver=3.1.17.204416; MUSIC_U=unit_test_dummy"

        val encrypted = SecureCookieCipher.encryptWithKey(sample, key)
        assertTrue(encrypted.startsWith(SecureCookieCipher.PREFIX_V1))
        assertNotEquals(sample, encrypted)

        val decrypted = SecureCookieCipher.decryptWithKey(encrypted, key)
        assertEquals(sample, decrypted)
    }

    @Test
    fun encryptWithKey_producesUniqueIvPerEncryption() {
        val key = testAesKey()
        val sample = "os=pc; appver=3.1.17.204416"

        val first = SecureCookieCipher.encryptWithKey(sample, key)
        val second = SecureCookieCipher.encryptWithKey(sample, key)
        assertNotEquals("Each AES-GCM encryption must use a fresh random IV", first, second)
        assertEquals(sample, SecureCookieCipher.decryptWithKey(first, key))
        assertEquals(sample, SecureCookieCipher.decryptWithKey(second, key))
    }

    @Test
    fun decryptWithKey_preservesLegacyPlaintextCookies() {
        val key = testAesKey()
        val legacy = "os=pc; appver=3.1.17.204416"

        assertEquals(legacy, SecureCookieCipher.decryptWithKey(legacy, key))
    }
}
