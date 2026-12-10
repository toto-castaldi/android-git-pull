package com.totocastaldi.android.gitpull.git

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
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
 * Pull with both strategies against local test repositories in temporary folders: outside the gate, run with
 * `./gradlew :git:testDebugUnitTest -Pintegration`.
 */
class GitPullIntegrationTest {
    @get:Rule val temp = TemporaryFolder()

    private lateinit var remote: File
    private lateinit var copy: File
    private val url get() = remote.toURI().toString()
    private val client = GitClient(timeoutSeconds = 5)
    private var server: HttpServer? = null

    @Before
    fun createRemoteAndClone() {
        remote = temp.newFolder("remote")
        Git.init().setDirectory(remote).setInitialBranch("main").call().use { git ->
            File(remote, "README.md").writeText("v1\n")
            File(remote, ".gitignore").writeText("*.log\n")
            git.add().addFilepattern(".").call()
            git.commit().setMessage("first").setSign(false).call()
            git.branchCreate().setName("feature").call()
        }
        copy = File(temp.root, "copy")
        assertEquals(GitResult.Success(upToDate = false), client.clone(CloneRequest(url, "main", copy.path, null)))
    }

    @After
    fun stopServer() {
        server?.stop(0)
    }

    private fun pull(mode: PullMode, branch: String? = "main", token: String? = null) =
        client.pull(PullRequest(url, branch, copy.path, mode, token))

    private fun commit(dir: File, file: String, text: String) = Git.open(dir).use { git ->
        File(dir, file).writeText(text)
        git.add().addFilepattern(file).call()
        git.commit().setMessage(file).setSign(false).call().id
    }

    private fun head(dir: File) = Git.open(dir).use { it.repository.resolve(Constants.HEAD) }

    /** Every file of the working copy with its content, and every reference of the repository. */
    private fun snapshot(): Pair<Map<String, String>, Map<String, String>> {
        val files = copy.walkTopDown().filter { it.isFile }
            .filterNot { it.relativeTo(copy).path.startsWith(".git" + File.separator) }
            .associate { it.relativeTo(copy).path to it.readText() }
        val refs = Git.open(copy).use { git ->
            git.repository.refDatabase.refs.filter { it.name.startsWith(Constants.R_HEADS) || it.name == "HEAD" }
                .associate { it.name to it.objectId.name }
        }
        return files to refs
    }

    private fun assertUnchanged(mode: PullMode, expected: GitFailure, branch: String? = "main") {
        val before = snapshot()
        assertEquals(GitResult.Failure(expected), pull(mode, branch))
        assertEquals(before, snapshot())
    }

    @Test
    fun recognizesAWorkingCopyOfTheSameUrlAndBranchWithoutTouchingIt() {
        val before = snapshot()
        assertTrue(client.isWorkingCopy(url, "main", copy.path))
        assertTrue(client.isWorkingCopy(url, null, copy.path))
        assertEquals(before, snapshot())
    }

    @Test
    fun doesNotRecognizeAnotherUrlBranchOrFolder() {
        val other = temp.newFolder("other")
        File(other, "notes.txt").writeText("not git")
        assertFalse(client.isWorkingCopy(url, "feature", copy.path))
        assertFalse(client.isWorkingCopy("https://example.com/other.git", "main", copy.path))
        assertFalse(client.isWorkingCopy(url, "main", other.path))
        assertFalse(client.isWorkingCopy(url, "main", File(temp.root, "missing").path))
        Git.open(copy).use { it.checkout().setName(head(copy).name).call() }
        assertFalse(client.isWorkingCopy(url, null, copy.path))
    }

    @Test
    fun fastForwardBringsTheCopyToTheRemoteCommit() {
        val remoteHead = commit(remote, "README.md", "v2\n")
        assertEquals(GitResult.Success(upToDate = false), pull(PullMode.FAST_FORWARD_ONLY))
        assertEquals("v2\n", File(copy, "README.md").readText())
        assertEquals(remoteHead, head(copy))
        Git.open(copy).use { assertTrue(it.status().call().isClean) }
    }

    @Test
    fun fastForwardOfAnUpdatedCopyIsUpToDate() {
        assertEquals(GitResult.Success(upToDate = true), pull(PullMode.FAST_FORWARD_ONLY))
        assertEquals(GitResult.Success(upToDate = true), pull(PullMode.FAST_FORWARD_ONLY, branch = null))
    }

    @Test
    fun fastForwardIgnoresIgnoredFiles() {
        File(copy, "build.log").writeText("mine")
        commit(remote, "README.md", "v2\n")
        assertEquals(GitResult.Success(upToDate = false), pull(PullMode.FAST_FORWARD_ONLY))
        assertEquals("mine", File(copy, "build.log").readText())
    }

    @Test
    fun fastForwardRefusesAModifiedFile() {
        commit(remote, "README.md", "v2\n")
        File(copy, "README.md").writeText("mine\n")
        assertUnchanged(PullMode.FAST_FORWARD_ONLY, GitFailure.LOCAL_CHANGES)
    }

    @Test
    fun fastForwardRefusesAStagedOrUntrackedFile() {
        commit(remote, "README.md", "v2\n")
        File(copy, "new.txt").writeText("untracked")
        assertUnchanged(PullMode.FAST_FORWARD_ONLY, GitFailure.LOCAL_CHANGES)
        Git.open(copy).use { it.add().addFilepattern("new.txt").call() }
        assertUnchanged(PullMode.FAST_FORWARD_ONLY, GitFailure.LOCAL_CHANGES)
    }

    @Test
    fun fastForwardRefusesADivergedHistory() {
        commit(remote, "README.md", "v2\n")
        commit(copy, "local.txt", "local\n")
        assertUnchanged(PullMode.FAST_FORWARD_ONLY, GitFailure.DIVERGED)
    }

    @Test
    fun fastForwardRefusesLocalCommitsNotInTheRemote() {
        commit(copy, "local.txt", "local\n")
        assertUnchanged(PullMode.FAST_FORWARD_ONLY, GitFailure.DIVERGED)
    }

    @Test
    fun overwriteMakesTheCopyIdenticalToTheRemoteBranch() {
        val remoteHead = commit(remote, "README.md", "v2\n")
        commit(copy, "local.txt", "local commit\n")
        File(copy, "README.md").writeText("mine\n")
        File(copy, "untracked.txt").writeText("untracked")
        File(copy, "dir/nested").mkdirs()
        File(copy, "dir/nested/file.txt").writeText("untracked")
        File(copy, "build.log").writeText("ignored")

        assertEquals(GitResult.Success(upToDate = false), pull(PullMode.OVERWRITE))

        assertEquals(remoteHead, head(copy))
        assertEquals("v2\n", File(copy, "README.md").readText())
        assertFalse(File(copy, "local.txt").exists())
        assertFalse(File(copy, "untracked.txt").exists())
        assertFalse(File(copy, "dir").exists())
        // Files ignored by .gitignore are kept (docs/design/invariants.md).
        assertEquals("ignored", File(copy, "build.log").readText())
        Git.open(copy).use { assertTrue(it.status().call().isClean) }
    }

    @Test
    fun overwriteOfAnUnchangedUpdatedCopyIsUpToDate() {
        assertEquals(GitResult.Success(upToDate = true), pull(PullMode.OVERWRITE))
        File(copy, "README.md").writeText("mine\n")
        assertEquals(GitResult.Success(upToDate = false), pull(PullMode.OVERWRITE))
        assertEquals("v1\n", File(copy, "README.md").readText())
    }

    @Test
    fun aFolderWithoutGitIsAStorageFailureThatTouchesNothing() {
        File(copy, ".git").deleteRecursively()
        for (mode in PullMode.entries) {
            val before = copy.walkTopDown().filter { it.isFile }.associate { it.path to it.readText() }
            assertEquals(GitResult.Failure(GitFailure.STORAGE), pull(mode))
            assertEquals(before, copy.walkTopDown().filter { it.isFile }.associate { it.path to it.readText() })
        }
        assertEquals(
            GitResult.Failure(GitFailure.STORAGE),
            client.pull(PullRequest(url, null, File(temp.root, "none").path, PullMode.OVERWRITE, null))
        )
    }

    @Test
    fun anotherOriginIsARemoteFailureThatTouchesNothing() {
        commit(remote, "README.md", "v2\n")
        File(copy, "README.md").writeText("mine\n")
        Git.open(copy).use { git ->
            git.repository.config.setString("remote", "origin", "url", "https://example.com/other.git")
            git.repository.config.save()
        }
        for (mode in PullMode.entries) assertUnchanged(mode, GitFailure.REMOTE_OR_BRANCH_NOT_FOUND)
    }

    @Test
    fun anotherBranchIsRefusedWithoutSwitching() {
        commit(remote, "README.md", "v2\n")
        File(copy, "README.md").writeText("mine\n")
        for (mode in PullMode.entries) assertUnchanged(mode, GitFailure.WRONG_BRANCH, branch = "feature")
        Git.open(copy).use { git ->
            git.checkout().setName(head(copy).name).call()
        }
        for (mode in PullMode.entries) assertUnchanged(mode, GitFailure.WRONG_BRANCH, branch = null)
    }

    @Test
    fun aBranchDeletedFromTheRemoteIsNotFound() {
        Git.open(remote).use { git ->
            git.checkout().setName("feature").call()
            git.branchDelete().setBranchNames("main").setForce(true).call()
        }
        for (mode in PullMode.entries) assertUnchanged(mode, GitFailure.REMOTE_OR_BRANCH_NOT_FOUND)
    }

    @Test
    fun aRemoteAskingForCredentialsIsAnAuthenticationFailure() {
        val privateUrl = startUnauthorizedServer()
        Git.open(copy).use { git ->
            git.repository.config.setString("remote", "origin", "url", privateUrl)
            git.repository.config.save()
        }
        for (mode in PullMode.entries) {
            val before = snapshot()
            val result = client.pull(PullRequest(privateUrl, "main", copy.path, mode, "wrong-token"))
            assertEquals(GitResult.Failure(GitFailure.AUTHENTICATION), result)
            assertEquals(before, snapshot())
        }
        assertFalse(File(copy, ".git/config").readText().contains("wrong-token"))
    }

    @Test
    fun theTokenIsNotWrittenInTheRepositoryConfiguration() {
        commit(remote, "README.md", "v2\n")
        assertEquals(GitResult.Success(upToDate = false), pull(PullMode.FAST_FORWARD_ONLY, token = "secret-token"))
        assertFalse(File(copy, ".git/config").readText().contains("secret-token"))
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
