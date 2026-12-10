package com.totocastaldi.android.gitpull.git

import java.io.File
import java.io.IOException
import java.net.URISyntaxException
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.transport.URIish

/**
 * Recognition of a local working copy (docs/design/invariants.md): a folder with `.git` holding a non bare
 * repository, whose origin is the configured URL and whose `HEAD` is the configured branch (any branch when none is
 * configured). Used by the pull before touching anything and when the folder of a repository changes.
 */
internal object WorkingCopy {
    /** The repository of the working copy [folder], or null if `.git` is missing or is not a repository. */
    @Suppress("SwallowedException") // A folder that is not a repository is a storage failure, not an error.
    fun open(folder: File): Git? {
        if (!File(folder, Constants.DOT_GIT).isDirectory) return null
        return try {
            Git.open(folder).takeIf { it.repository.objectDatabase.exists() && !it.repository.isBare }
        } catch (_: IOException) {
            null
        }
    }

    /** The branch [repository] is on, null when `HEAD` is detached. */
    fun branchOf(repository: Repository): String? =
        repository.fullBranch?.takeIf { it.startsWith(Constants.R_HEADS) }?.removePrefix(Constants.R_HEADS)

    /** Why [repository] is not the working copy of [url] on [branch] (any branch if null), or null if it is. */
    fun refusal(repository: Repository, url: String, branch: String?): GitFailure? {
        val current = branchOf(repository)
        return when {
            !sameUrl(repository.config.getString(REMOTE, ORIGIN, URL), url) -> GitFailure.REMOTE_OR_BRANCH_NOT_FOUND
            current == null || (branch != null && branch != current) -> GitFailure.WRONG_BRANCH
            else -> null
        }
    }

    /** Whether [folder] holds a valid working copy of [url] on [branch]; never throws. */
    @Suppress("TooGenericExceptionCaught") // Any failure of JGit means the copy is not recognized.
    fun isValid(folder: File, url: String, branch: String?): Boolean = try {
        open(folder)?.use { refusal(it.repository, url, branch) == null } ?: false
    } catch (_: Exception) {
        false
    }

    /** Whether [origin] is [url], as JGit writes it in `.git/config` when it clones (a [URIish]). */
    @Suppress("SwallowedException") // A URL that cannot be parsed is not the configured one.
    private fun sameUrl(origin: String?, url: String): Boolean = origin != null && try {
        URIish(origin) == URIish(url)
    } catch (_: URISyntaxException) {
        false
    }

    const val ORIGIN = "origin"
    private const val REMOTE = "remote"
    private const val URL = "url"
}
