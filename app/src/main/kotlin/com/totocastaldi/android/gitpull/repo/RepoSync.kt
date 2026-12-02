package com.totocastaldi.android.gitpull.repo

import com.totocastaldi.android.gitpull.git.CloneRequest
import com.totocastaldi.android.gitpull.git.GitClient
import com.totocastaldi.android.gitpull.git.GitFailure
import com.totocastaldi.android.gitpull.git.GitResult

/** The git operation of the Sync action of a repository, behind an interface so that tests can simulate it. */
fun interface RepoSyncer {
    /** Synchronizes [repo] with its [token]; blocks until it ends and never throws for a git failure. */
    fun sync(repo: RepoConfig, token: String?): GitResult
}

/**
 * Sync with JGit. A repository never synchronized with success is cloned (REQ-SYNC-001); the pull of a
 * cloned one comes with REQ-SYNC-002.
 */
class GitRepoSyncer(private val git: GitClient = GitClient()) : RepoSyncer {
    override fun sync(repo: RepoConfig, token: String?): GitResult =
        git.clone(CloneRequest(repo.url, repo.branch, repo.folder, token))
}

/** Whether the Sync action can run on [repo] now: until REQ-SYNC-002 only a repository not yet cloned. */
fun RepoConfig.canSync(): Boolean = lastSync !is SyncResult.Success

/** The outcome of a git operation, as recorded in the list, at [time] (epoch milliseconds). */
fun GitResult.toSyncResult(time: Long): SyncResult = when (this) {
    is GitResult.Success -> SyncResult.Success(time, upToDate)
    is GitResult.Failure -> SyncResult.Failure(time, reason.toFailureReason())
}

private fun GitFailure.toFailureReason(): FailureReason = when (this) {
    GitFailure.NETWORK -> FailureReason.NETWORK
    GitFailure.AUTHENTICATION -> FailureReason.AUTHENTICATION
    GitFailure.REMOTE_OR_BRANCH_NOT_FOUND -> FailureReason.REMOTE_OR_BRANCH_NOT_FOUND
    GitFailure.LOCAL_CHANGES -> FailureReason.LOCAL_CHANGES
    GitFailure.DIVERGED -> FailureReason.DIVERGED
    GitFailure.STORAGE -> FailureReason.STORAGE
    GitFailure.OTHER -> FailureReason.OTHER
}
