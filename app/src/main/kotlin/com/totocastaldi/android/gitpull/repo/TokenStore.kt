package com.totocastaldi.android.gitpull.repo

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Tokens of the repositories, at most one per repository id (docs/design/data-model.md). */
interface TokenStore {
    fun save(repoId: String, token: String)

    fun read(repoId: String): String?

    fun delete(repoId: String)
}

/**
 * Tokens encrypted with AES-GCM and a non exportable key of the Android Keystore, one file per repository in
 * [dir] of the private storage, separate from the configuration and excluded from backups
 * (docs/design/security.md). File format: IV length (1 byte), IV, ciphertext with the GCM tag.
 */
class KeystoreTokenStore(private val dir: File, private val keyAlias: String = DEFAULT_KEY_ALIAS) : TokenStore {
    override fun save(repoId: String, token: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val data = ByteBuffer.allocate(1 + iv.size + encrypted.size).put(iv.size.toByte()).put(iv).put(encrypted)
        dir.mkdirs()
        val target = fileOf(repoId)
        val temp = File(dir, "${target.name}.tmp")
        temp.writeBytes(data.array())
        if (!temp.renameTo(target)) {
            temp.delete()
            error("Cannot write the token file")
        }
    }

    override fun read(repoId: String): String? {
        val file = fileOf(repoId)
        if (!file.exists()) return null
        val data = file.readBytes()
        val ivSize = data[0].toInt()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, data, 1, ivSize))
        return String(cipher.doFinal(data, 1 + ivSize, data.size - 1 - ivSize), Charsets.UTF_8)
    }

    override fun delete(repoId: String) {
        fileOf(repoId).delete()
    }

    internal fun fileOf(repoId: String): File {
        require(repoId.matches(ID_PATTERN)) { "Invalid repository id" }
        return File(dir, "$repoId.bin")
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val DEFAULT_KEY_ALIAS = "repo-tokens"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val TAG_BITS = 128
        private const val KEY_BITS = 256
        private val ID_PATTERN = Regex("[A-Za-z0-9-]+")
    }
}
