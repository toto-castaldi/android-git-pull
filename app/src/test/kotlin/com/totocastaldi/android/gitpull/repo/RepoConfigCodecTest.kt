package com.totocastaldi.android.gitpull.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoConfigCodecTest {
    @Test
    fun roundTripKeepsEveryField() {
        val repos = listOf(
            RepoConfig("a", "https://h/a.git", null, "/f/a"),
            RepoConfig(
                "b",
                "https://h/b.git",
                "dev",
                "/f/b",
                true,
                PullStrategy.OVERWRITE,
                SyncResult.Success(1L, true)
            ),
            RepoConfig("c", "https://h/c.git", null, "/f/c", lastSync = SyncResult.Failure(2L, FailureReason.DIVERGED)),
            RepoConfig("d", "https://h/d.git", null, "/f/d", customName = "Notes"),
            RepoConfig("e", "https://h/e.git", "dev", "/f/e", cloned = true),
            RepoConfig("f", "https://h/f.git", null, "/f/f", launchPackage = "com.notes")
        )

        assertEquals(repos, RepoConfigCodec.decode(RepoConfigCodec.encode(repos)))
    }

    @Test
    fun fileHasAVersionAndStableNames() {
        val text = RepoConfigCodec.encode(listOf(RepoConfig("a", "https://h/a.git", null, "/f/a")))

        assertTrue(text.contains("\"version\": 1"))
        assertTrue(text.contains("\"FAST_FORWARD_ONLY\""))
        assertTrue(text.contains("\"never\""))
        assertTrue(text.contains("\"name\": null"))
        assertTrue(text.contains("\"launchApp\": null"))
    }

    @Test
    fun theAppToLaunchIsSavedWithItsPackageName() {
        val text = RepoConfigCodec.encode(
            listOf(RepoConfig("a", "https://h/a.git", null, "/f/a", launchPackage = "com.notes"))
        )

        assertTrue(text.contains("\"launchApp\": \"com.notes\""))
    }

    @Test
    fun aFileWithoutTheAppToLaunchHasNone() {
        val text = """{"version":1,"repos":[{"id":"a","url":"https://h/notes.git","folder":"/f"}]}"""

        assertNull(RepoConfigCodec.decode(text).single().launchPackage)
    }

    @Test
    fun aFileWithoutClonedTakesItFromTheLastSynchronization() {
        val success = """{"id":"a","url":"https://h/a.git","folder":"/f/a",""" +
            """"lastSync":{"type":"success","time":1,"upToDate":true}}"""
        val never = """{"id":"b","url":"https://h/b.git","folder":"/f/b"}"""

        val repos = RepoConfigCodec.decode("""{"version":1,"repos":[$success,$never]}""")

        assertEquals(listOf(true, false), repos.map { it.cloned })
    }

    @Test
    fun aFileWithoutNamesUsesTheNameFromTheUrl() {
        val text = """{"version":1,"repos":[{"id":"a","url":"https://h/notes.git","folder":"/f"}]}"""

        assertEquals("notes", RepoConfigCodec.decode(text).single().name)
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val text = """{"version":1,"future":true,"repos":[""" +
            """{"id":"a","url":"https://h/a.git","folder":"/f","extra":1}]}"""

        assertEquals(listOf(RepoConfig("a", "https://h/a.git", null, "/f")), RepoConfigCodec.decode(text))
    }
}
