package com.totocastaldi.android.gitpull.repo

import com.totocastaldi.android.gitpull.git.CloneRequest
import com.totocastaldi.android.gitpull.git.GitClient
import com.totocastaldi.android.gitpull.git.GitFailure
import com.totocastaldi.android.gitpull.git.GitOperations
import com.totocastaldi.android.gitpull.git.GitResult
import com.totocastaldi.android.gitpull.git.PullMode
import com.totocastaldi.android.gitpull.git.PullRequest

/** The git operation of the Sync action of a repository, behind an interface so that tests can simulate it. */
fun interface RepoSyncer {
    /** Synchronizes [repo] with its [token]; blocks until it ends and never throws for a git failure. */
    fun sync(repo: RepoConfig, token: String?): GitResult
}

/**
 * Sync with JGit. A repository not yet cloned is cloned (REQ-SYNC-001); a cloned one is pulled with its
 * strategy (REQ-SYNC-002).
 */
class GitRepoSyncer(private val git: GitOperations = GitClient()) : RepoSyncer {
    override fun sync(repo: RepoConfig, token: String?): GitResult = if (repo.cloned) {
        git.pull(PullRequest(repo.url, repo.branch, repo.folder, repo.strategy.toPullMode(), token))
    } else {
        git.clone(CloneRequest(repo.url, repo.branch, repo.folder, token))
    }
}

/** The check of a working copy with JGit, the same the pull makes before touching the folder. */
class GitWorkingCopyCheck(private val git: GitOperations = GitClient()) : WorkingCopyCheck {
    override fun isWorkingCopy(url: String, branch: String?, folder: String): Boolean =
        git.isWorkingCopy(url, branch, folder)
}

fun PullStrategy.toPullMode(): PullMode = when (this) {
    PullStrategy.FAST_FORWARD_ONLY -> PullMode.FAST_FORWARD_ONLY
    PullStrategy.OVERWRITE -> PullMode.OVERWRITE
}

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
    GitFailure.WRONG_BRANCH -> FailureReason.WRONG_BRANCH
    GitFailure.STORAGE -> FailureReason.STORAGE
    GitFailure.OTHER -> FailureReason.OTHER
}
