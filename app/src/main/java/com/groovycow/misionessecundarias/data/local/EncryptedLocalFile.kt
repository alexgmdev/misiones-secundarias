package com.groovycow.misionessecundarias.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class EncryptedLocalFile(file: File, private val keyAlias: String) {
    private val storage = AtomicFile(file)

    fun read(): ByteArray? {
        val ciphertext =
            try {
                storage.openRead().use { it.readBytes() }
            } catch (_: FileNotFoundException) {
                return null
            }
        return LocalEncryption.decrypt(ciphertext, localKey(keyAlias))
    }

    fun write(bytes: ByteArray) {
        val ciphertext = LocalEncryption.encrypt(bytes, localKey(keyAlias))
        val output = storage.startWrite()
        var committed = false
        try {
            output.write(ciphertext)
            storage.finishWrite(output)
            committed = true
        } finally {
            if (!committed) storage.failWrite(output)
        }
    }

    fun delete() {
        storage.delete()
    }
}

@Synchronized
private fun localKey(alias: String): SecretKey {
    val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    return (keyStore.getKey(alias, null) as? SecretKey)
        ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setKeySize(256)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
}

internal object LocalEncryption {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun encrypt(
        bytes: ByteArray,
        key: SecretKey,
    ): ByteArray =
        Cipher.getInstance(TRANSFORMATION).run {
            init(Cipher.ENCRYPT_MODE, key)
            check(iv.size == IV_BYTES)
            iv + doFinal(bytes)
        }

    fun decrypt(
        bytes: ByteArray,
        key: SecretKey,
    ): ByteArray =
        Cipher.getInstance(TRANSFORMATION).run {
            require(bytes.size >= IV_BYTES + TAG_BITS / Byte.SIZE_BITS)
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)
        }
}
