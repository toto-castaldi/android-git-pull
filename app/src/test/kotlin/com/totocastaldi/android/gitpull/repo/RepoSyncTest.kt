package com.totocastaldi.android.gitpull.repo

import com.totocastaldi.android.gitpull.git.GitFailure
import com.totocastaldi.android.gitpull.git.GitResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoSyncTest {
    @Test
    fun successKeepsTheTimeAndWhetherItWasUpToDate() {
        assertEquals(SyncResult.Success(7L, false), GitResult.Success(upToDate = false).toSyncResult(7L))
        assertEquals(SyncResult.Success(7L, true), GitResult.Success(upToDate = true).toSyncResult(7L))
    }

    @Test
    fun everyGitFailureHasItsReason() {
        val expected = mapOf(
            GitFailure.NETWORK to FailureReason.NETWORK,
            GitFailure.AUTHENTICATION to FailureReason.AUTHENTICATION,
            GitFailure.REMOTE_OR_BRANCH_NOT_FOUND to FailureReason.REMOTE_OR_BRANCH_NOT_FOUND,
            GitFailure.LOCAL_CHANGES to FailureReason.LOCAL_CHANGES,
            GitFailure.DIVERGED to FailureReason.DIVERGED,
            GitFailure.STORAGE to FailureReason.STORAGE,
            GitFailure.OTHER to FailureReason.OTHER
        )
        assertEquals(GitFailure.entries.toSet(), expected.keys)
        expected.forEach { (failure, reason) ->
            assertEquals(SyncResult.Failure(3L, reason), GitResult.Failure(failure).toSyncResult(3L))
        }
    }

    @Test
    fun onlyARepositoryNotYetClonedCanSync() {
        val repo = RepoConfig(id = "a", url = "https://h/a.git", folder = "/f/a")
        assertTrue(repo.canSync())
        assertTrue(repo.copy(lastSync = SyncResult.Failure(1L, FailureReason.NETWORK)).canSync())
        assertFalse(repo.copy(lastSync = SyncResult.Success(1L, false)).canSync())
    }
}
