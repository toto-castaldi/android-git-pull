package com.totocastaldi.android.gitpull

import android.os.Environment
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.totocastaldi.android.gitpull.git.GitFailure
import com.totocastaldi.android.gitpull.git.GitResult
import com.totocastaldi.android.gitpull.repo.FailureReason
import com.totocastaldi.android.gitpull.repo.GitRepoSyncer
import com.totocastaldi.android.gitpull.repo.KeystoreTokenStore
import com.totocastaldi.android.gitpull.repo.PullStrategy
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoStore
import com.totocastaldi.android.gitpull.repo.RepoSyncer
import com.totocastaldi.android.gitpull.repo.SyncResult
import com.totocastaldi.android.gitpull.ui.RepoViewModel
import com.totocastaldi.android.gitpull.ui.TAG_ADD
import com.totocastaldi.android.gitpull.ui.TAG_REPO
import com.totocastaldi.android.gitpull.ui.TAG_SAVE
import com.totocastaldi.android.gitpull.ui.TAG_SYNC_ALL
import com.totocastaldi.android.gitpull.ui.TAG_SYNC_PROGRESS
import com.totocastaldi.android.gitpull.ui.editTheRepo
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.eclipse.jgit.api.Git
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sync action of US-002 and US-003 and "Update all" of US-004 on the device: the list while the operations run,
 * and real JGit clones and pulls in a folder of the shared storage from a local remote repository in the private
 * storage of the app (the HTTPS remotes are checked end to end with the app).
 */
@RunWith(AndroidJUnit4::class)
class SyncFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val dir = File(context.filesDir, "sync-flow-test")
    private val remote = File(dir, "remote")
    private val parent = File(Environment.getExternalStorageDirectory(), "Documents/gitpull-test-${UUID.randomUUID()}")
    private val folder = File(parent, "notes")

    private fun newRepository() =
        RepoRepository(RepoStore(File(dir, "repos.json")), KeystoreTokenStore(File(dir, "tokens"), "sync-flow-test"))

    @Before
    fun setUp() {
        shell("appops set ${context.packageName} MANAGE_EXTERNAL_STORAGE allow")
        assumeTrue("All files access not granted", Environment.isExternalStorageManager())
        dir.deleteRecursively()
        Git.init().setDirectory(remote).setInitialBranch("main").call().use { git ->
            File(remote, "README.md").writeText("# notes\n")
            git.add().addFilepattern(".").call()
            git.commit().setMessage("first").setSign(false).call()
        }
    }

    @After
    fun cleanUp() {
        dir.deleteRecursively()
        parent.deleteRecursively()
    }

    private fun savedRepo(branch: String? = null, strategy: PullStrategy = PullStrategy.FAST_FORWARD_ONLY): RepoConfig {
        val repo = RepoConfig(
            id = "r1",
            url = remote.toURI().toString(),
            branch = branch,
            folder = folder.path,
            strategy = strategy,
            customName = "notes"
        )
        RepoStore(File(dir, "repos.json")).save(listOf(repo))
        return repo
    }

    private fun start(syncer: RepoSyncer) {
        val model = RepoViewModel(newRepository(), syncer)
        compose.setContent { App(model, onOpenAccessSettings = {}) }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("notes")).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForText(text: String) = compose.waitUntil(20_000) {
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    /** Waits until the outcome of the repository, saved at the end of the operation, matches [done]. */
    private fun waitForOutcome(done: (SyncResult) -> Boolean) = compose.waitUntil(20_000) {
        done(newRepository().list().single().lastSync)
    }

    private fun commitInRemote(text: String) = Git.open(remote).use { git ->
        File(remote, "README.md").writeText(text)
        git.add().addFilepattern(".").call()
        git.commit().setMessage(text).setSign(false).call()
    }

    private fun syncAndWait(previous: SyncResult): SyncResult {
        compose.onNodeWithTag(TAG_REPO).performClick()
        waitForOutcome { it != previous }
        compose.waitForIdle()
        return newRepository().list().single().lastSync
    }

    @Test
    fun syncClonesARepositoryNeverClonedThenPullsItFastForward() {
        savedRepo()
        start(GitRepoSyncer())

        val cloned = syncAndWait(SyncResult.Never)
        assertTrue(cloned is SyncResult.Success && !cloned.upToDate)
        assertEquals("# notes\n", File(folder, "README.md").readText())
        compose.onNodeWithTag(TAG_REPO).assertIsEnabled()

        val upToDate = syncAndWait(cloned)
        assertTrue(upToDate is SyncResult.Success && upToDate.upToDate)
        waitForText(context.getString(R.string.sync_success_up_to_date, ""))

        commitInRemote("# notes v2\n")
        val pulled = syncAndWait(upToDate)
        assertTrue(pulled is SyncResult.Success && !pulled.upToDate)
        assertEquals("# notes v2\n", File(folder, "README.md").readText())
    }

    @Test
    fun fastForwardWithLocalChangesFailsAndKeepsTheFiles() {
        savedRepo()
        start(GitRepoSyncer())
        val cloned = syncAndWait(SyncResult.Never)
        File(folder, "README.md").writeText("mine\n")
        commitInRemote("# notes v2\n")

        val failed = syncAndWait(cloned)

        assertTrue(failed is SyncResult.Failure && failed.reason == FailureReason.LOCAL_CHANGES)
        waitForText(context.getString(R.string.reason_local_changes))
        assertEquals("mine\n", File(folder, "README.md").readText())
    }

    @Test
    fun overwriteMakesTheCopyIdenticalToTheRemote() {
        savedRepo(strategy = PullStrategy.OVERWRITE)
        start(GitRepoSyncer())
        val cloned = syncAndWait(SyncResult.Never)
        File(folder, "README.md").writeText("mine\n")
        File(folder, "untracked.txt").writeText("mine")
        commitInRemote("# notes v2\n")

        val pulled = syncAndWait(cloned)

        assertTrue(pulled is SyncResult.Success && !pulled.upToDate)
        assertEquals("# notes v2\n", File(folder, "README.md").readText())
        assertFalse(File(folder, "untracked.txt").exists())
    }

    @Test
    fun aClonedFolderThatIsNoLongerARepositoryFailsWithStorage() {
        savedRepo()
        start(GitRepoSyncer())
        val cloned = syncAndWait(SyncResult.Never)
        File(folder, ".git").deleteRecursively()

        val failed = syncAndWait(cloned)

        assertTrue(failed is SyncResult.Failure && failed.reason == FailureReason.STORAGE)
        assertEquals(listOf("README.md"), folder.list()!!.toList())
    }

    @Test
    fun aFailedCloneShowsTheReasonAndLeavesNothingInTheStorage() {
        savedRepo(branch = "missing")
        start(GitRepoSyncer())

        compose.onNodeWithTag(TAG_REPO).performClick()

        waitForText(context.getString(R.string.reason_remote_or_branch_not_found))
        assertFalse(parent.exists())
        compose.onNodeWithTag(TAG_REPO).assertIsEnabled()
    }

    @Test
    fun aNonEmptyFolderIsRejectedAndKeptAsItIs() {
        assertTrue(folder.mkdirs())
        File(folder, "mine.txt").writeText("keep")
        savedRepo()
        start(GitRepoSyncer())

        compose.onNodeWithTag(TAG_REPO).performClick()

        waitForText(context.getString(R.string.reason_storage))
        assertEquals(listOf("mine.txt"), folder.list()!!.toList())
        assertEquals("keep", File(folder, "mine.txt").readText())
    }

    @Test
    fun theListShowsTheRunningSyncAndStaysUsable() {
        savedRepo()
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        start { _, _ ->
            calls.incrementAndGet()
            release.await(20, TimeUnit.SECONDS)
            GitResult.Failure(GitFailure.NETWORK)
        }

        // The row has no Sync button: a tap on it starts the operation.
        compose.onNodeWithText(context.getString(R.string.action_sync)).assertDoesNotExist()
        compose.onNodeWithTag(TAG_REPO).performClick()
        compose.onNodeWithTag(TAG_SYNC_PROGRESS).assertExists()
        // A second tap while it runs starts no other operation.
        compose.onNodeWithTag(TAG_REPO).performClick()
        compose.waitForIdle()
        assertEquals(1, calls.get())
        // The edit form opens and closes while the operation runs.
        compose.editTheRepo()
        compose.onNodeWithTag(TAG_SAVE).assertExists()
        compose.onNodeWithText(context.getString(R.string.action_back)).performClick()
        compose.onNodeWithTag(TAG_SYNC_PROGRESS).assertExists()

        release.countDown()
        waitForText(context.getString(R.string.reason_network))
        compose.onNodeWithTag(TAG_SYNC_PROGRESS).assertDoesNotExist()
        compose.onNodeWithTag(TAG_REPO).assertIsEnabled()
        assertEquals(1, calls.get())
    }

    @Test
    fun updateAllSyncsEveryRepositoryAndShowsTheSummary() {
        val missing = RepoConfig(
            id = "r0",
            url = remote.toURI().toString(),
            branch = "missing",
            folder = File(parent, "missing").path,
            customName = "broken"
        )
        val repo = savedRepo()
        RepoStore(File(dir, "repos.json")).save(listOf(missing, repo))
        start(GitRepoSyncer())

        compose.onNodeWithTag(TAG_SYNC_ALL).performClick()

        waitForText(context.getString(R.string.update_all_summary, 1, 1))
        val outcomes = newRepository().list().associate { it.id to it.lastSync }
        val failed = outcomes.getValue("r0")
        assertTrue(failed is SyncResult.Failure && failed.reason == FailureReason.REMOTE_OR_BRANCH_NOT_FOUND)
        assertTrue(outcomes.getValue("r1") is SyncResult.Success)
        assertEquals("# notes\n", File(folder, "README.md").readText())
        assertFalse(File(parent, "missing").exists())
        waitForText(context.getString(R.string.reason_remote_or_branch_not_found))
    }

    @Test
    fun whileUpdateAllRunsTheRowActionsAndTheAddButtonAreDisabled() {
        savedRepo()
        val release = CountDownLatch(1)
        start { _, _ ->
            release.await(20, TimeUnit.SECONDS)
            GitResult.Success(upToDate = false)
        }

        compose.onNodeWithTag(TAG_SYNC_ALL).performClick()
        compose.onNodeWithTag(TAG_SYNC_PROGRESS).assertExists()
        compose.onNodeWithTag(TAG_SYNC_ALL).assertIsNotEnabled()
        compose.onNodeWithTag(TAG_REPO).assertIsNotEnabled()
        compose.onNodeWithTag(TAG_ADD).assertIsNotEnabled()

        release.countDown()
        waitForText(context.getString(R.string.update_all_summary, 1, 0))
        compose.onNodeWithTag(TAG_SYNC_ALL).assertIsEnabled()
        compose.onNodeWithTag(TAG_REPO).assertIsEnabled()
        compose.onNodeWithTag(TAG_ADD).assertIsEnabled()
    }

    private fun shell(command: String): String = instrumentation.uiAutomation.executeShellCommand(command).let { fd ->
        ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().use { it.readText() }
    }
}
