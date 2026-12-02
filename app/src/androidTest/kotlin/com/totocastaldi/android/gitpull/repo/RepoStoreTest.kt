package com.totocastaldi.android.gitpull.repo

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepoStoreTest {
    private val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "store-test")
    private val file = File(dir, "repos.json")

    @After
    fun cleanUp() {
        dir.deleteRecursively()
    }

    @Test
    fun missingFileIsAnEmptyList() {
        assertTrue(RepoStore(file).load().isEmpty())
    }

    @Test
    fun listSurvivesANewStoreAsAfterARestart() {
        val repos = listOf(
            RepoConfig("a", "https://h/a.git", null, "/storage/emulated/0/A"),
            RepoConfig("b", "https://h/b.git", "dev", "/storage/emulated/0/B", true, PullStrategy.OVERWRITE)
        )

        RepoStore(file).save(repos)

        assertEquals(repos, RepoStore(file).load())
        assertFalse(File(dir, "repos.json.tmp").exists())
    }

    @Test
    fun saveReplacesThePreviousList() {
        RepoStore(file).save(listOf(RepoConfig("a", "https://h/a.git", null, "/x")))
        RepoStore(file).save(emptyList())

        assertTrue(RepoStore(file).load().isEmpty())
    }
}
