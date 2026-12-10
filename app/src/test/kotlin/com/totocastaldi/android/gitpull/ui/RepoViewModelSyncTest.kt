package com.totocastaldi.android.gitpull.ui

import com.totocastaldi.android.gitpull.git.GitFailure
import com.totocastaldi.android.gitpull.git.GitResult
import com.totocastaldi.android.gitpull.repo.AddResult
import com.totocastaldi.android.gitpull.repo.FailureReason
import com.totocastaldi.android.gitpull.repo.NewRepo
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoEdit
import com.totocastaldi.android.gitpull.repo.RepoPersistence
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoSyncer
import com.totocastaldi.android.gitpull.repo.RunningSyncs
import com.totocastaldi.android.gitpull.repo.SyncResult
import com.totocastaldi.android.gitpull.repo.TokenStore
import com.totocastaldi.android.gitpull.repo.ValidationError
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The list states of the Sync action, with a simulated git operation (docs/design/test-strategy.md). */
@OptIn(ExperimentalCoroutinesApi::class)
class RepoViewModelSyncTest {
    private class MemoryPersistence : RepoPersistence {
        var saved: List<RepoConfig> = emptyList()
        var failSave = false

        override fun load() = saved

        override fun save(repos: List<RepoConfig>) {
            if (failSave) throw IOException("disk full")
            saved = repos
        }
    }

    private class MemoryTokens : TokenStore {
        val tokens = mutableMapOf<String, String>()

        override fun save(repoId: String, token: String) {
            tokens[repoId] = token
        }

        override fun read(repoId: String) = tokens[repoId]

        override fun delete(repoId: String) {
            tokens.remove(repoId)
        }
    }

    /** A git operation that waits for [outcome] and remembers what it was called with. */
    private class GatedSyncer : RepoSyncer {
        val outcome = CompletableDeferred<GitResult>()
        val calls = mutableListOf<Pair<String, String?>>()

        override fun sync(repo: RepoConfig, token: String?): GitResult {
            synchronized(calls) { calls += repo.id to token }
            return runBlocking { outcome.await() }
        }
    }

    private val dispatcher = StandardTestDispatcher()
    private val persistence = MemoryPersistence()
    private val tokens = MemoryTokens()
    private val repository = RepoRepository(persistence, tokens)
    private val syncer = GatedSyncer()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun add(url: String, token: String = "", launch: String? = null): RepoConfig {
        val new = NewRepo(url, "", "/f/" + url.substringAfterLast('/'), token, launchPackage = launch)
        return (repository.add(new) as AddResult.Added).repo
    }

    private fun TestScope.model(git: RepoSyncer = syncer): RepoViewModel =
        RepoViewModel(repository, git, io = dispatcher, gitDispatcher = Dispatchers.Default, now = { NOW }).also {
            advanceUntilIdle()
        }

    @Test
    fun theRepositoryIsShownAsSyncingThenWithItsOutcome() = runTest(dispatcher) {
        val repo = add("https://h/notes.git", token = "tok")
        val model = model()

        model.sync(repo.id)
        assertEquals(setOf(repo.id), model.state.value.syncing)

        syncer.outcome.complete(GitResult.Success(upToDate = false))
        awaitSyncs(model)

        assertEquals(listOf(repo.id to "tok"), syncer.calls)
        assertEquals(SyncResult.Success(NOW, false), model.state.value.repos.single().lastSync)
        assertEquals(SyncResult.Success(NOW, false), persistence.saved.single().lastSync)
    }

    @Test
    fun aSecondSyncOfTheSameRepositoryIsIgnoredWhileTheFirstRuns() = runTest(dispatcher) {
        val repo = add("https://h/notes.git")
        val model = model()

        model.sync(repo.id)
        model.sync(repo.id)
        syncer.outcome.complete(GitResult.Failure(GitFailure.NETWORK))
        awaitSyncs(model)

        assertEquals(1, syncer.calls.size)
        assertEquals(SyncResult.Failure(NOW, FailureReason.NETWORK), model.state.value.repos.single().lastSync)
    }

    @Test
    fun aSyncOfTheRowIsIgnoredWhileAShortcutSynchronizesTheRepository() = runTest(dispatcher) {
        val repo = add("https://h/notes.git")
        val running = RunningSyncs()
        val model = RepoViewModel(repository, syncer, io = dispatcher, now = { NOW }, running = running)
        advanceUntilIdle()
        running.tryStart(repo.id)

        model.sync(repo.id)
        advanceUntilIdle()

        assertTrue(syncer.calls.isEmpty())
        assertTrue(model.state.value.syncing.isEmpty())
        running.finish(repo.id)
    }

    @Test
    fun theListShowsTheOutcomeRecordedByAShortcutWhenRefreshed() = runTest(dispatcher) {
        val repo = add("https://h/notes.git")
        val model = model()
        repository.recordSync(repo.id, null, repo.folder, SyncResult.Success(NOW, true))

        model.refresh()
        advanceUntilIdle()

        assertEquals(SyncResult.Success(NOW, true), model.state.value.repos.single().lastSync)
    }

    @Test
    fun aFailedRemovalKeepsTheRepositoryAndNamesItUntilTheMessageIsShown() = runTest(dispatcher) {
        val repo = add("https://h/notes.git", token = "tok")
        val model = model()
        persistence.failSave = true

        model.remove(repo.id)
        advanceUntilIdle()

        assertEquals(listOf(repo.id), model.state.value.repos.map { it.id })
        assertEquals("notes", model.state.value.removeFailed)
        model.messageShown(ShownMessage.REMOVE_FAILED)
        assertEquals(null, model.state.value.removeFailed)
    }

    @Test
    fun theListStaysUsableWhileASyncRuns() = runTest(dispatcher) {
        val first = add("https://h/first.git")
        val second = add("https://h/second.git")
        val model = model()

        model.sync(first.id)
        var removed = false
        model.remove(second.id) { removed = it }
        advanceUntilIdle()

        assertTrue(removed)
        assertEquals(listOf(first.id), model.state.value.repos.map { it.id })
        assertEquals(setOf(first.id), model.state.value.syncing)

        syncer.outcome.complete(GitResult.Success(upToDate = false))
        awaitSyncs(model)
    }

    @Test
    fun aClonedRepositorySyncsAgainAndRecordsThePullOutcome() = runTest(dispatcher) {
        val repo = add("https://h/notes.git")
        repository.recordSync(repo.id, null, repo.folder, SyncResult.Success(1L, false))
        val model = model()

        model.sync(repo.id)
        syncer.outcome.complete(GitResult.Failure(GitFailure.LOCAL_CHANGES))
        awaitSyncs(model)

        assertEquals(listOf(repo.id to null), syncer.calls)
        val synced = model.state.value.repos.single()
        assertEquals(SyncResult.Failure(NOW, FailureReason.LOCAL_CHANGES), synced.lastSync)
        assertTrue(synced.cloned)
    }

    @Test
    fun aFailingOperationIsRecordedAsAFailure() = runTest(dispatcher) {
        val repo = add("https://h/notes.git")
        val model = model(git = RepoSyncer { _, _ -> error("unexpected") })

        model.sync(repo.id)
        awaitSyncs(model)

        assertEquals(SyncResult.Failure(NOW, FailureReason.OTHER), model.state.value.repos.single().lastSync)
    }

    @Test
    fun updateAllSyncsEveryRepositoryInOrderAndAFailureDoesNotStopTheOthers() = runTest(dispatcher) {
        val first = add("https://h/first.git")
        val second = add("https://h/second.git", token = "tok")
        val third = add("https://h/third.git")
        repository.recordSync(third.id, null, third.folder, SyncResult.Success(1L, false))
        val outcomes = mapOf(
            first.id to GitResult.Success(upToDate = false),
            second.id to GitResult.Failure(GitFailure.AUTHENTICATION)
        )
        val calls = mutableListOf<Pair<String, Boolean>>()
        val model = model(
            git = RepoSyncer { repo, _ ->
                synchronized(calls) { calls += repo.id to repo.cloned }
                when (repo.id) {
                    third.id -> error("unexpected")
                    else -> outcomes.getValue(repo.id)
                }
            }
        )

        model.syncAll()
        awaitUpdateAll(model)

        // Clone of the repositories not yet cloned, pull of the cloned one, one at a time in the order of the list.
        assertEquals(listOf(first.id to false, second.id to false, third.id to true), calls)
        val repos = model.state.value.repos.associateBy { it.id }
        assertEquals(SyncResult.Success(NOW, false), repos.getValue(first.id).lastSync)
        assertEquals(SyncResult.Failure(NOW, FailureReason.AUTHENTICATION), repos.getValue(second.id).lastSync)
        assertEquals(SyncResult.Failure(NOW, FailureReason.OTHER), repos.getValue(third.id).lastSync)
        assertEquals(UpdateAllSummary(succeeded = 1, failed = 2), model.state.value.summary)

        model.messageShown(ShownMessage.UPDATE_ALL_SUMMARY)
        assertNull(model.state.value.summary)
    }

    @Test
    fun whileUpdateAllRunsTheRowsWaitAndOtherSyncsAreIgnored() = runTest(dispatcher) {
        val first = add("https://h/first.git")
        val second = add("https://h/second.git")
        val model = model()

        model.syncAll()
        awaitCalls(1)
        val running = model.state.value
        assertTrue(running.updatingAll)
        assertEquals(setOf(first.id), running.syncing)
        assertEquals(setOf(second.id), running.waiting)

        model.sync(second.id)
        model.syncAll()
        syncer.outcome.complete(GitResult.Success(upToDate = true))
        awaitUpdateAll(model)

        assertEquals(listOf(first.id to null, second.id to null), syncer.calls)
        assertEquals(UpdateAllSummary(succeeded = 2, failed = 0), model.state.value.summary)
        assertTrue(model.state.value.waiting.isEmpty())
    }

    @Test
    fun updateAllDoesNotStartWhileASyncRuns() = runTest(dispatcher) {
        val repo = add("https://h/notes.git")
        val model = model()

        model.sync(repo.id)
        model.syncAll()
        assertFalse(model.state.value.updatingAll)

        syncer.outcome.complete(GitResult.Success(upToDate = false))
        awaitSyncs(model)
        assertEquals(1, syncer.calls.size)
        assertNull(model.state.value.summary)
    }

    @Test
    fun aSuccessfulSyncOfTheRowRequestsTheChosenApp() = runTest(dispatcher) {
        val repo = add("https://h/notes.git", launch = "com.notes")
        val model = model()

        model.sync(repo.id)
        syncer.outcome.complete(GitResult.Success(upToDate = true))
        awaitSyncs(model)

        assertEquals(LaunchRequest("com.notes", "notes"), model.state.value.launch)
        model.launchHandled(started = true)
        assertNull(model.state.value.launch)
        assertNull(model.state.value.launchFailed)
    }

    @Test
    fun aFailedSyncRequestsNoApp() = runTest(dispatcher) {
        val repo = add("https://h/notes.git", launch = "com.notes")
        val model = model()

        model.sync(repo.id)
        syncer.outcome.complete(GitResult.Failure(GitFailure.NETWORK))
        awaitSyncs(model)

        assertNull(model.state.value.launch)
    }

    @Test
    fun withoutAChosenAppNoAppIsRequested() = runTest(dispatcher) {
        val repo = add("https://h/notes.git")
        val model = model()

        model.sync(repo.id)
        syncer.outcome.complete(GitResult.Success(upToDate = false))
        awaitSyncs(model)

        assertNull(model.state.value.launch)
    }

    @Test
    fun updateAllRequestsNoApp() = runTest(dispatcher) {
        add("https://h/first.git", launch = "com.notes")
        add("https://h/second.git", launch = "com.other")
        val model = model(git = RepoSyncer { _, _ -> GitResult.Success(upToDate = false) })

        model.syncAll()
        awaitUpdateAll(model)

        assertNull(model.state.value.launch)
        assertEquals(UpdateAllSummary(succeeded = 2, failed = 0), model.state.value.summary)
    }

    @Test
    fun anAppThatCannotBeStartedLeavesTheSyncSuccessfulAndIsReported() = runTest(dispatcher) {
        val repo = add("https://h/notes.git", launch = "com.missing")
        val model = model()

        model.sync(repo.id)
        syncer.outcome.complete(GitResult.Success(upToDate = false))
        awaitSyncs(model)
        model.launchHandled(started = false)

        assertNull(model.state.value.launch)
        assertEquals("notes", model.state.value.launchFailed)
        assertEquals(SyncResult.Success(NOW, false), model.state.value.repos.single().lastSync)
        model.messageShown(ShownMessage.LAUNCH_FAILED)
        assertNull(model.state.value.launchFailed)
    }

    private fun TestScope.awaitCalls(count: Int) {
        repeat(MAX_WAITS) {
            advanceUntilIdle()
            if (synchronized(syncer.calls) { syncer.calls.size } >= count) return
            Thread.sleep(WAIT_MS)
        }
        error("operation not started")
    }

    private fun TestScope.awaitUpdateAll(model: RepoViewModel) {
        repeat(MAX_WAITS) {
            advanceUntilIdle()
            if (!model.state.value.updatingAll) return
            Thread.sleep(WAIT_MS)
        }
        error("update all still running")
    }

    /**
     * Moves the repository of [url], cloned and synchronized, to [folder] through the edit, with [adopted] the folders
     * that already hold its working copy, then runs its Sync with [result]. Returns the outcome of the edit and the
     * repository the operation received.
     */
    private fun TestScope.moveAndSync(
        url: String,
        folder: String,
        adopted: Set<String>,
        result: GitResult
    ): Pair<EditOutcome?, RepoConfig?> {
        val moving = RepoRepository(persistence, tokens, { _, _, f -> f in adopted })
        val repo = (moving.add(NewRepo(url, "", "/f/old", "")) as AddResult.Added).repo
        moving.recordSync(repo.id, null, repo.folder, SyncResult.Success(1L, false))
        var synced: RepoConfig? = null
        val model = RepoViewModel(
            moving,
            { r, _ -> result.also { synced = r } },
            io = dispatcher,
            gitDispatcher = Dispatchers.Default,
            now = { NOW }
        )
        advanceUntilIdle()
        var outcome: EditOutcome? = null
        model.update(repo.id, RepoEdit("", "", "", repo.strategy, folder = folder)) { outcome = it }
        advanceUntilIdle()
        assertEquals(SyncResult.Never, model.state.value.repos.single().lastSync)
        model.sync(repo.id)
        awaitSyncs(model)
        return outcome to synced
    }

    @Test
    fun afterMovingToAFolderWithTheWorkingCopySyncPulls() = runTest(dispatcher) {
        val (outcome, synced) =
            moveAndSync("https://h/notes.git", "/f/new", setOf("/f/new"), GitResult.Success(upToDate = true))

        assertEquals(EditOutcome.Saved, outcome)
        assertEquals("/f/new", synced?.folder)
        assertTrue(synced!!.cloned)
    }

    @Test
    fun afterMovingToANonEmptyFolderSyncClonesAndRecordsTheStorageReason() = runTest(dispatcher) {
        val (outcome, synced) =
            moveAndSync("https://h/notes.git", "/f/new", emptySet(), GitResult.Failure(GitFailure.STORAGE))

        assertEquals(EditOutcome.Saved, outcome)
        assertFalse(synced!!.cloned)
        val repo = persistence.saved.single()
        assertEquals("/f/new", repo.folder)
        assertEquals(SyncResult.Failure(NOW, FailureReason.STORAGE), repo.lastSync)
        assertFalse(repo.cloned)
    }

    @Test
    fun afterMovingToAnEmptyFolderSyncClonesIt() = runTest(dispatcher) {
        val (_, synced) =
            moveAndSync("https://h/notes.git", "/f/new", emptySet(), GitResult.Success(upToDate = false))

        assertFalse(synced!!.cloned)
        assertTrue(persistence.saved.single().cloned)
    }

    @Test
    fun aFolderOfAnotherRepositoryIsRejected() = runTest(dispatcher) {
        add("https://h/other.git")
        val moving = RepoRepository(persistence, tokens)
        val repo = (moving.add(NewRepo("https://h/notes.git", "", "/f/old", "")) as AddResult.Added).repo
        val model = RepoViewModel(moving, syncer, io = dispatcher, gitDispatcher = Dispatchers.Default, now = { NOW })
        advanceUntilIdle()
        var outcome: EditOutcome? = null

        model.update(repo.id, RepoEdit("", "", "", repo.strategy, folder = "/f/other.git")) { outcome = it }
        advanceUntilIdle()

        assertEquals(EditOutcome.Rejected(ValidationError.FOLDER_IN_USE), outcome)
        assertEquals("/f/old", persistence.saved.last().folder)
    }

    /** The operation runs on a real thread: wait until no repository is syncing. */
    private fun TestScope.awaitSyncs(model: RepoViewModel) {
        repeat(MAX_WAITS) {
            advanceUntilIdle()
            if (model.state.value.syncing.isEmpty()) return
            Thread.sleep(WAIT_MS)
        }
        error("sync still running")
    }

    private companion object {
        const val NOW = 1_000L
        const val MAX_WAITS = 200
        const val WAIT_MS = 10L
    }
}
