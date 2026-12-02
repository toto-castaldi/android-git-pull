package com.totocastaldi.android.gitpull.git

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.MessageFormat
import org.eclipse.jgit.api.errors.InvalidRemoteException
import org.eclipse.jgit.api.errors.JGitInternalException
import org.eclipse.jgit.api.errors.TransportException as ApiTransportException
import org.eclipse.jgit.errors.NoRemoteRepositoryException
import org.eclipse.jgit.errors.TransportException as LowTransportException
import org.eclipse.jgit.internal.JGitText
import org.eclipse.jgit.transport.URIish
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The exceptions JGit throws for a clone, as built by JGit itself, and the reason each one becomes. */
class GitErrorsTest {
    private val uri = URIish("https://example.com/owner/repo.git")

    private fun api(cause: Throwable) = ApiTransportException(cause.message, cause)

    @Test
    fun noCredentialsIsAuthentication() {
        val error = api(LowTransportException(uri, JGitText.get().noCredentialsProvider))
        assertEquals(GitFailure.AUTHENTICATION, GitErrors.reasonOf(error))
    }

    @Test
    fun rejectedTokenIsAuthentication() {
        val error = api(LowTransportException(uri, JGitText.get().notAuthorized))
        assertEquals(GitFailure.AUTHENTICATION, GitErrors.reasonOf(error))
    }

    @Test
    fun missingRepositoryIsNotFound() {
        val error = api(NoRemoteRepositoryException(uri, MessageFormat.format(JGitText.get().repositoryNotFound, uri)))
        assertEquals(GitFailure.REMOTE_OR_BRANCH_NOT_FOUND, GitErrors.reasonOf(error))
    }

    @Test
    fun missingBranchIsNotFound() {
        val error = api(
            LowTransportException(MessageFormat.format(JGitText.get().remoteBranchNotFound, "feature"))
        )
        assertEquals(GitFailure.REMOTE_OR_BRANCH_NOT_FOUND, GitErrors.reasonOf(error))
    }

    @Test
    fun branchMissingAtFetchIsNotFound() {
        val spec = "refs/heads/feature"
        val error = api(LowTransportException(MessageFormat.format(JGitText.get().remoteDoesNotHaveSpec, spec)))
        assertEquals(GitFailure.REMOTE_OR_BRANCH_NOT_FOUND, GitErrors.reasonOf(error))
    }

    @Test
    fun invalidRemoteIsNotFound() {
        val error = InvalidRemoteException(MessageFormat.format(JGitText.get().invalidURL, "https://"))
        assertEquals(GitFailure.REMOTE_OR_BRANCH_NOT_FOUND, GitErrors.reasonOf(error))
    }

    @Test
    fun unknownHostIsNetwork() {
        val error = api(LowTransportException(uri, "cannot open git-upload-pack", UnknownHostException("example.com")))
        assertEquals(GitFailure.NETWORK, GitErrors.reasonOf(error))
    }

    @Test
    fun refusedConnectionAndTimeoutAreNetwork() {
        assertEquals(GitFailure.NETWORK, GitErrors.reasonOf(api(ConnectException("Connection refused"))))
        assertEquals(GitFailure.NETWORK, GitErrors.reasonOf(api(SocketTimeoutException("Read timed out"))))
    }

    @Test
    fun otherTransportErrorIsNetwork() {
        assertEquals(GitFailure.NETWORK, GitErrors.reasonOf(api(LowTransportException(uri, "connection failed"))))
    }

    @Test
    fun ioErrorIsStorage() {
        val error = JGitInternalException("checkout failed", IOException("No space left on device"))
        assertEquals(GitFailure.STORAGE, GitErrors.reasonOf(error))
    }

    @Test
    fun anythingElseIsOther() {
        assertEquals(GitFailure.OTHER, GitErrors.reasonOf(IllegalStateException("unexpected")))
    }

    @Test
    fun formatMatchingNeedsEveryLiteralPartInOrder() {
        val format = "Remote branch ''{0}'' not found in upstream origin"
        assertTrue(GitErrors.matches(format, "Remote branch 'main' not found in upstream origin"))
        assertFalse(GitErrors.matches(format, "not found in upstream origin: Remote branch 'main'"))
        assertFalse(GitErrors.matches("{0}", "anything"))
    }

    @Test
    fun requestHidesTheToken() {
        val request = CloneRequest("https://example.com/r.git", null, "/storage/emulated/0/r", "secret-token")
        assertFalse(request.toString().contains("secret-token"))
        val pull = PullRequest("https://example.com/r.git", null, "/storage/emulated/0/r", PullMode.OVERWRITE, "t0ken")
        assertFalse(pull.toString().contains("t0ken"))
    }
}
