package com.totocastaldi.android.gitpull.repo

import android.security.keystore.KeyInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.KeyStore
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeystoreTokenStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.filesDir, "tokens-test")
    private val alias = "repo-tokens-test"
    private val store = KeystoreTokenStore(dir, alias)

    @After
    fun cleanUp() {
        dir.deleteRecursively()
        KeyStore.getInstance(KeystoreTokenStore.ANDROID_KEYSTORE).apply { load(null) }.deleteEntry(alias)
    }

    @Test
    fun tokenIsSavedEncryptedAndReadBack() {
        val token = "ghp_TestToken0123456789abcdef"

        store.save("repo-1", token)

        val bytes = store.fileOf("repo-1").readBytes()
        assertFalse(String(bytes, Charsets.ISO_8859_1).contains(token))
        assertFalse(String(bytes, Charsets.ISO_8859_1).contains("ghp_"))
        assertEquals(token, store.read("repo-1"))
    }

    @Test
    fun eachSaveUsesANewIv() {
        store.save("a", "same-token")
        val first = store.fileOf("a").readBytes()
        store.save("a", "same-token")

        assertFalse(first.contentEquals(store.fileOf("a").readBytes()))
        assertEquals("same-token", store.read("a"))
    }

    @Test
    fun keyIsInTheAndroidKeystoreAndNotExportable() {
        store.save("a", "t")

        val keyStore = KeyStore.getInstance(KeystoreTokenStore.ANDROID_KEYSTORE).apply { load(null) }
        val key = (keyStore.getEntry(alias, null) as KeyStore.SecretKeyEntry).secretKey
        assertNull(key.encoded)
        val info = SecretKeyFactory.getInstance(key.algorithm, KeystoreTokenStore.ANDROID_KEYSTORE)
            .getKeySpec(key as SecretKey, KeyInfo::class.java) as KeyInfo
        assertEquals(256, info.keySize)
    }

    @Test
    fun deleteRemovesTheToken() {
        store.save("a", "t")

        store.delete("a")

        assertNull(store.read("a"))
        assertTrue(dir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun tokensAreInThePrivateFilesDir() {
        store.save("a", "t")

        assertTrue(store.fileOf("a").canonicalPath.startsWith(context.filesDir.canonicalPath + "/"))
    }
}
