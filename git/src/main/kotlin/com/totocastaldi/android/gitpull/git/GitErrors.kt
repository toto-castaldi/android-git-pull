package com.totocastaldi.android.gitpull.git

import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import org.eclipse.jgit.api.errors.InvalidRemoteException
import org.eclipse.jgit.api.errors.TransportException as ApiTransportException
import org.eclipse.jgit.errors.NoRemoteRepositoryException
import org.eclipse.jgit.errors.TransportException as LowTransportException
import org.eclipse.jgit.internal.JGitText

/**
 * Translation of the exceptions of JGit into [GitFailure] (docs/design/integrations.md). It looks at the types
 * and at the texts of JGit's own message bundle, never at class names, which R8 obfuscates in the release build.
 */
object GitErrors {
    fun reasonOf(error: Throwable): GitFailure {
        val chain = generateSequence(error) { it.cause }.take(MAX_CAUSES).toList()
        val messages = chain.mapNotNull { it.message }
        return when {
            messages.any { message -> authenticationTexts().any { message.contains(it) } } ->
                GitFailure.AUTHENTICATION

            chain.any { it is NoRemoteRepositoryException || it is InvalidRemoteException } ||
                messages.any { message -> notFoundFormats().any { matches(it, message) } } ->
                GitFailure.REMOTE_OR_BRANCH_NOT_FOUND

            chain.any { it.isNetworkError() } -> GitFailure.NETWORK

            chain.any { it is IOException } -> GitFailure.STORAGE

            else -> GitFailure.OTHER
        }
    }

    private fun Throwable.isNetworkError(): Boolean = this is UnknownHostException ||
        this is SocketException ||
        this is InterruptedIOException ||
        this is SSLException ||
        this is ApiTransportException ||
        this is LowTransportException

    private fun authenticationTexts(): List<String> = JGitText.get().let {
        listOf(it.notAuthorized, it.noCredentialsProvider, it.authenticationNotSupported)
    }

    private fun notFoundFormats(): List<String> = JGitText.get().let {
        listOf(
            it.remoteBranchNotFound,
            it.remoteDoesNotHaveSpec,
            it.repositoryNotFound,
            it.invalidURL,
            it.URINotSupported
        )
    }

    /** Whether [message] is an instance of the MessageFormat [format]: all its literal parts appear in order. */
    internal fun matches(format: String, message: String): Boolean {
        val parts = format.replace("''", "'").split(ARGUMENT).filter { it.isNotBlank() }
        val end = parts.fold(0) { from, part ->
            val at = if (from < 0) -1 else message.indexOf(part, from)
            if (at < 0) -1 else at + part.length
        }
        return parts.isNotEmpty() && end >= 0
    }

    // The closing brace is escaped too: the regex engine of Android rejects it otherwise.
    private val ARGUMENT = Regex("""\{\d+\}""")
    private const val MAX_CAUSES = 16
}
