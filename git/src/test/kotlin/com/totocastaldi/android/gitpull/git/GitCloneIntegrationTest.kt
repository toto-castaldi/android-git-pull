package com.totocastaldi.android.gitpull.git

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.Constants
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Clone against local test repositories in temporary folders and against a local HTTP server: outside the
 * gate, run with `./gradlew :git:testDebugUnitTest -Pintegration`.
 */
class GitCloneIntegrationTest {
    @get:Rule val temp = TemporaryFolder()

    private lateinit var remote: File
    private val client = GitClient(timeoutSeconds = 5)
    private var server: HttpServer? = null

    @Before
    fun createRemote() {
        remote = temp.newFolder("remote")
        Git.init().setDirectory(remote).setInitialBranch("main").call().use { git ->
            File(remote, "README.md").writeText("main\n")
            git.add().addFilepattern(".").call()
            git.commit().setMessage("first").setSign(false).call()
            git.branchCreate().setName("feature").call()
            git.checkout().setName("feature").call()
            File(remote, "feature.txt").writeText("feature\n")
            git.add().addFilepattern(".").call()
            git.commit().setMessage("feature").setSign(false).call()
            git.checkout().setName("main").call()
        }
    }

    @After
    fun stopServer() {
        server?.stop(0)
    }

    private fun clone(
        folder: File,
        branch: String? = null,
        url: String = remote.toURI().toString(),
        token: String? = null
    ) = client.clone(CloneRequest(url, branch, folder.absolutePath, token))

    @Test
    fun clonesTheDefaultBranchIntoAMissingFolder() {
        val folder = File(temp.root, "copies/notes")
        assertEquals(GitResult.Success(upToDate = false), clone(folder))
        assertEquals("main\n", File(folder, "README.md").readText())
        assertFalse(File(folder, "feature.txt").exists())
    }

    @Test
    fun clonesOnlyTheConfiguredBranchIntoAnEmptyFolder() {
        val folder = temp.newFolder("copy")
        assertEquals(GitResult.Success(upToDate = false), clone(folder, branch = "feature"))
        assertTrue(File(folder, "feature.txt").exists())
        Git.open(folder).use { git ->
            assertEquals("feature", git.repository.branch)
            assertEquals(null, git.repository.exactRef(Constants.R_REMOTES + "origin/main"))
        }
    }

    @Test
    fun aNonEmptyFolderIsRejectedWithoutTouchingIt() {
        val folder = temp.newFolder("busy")
        val own = File(folder, "mine.txt").apply { writeText("keep") }
        assertEquals(GitResult.Failure(GitFailure.STORAGE), clone(folder))
        assertEquals(listOf("mine.txt"), folder.list()!!.toList())
        assertEquals("keep", own.readText())
    }

    @Test
    fun aMissingBranchLeavesNothing() {
        val folder = File(temp.root, "new/copy")
        assertEquals(GitResult.Failure(GitFailure.REMOTE_OR_BRANCH_NOT_FOUND), clone(folder, branch = "nope"))
        assertFalse(File(temp.root, "new").exists())
    }

    @Test
    fun aMissingRemoteLeavesTheEmptyFolderEmpty() {
        val folder = temp.newFolder("empty")
        val missing = File(temp.root, "missing").toURI().toString()
        assertEquals(GitResult.Failure(GitFailure.REMOTE_OR_BRANCH_NOT_FOUND), clone(folder, url = missing))
        assertTrue(folder.isDirectory)
        assertEquals(0, folder.list()!!.size)
    }

    @Test
    fun anInvalidUrlIsNotFound() {
        val folder = File(temp.root, "invalid")
        assertEquals(GitResult.Failure(GitFailure.REMOTE_OR_BRANCH_NOT_FOUND), clone(folder, url = "https://"))
        assertFalse(folder.exists())
    }

    @Test
    fun aRefusedConnectionIsANetworkError() {
        val port = ServerSocket(0).use { it.localPort }
        val folder = File(temp.root, "offline")
        val result = clone(folder, url = "http://127.0.0.1:$port/owner/repo.git")
        assertEquals(GitResult.Failure(GitFailure.NETWORK), result)
        assertFalse(folder.exists())
    }

    @Test
    fun aRemoteAskingForCredentialsIsAnAuthenticationError() {
        val url = startUnauthorizedServer()
        val withoutToken = File(temp.root, "private")
        assertEquals(GitResult.Failure(GitFailure.AUTHENTICATION), clone(withoutToken, url = url))
        assertFalse(withoutToken.exists())

        val withToken = temp.newFolder("private-token")
        assertEquals(GitResult.Failure(GitFailure.AUTHENTICATION), clone(withToken, url = url, token = "wrong"))
        assertEquals(0, withToken.list()!!.size)
    }

    @Test
    fun theTokenIsNotWrittenInTheRepositoryConfiguration() {
        val folder = File(temp.root, "with-token")
        assertEquals(GitResult.Success(upToDate = false), clone(folder, token = "secret-token"))
        val config = File(folder, ".git/config").readText()
        assertFalse(config.contains("secret-token"))
    }

    /** An HTTP server that answers every request with 401, as a private remote does without a valid token. */
    private fun startUnauthorizedServer(): String {
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        http.createContext("/") { exchange ->
            exchange.responseHeaders.add("WWW-Authenticate", "Basic realm=\"test\"")
            exchange.sendResponseHeaders(HTTP_UNAUTHORIZED, -1)
            exchange.close()
        }
        http.start()
        server = http
        return "http://127.0.0.1:${http.address.port}/owner/private.git"
    }

    private companion object {
        const val HTTP_UNAUTHORIZED = 401
    }
}
