package com.totocastaldi.android.gitpull.git

/** Kind of failure of a git operation; the app renders it with its own string resources. */
enum class GitFailure {
    NETWORK,
    AUTHENTICATION,
    REMOTE_OR_BRANCH_NOT_FOUND,
    LOCAL_CHANGES,
    DIVERGED,
    WRONG_BRANCH,
    STORAGE,
    OTHER
}

/** Typed outcome of a git operation: JGit exceptions never reach the app. */
sealed interface GitResult {
    /** The operation succeeded; [upToDate] tells that nothing changed in the local copy. */
    data class Success(val upToDate: Boolean) : GitResult

    data class Failure(val reason: GitFailure) : GitResult
}

/**
 * What is needed to clone a repository: HTTPS [url], [branch] (null = default branch of the remote), absolute
 * [folder] of the working copy and optional [token].
 */
data class CloneRequest(val url: String, val branch: String?, val folder: String, val token: String?) {
    // The token never appears in logs or messages, not even through toString.
    override fun toString(): String = "CloneRequest(url=$url, branch=$branch, folder=$folder)"
}

/** How a pull updates the local copy (docs/design/invariants.md). */
enum class PullMode {
    /** Advances the local branch only if the copy has no changes and the remote contains its history. */
    FAST_FORWARD_ONLY,

    /** Makes the local copy identical to the remote branch, discarding local changes and commits. */
    OVERWRITE
}

/**
 * What is needed to pull a cloned repository: HTTPS [url] that origin must have, [branch] (null = the branch
 * of the local copy), absolute [folder] of the working copy, [mode] and optional [token].
 */
data class PullRequest(
    val url: String,
    val branch: String?,
    val folder: String,
    val mode: PullMode,
    val token: String?
) {
    // The token never appears in logs or messages, not even through toString.
    override fun toString(): String = "PullRequest(url=$url, branch=$branch, folder=$folder, mode=$mode)"
}
