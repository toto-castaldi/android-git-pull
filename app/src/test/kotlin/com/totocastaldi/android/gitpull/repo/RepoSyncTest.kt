package com.totocastaldi.android.gitpull.repo

import com.totocastaldi.android.gitpull.git.CloneRequest
import com.totocastaldi.android.gitpull.git.GitFailure
import com.totocastaldi.android.gitpull.git.GitOperations
import com.totocastaldi.android.gitpull.git.GitResult
import com.totocastaldi.android.gitpull.git.PullMode
import com.totocastaldi.android.gitpull.git.PullRequest
import org.junit.Assert.assertEquals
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
            GitFailure.WRONG_BRANCH to FailureReason.WRONG_BRANCH,
            GitFailure.STORAGE to FailureReason.STORAGE,
            GitFailure.OTHER to FailureReason.OTHER
        )
        assertEquals(GitFailure.entries.toSet(), expected.keys)
        expected.forEach { (failure, reason) ->
            assertEquals(SyncResult.Failure(3L, reason), GitResult.Failure(failure).toSyncResult(3L))
        }
    }

    /** Records the requests and answers [result]. */
    private class RecordingGit(private val result: GitResult) : GitOperations {
        val clones = mutableListOf<CloneRequest>()
        val pulls = mutableListOf<PullRequest>()

        override fun clone(request: CloneRequest): GitResult = result.also { clones += request }

        override fun pull(request: PullRequest): GitResult = result.also { pulls += request }

        override fun isWorkingCopy(url: String, branch: String?, folder: String) = false
    }

    private val repo = RepoConfig(id = "a", url = "https://h/a.git", branch = "main", folder = "/f/a")

    @Test
    fun aRepositoryNotYetClonedIsCloned() {
        val git = RecordingGit(GitResult.Success(upToDate = false))
        val failed = repo.copy(lastSync = SyncResult.Failure(1L, FailureReason.NETWORK))

        GitRepoSyncer(git).sync(failed, "t")

        assertEquals(listOf(CloneRequest("https://h/a.git", "main", "/f/a", "t")), git.clones)
        assertTrue(git.pulls.isEmpty())
    }

    @Test
    fun aClonedRepositoryIsPulledWithItsStrategy() {
        val git = RecordingGit(GitResult.Failure(GitFailure.DIVERGED))
        val cloned = repo.copy(cloned = true, lastSync = SyncResult.Failure(1L, FailureReason.DIVERGED))

        val result = GitRepoSyncer(git).sync(cloned, null)
        GitRepoSyncer(git).sync(cloned.copy(strategy = PullStrategy.OVERWRITE), "t")

        assertEquals(GitResult.Failure(GitFailure.DIVERGED), result)
        assertEquals(
            listOf(
                PullRequest("https://h/a.git", "main", "/f/a", PullMode.FAST_FORWARD_ONLY, null),
                PullRequest("https://h/a.git", "main", "/f/a", PullMode.OVERWRITE, "t")
            ),
            git.pulls
        )
        assertTrue(git.clones.isEmpty())
    }
}
