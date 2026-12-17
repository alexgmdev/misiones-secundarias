package com.groovycow.misionessecundarias.data.local

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import javax.crypto.AEADBadTagException
import javax.crypto.spec.SecretKeySpec

class LocalEncryptionTest {
    private val key = SecretKeySpec(ByteArray(32) { 1 }, "AES")
    private val value = "datos de prueba".encodeToByteArray()

    @Test
    fun eachWriteUsesAFreshNonceAndRoundTrips() {
        val first = LocalEncryption.encrypt(value, key)
        val second = LocalEncryption.encrypt(value, key)

        assertFalse(first.contentEquals(second))
        assertArrayEquals(value, LocalEncryption.decrypt(first, key))
        assertArrayEquals(value, LocalEncryption.decrypt(second, key))
    }

    @Test(expected = AEADBadTagException::class)
    fun modifiedCiphertextIsRejected() {
        val ciphertext = LocalEncryption.encrypt(value, key)
        ciphertext[ciphertext.lastIndex] = (ciphertext.last().toInt() xor 1).toByte()

        LocalEncryption.decrypt(ciphertext, key)
    }

    @Test(expected = AEADBadTagException::class)
    fun differentKeyCannotReadStoredData() {
        val ciphertext = LocalEncryption.encrypt(value, key)
        val differentKey = SecretKeySpec(ByteArray(32) { 2 }, "AES")

        LocalEncryption.decrypt(ciphertext, differentKey)
    }

    @Test(expected = IllegalArgumentException::class)
    fun truncatedCiphertextIsRejected() {
        LocalEncryption.decrypt(ByteArray(12), key)
    }
}
