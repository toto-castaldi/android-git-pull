package com.totocastaldi.android.gitpull.git

import java.io.File
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.MergeCommand.FastForwardMode
import org.eclipse.jgit.api.MergeResult.MergeStatus
import org.eclipse.jgit.api.ResetCommand.ResetType
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.lib.ObjectId
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.transport.RefSpec

/**
 * Pull of a cloned working copy (docs/design/invariants.md). The folder must hold a git repository whose origin
 * is the URL of the request (otherwise [GitFailure.STORAGE] or [GitFailure.REMOTE_OR_BRANCH_NOT_FOUND]) and must
 * be on the configured branch (otherwise [GitFailure.WRONG_BRANCH], the branch is never switched): in those
 * cases, and whenever a fast-forward is not possible, no file of the working copy and no local reference
 * changes; the fetch updates only the remote-tracking reference.
 */
internal class GitPull(private val timeoutSeconds: Int) {
    @Suppress("TooGenericExceptionCaught") // Every failure of JGit becomes a typed result.
    fun run(request: PullRequest): GitResult = try {
        WorkingCopy.open(File(request.folder))?.use { pull(it, request) } ?: GitResult.Failure(GitFailure.STORAGE)
    } catch (e: Exception) {
        GitResult.Failure(GitErrors.reasonOf(e))
    }

    private fun pull(git: Git, request: PullRequest): GitResult {
        val branch = WorkingCopy.branchOf(git.repository)
        // Computed before the fetch: a copy with changes is never touched in fast-forward mode.
        val clean by lazy { git.status().call().isClean }
        val refusal = WorkingCopy.refusal(git.repository, request.url, request.branch)
            ?: if (request.mode == PullMode.FAST_FORWARD_ONLY && !clean) GitFailure.LOCAL_CHANGES else null
        return if (refusal != null || branch == null) {
            GitResult.Failure(refusal ?: GitFailure.WRONG_BRANCH)
        } else {
            update(git, request, branch, clean)
        }
    }

    private fun update(git: Git, request: PullRequest, branch: String, wasClean: Boolean): GitResult {
        val head = git.repository.resolve(Constants.HEAD)
        val remoteRef = "${Constants.R_REMOTES}${WorkingCopy.ORIGIN}/$branch"
        git.fetch()
            .setRemote(WorkingCopy.ORIGIN)
            .setRefSpecs(RefSpec("+${Constants.R_HEADS}$branch:$remoteRef"))
            .setTimeout(timeoutSeconds)
            .authenticate(request.token)
            .call()
        val remote = git.repository.resolve(remoteRef)
        return when {
            remote == null -> GitResult.Failure(GitFailure.REMOTE_OR_BRANCH_NOT_FOUND)
            request.mode == PullMode.OVERWRITE -> overwrite(git, head, remote, wasClean)
            head == remote -> GitResult.Success(upToDate = true)
            head == null || !isAncestor(git, head, remote) -> GitResult.Failure(GitFailure.DIVERGED)
            else -> fastForward(git, remote)
        }
    }

    private fun isAncestor(git: Git, head: ObjectId, remote: ObjectId): Boolean = RevWalk(git.repository).use {
        it.isMergedInto(it.parseCommit(head), it.parseCommit(remote))
    }

    /** Advances the branch, index and working tree to [remote], a descendant of the local commit. */
    private fun fastForward(git: Git, remote: ObjectId): GitResult {
        val merge = git.merge().include(remote).setFastForward(FastForwardMode.FF_ONLY).call()
        return when (merge.mergeStatus) {
            MergeStatus.FAST_FORWARD -> GitResult.Success(upToDate = false)
            MergeStatus.CHECKOUT_CONFLICT -> GitResult.Failure(GitFailure.LOCAL_CHANGES)
            else -> GitResult.Failure(GitFailure.OTHER)
        }
    }

    /** Makes branch, index and working tree identical to [remote] and removes untracked, not ignored files. */
    private fun overwrite(git: Git, head: ObjectId?, remote: ObjectId, wasClean: Boolean): GitResult {
        git.reset().setMode(ResetType.HARD).setRef(remote.name).call()
        git.clean().setCleanDirectories(true).setIgnore(true).setForce(true).call()
        return GitResult.Success(upToDate = wasClean && head == remote)
    }
}
