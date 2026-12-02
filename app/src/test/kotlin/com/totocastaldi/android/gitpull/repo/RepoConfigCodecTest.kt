package com.totocastaldi.android.gitpull.repo

import org.junit.Assert.assertEquals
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
            RepoConfig("c", "https://h/c.git", null, "/f/c", lastSync = SyncResult.Failure(2L, FailureReason.DIVERGED))
        )

        assertEquals(repos, RepoConfigCodec.decode(RepoConfigCodec.encode(repos)))
    }

    @Test
    fun fileHasAVersionAndStableNames() {
        val text = RepoConfigCodec.encode(listOf(RepoConfig("a", "https://h/a.git", null, "/f/a")))

        assertTrue(text.contains("\"version\": 1"))
        assertTrue(text.contains("\"FAST_FORWARD_ONLY\""))
        assertTrue(text.contains("\"never\""))
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val text = """{"version":1,"future":true,"repos":[""" +
            """{"id":"a","url":"https://h/a.git","folder":"/f","extra":1}]}"""

        assertEquals(listOf(RepoConfig("a", "https://h/a.git", null, "/f")), RepoConfigCodec.decode(text))
    }
}
