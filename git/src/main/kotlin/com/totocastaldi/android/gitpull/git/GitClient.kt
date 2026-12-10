package com.totocastaldi.android.gitpull.git

import java.io.File
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.TransportCommand
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider

/** The git operations of the app, behind an interface so that the app can be tested without JGit. */
interface GitOperations {
    fun clone(request: CloneRequest): GitResult

    fun pull(request: PullRequest): GitResult

    /**
     * Whether [folder] already holds a valid working copy of [url] on [branch] (any branch if null), as the pull
     * requires it (docs/design/invariants.md). Reads only: never touches a file, never throws.
     */
    fun isWorkingCopy(url: String, branch: String?, folder: String): Boolean
}

/**
 * Git operations on working copies in the shared storage. Each call blocks until it ends: the app runs it off
 * the main thread. Results are typed ([GitResult]); no exception of JGit is thrown.
 */
class GitClient(private val timeoutSeconds: Int = NETWORK_TIMEOUT_SECONDS) : GitOperations {
    init {
        GitEnvironment.isolate()
    }

    /**
     * Clones only the requested branch into the folder of [request]. The folder must be missing or empty,
     * otherwise nothing is touched and the clone fails with [GitFailure.STORAGE]. If the clone fails, the files
     * and folders it created are removed, so no partial repository is left (docs/design/invariants.md).
     */
    @Suppress("TooGenericExceptionCaught") // Every failure of JGit becomes a typed result.
    override fun clone(request: CloneRequest): GitResult {
        val folder = File(request.folder)
        val created = prepareFolder(folder) ?: return GitResult.Failure(GitFailure.STORAGE)
        var result: GitResult = GitResult.Failure(GitFailure.OTHER)
        try {
            result = runClone(request, folder)
        } catch (e: Exception) {
            result = GitResult.Failure(GitErrors.reasonOf(e))
        } finally {
            // Also when an Error escapes JGit: a failed clone never leaves a partial repository.
            if (result !is GitResult.Success) cleanUp(folder, created)
        }
        return result
    }

    private fun runClone(request: CloneRequest, folder: File): GitResult {
        val command = Git.cloneRepository()
            .setURI(request.url)
            .setDirectory(folder)
            .setTimeout(timeoutSeconds)
            .setCloneAllBranches(false)
        request.branch?.let {
            command.setBranch(it).setBranchesToClone(listOf(Constants.R_HEADS + it))
        }
        command.authenticate(request.token)
        val branchFound = command.call().use { git ->
            request.branch == null || git.repository.exactRef(Constants.R_HEADS + request.branch) != null
        }
        return if (branchFound) {
            GitResult.Success(upToDate = false)
        } else {
            GitResult.Failure(GitFailure.REMOTE_OR_BRANCH_NOT_FOUND)
        }
    }

    /**
     * Updates the working copy of a cloned repository from the remote branch it follows, with the mode of
     * [request]: see [GitPull].
     */
    override fun pull(request: PullRequest): GitResult = GitPull(timeoutSeconds).run(request)

    override fun isWorkingCopy(url: String, branch: String?, folder: String): Boolean =
        WorkingCopy.isValid(File(folder), url, branch)

    /**
     * Makes sure [folder] exists and is empty. Returns the topmost folder created for it (null if it existed),
     * wrapped, or null when the folder cannot be used.
     */
    private fun prepareFolder(folder: File): Created? {
        if (folder.exists()) {
            val children = if (folder.isDirectory) folder.list() else null
            return if (children != null && children.isEmpty()) Created(null) else null
        }
        val topmost = generateSequence(folder) { it.parentFile }.takeWhile { !it.exists() }.last()
        return if (folder.mkdirs()) Created(topmost) else null
    }

    /** Removes what the failed clone left: the content of [folder] and the folders created for it. */
    private fun cleanUp(folder: File, created: Created) {
        val root = created.topmost
        if (root != null) {
            root.deleteRecursively()
        } else {
            folder.listFiles()?.forEach { it.deleteRecursively() }
        }
    }

    private class Created(val topmost: File?)

    companion object {
        /** Network timeout of clone, fetch and pull: without it JGit waits forever on a dropped connection. */
        const val NETWORK_TIMEOUT_SECONDS = 30
    }
}

/** User name sent with a token: GitHub and other hosts accept any non-empty name. */
private const val TOKEN_USER = "x-access-token"

/** Passes [token], if any, to this command only: JGit neither keeps it nor writes it in `.git/config`. */
internal fun <C : TransportCommand<C, *>> C.authenticate(token: String?): C {
    token?.takeIf { it.isNotEmpty() }?.let {
        setCredentialsProvider(UsernamePasswordCredentialsProvider(TOKEN_USER, it))
    }
    return this
}
