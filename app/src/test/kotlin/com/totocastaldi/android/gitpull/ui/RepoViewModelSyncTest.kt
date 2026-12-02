package com.totocastaldi.android.gitpull.ui

import com.totocastaldi.android.gitpull.git.GitFailure
import com.totocastaldi.android.gitpull.git.GitResult
import com.totocastaldi.android.gitpull.repo.AddResult
import com.totocastaldi.android.gitpull.repo.FailureReason
import com.totocastaldi.android.gitpull.repo.NewRepo
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoPersistence
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoSyncer
import com.totocastaldi.android.gitpull.repo.SyncResult
import com.totocastaldi.android.gitpull.repo.TokenStore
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The list states of the Sync action, with a simulated git operation (docs/design/test-strategy.md). */
@OptIn(ExperimentalCoroutinesApi::class)
class RepoViewModelSyncTest {
    private class MemoryPersistence : RepoPersistence {
        var saved: List<RepoConfig> = emptyList()

        override fun load() = saved

        override fun save(repos: List<RepoConfig>) {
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

    private fun add(url: String, token: String = ""): RepoConfig =
        (repository.add(NewRepo(url, "", "/f/" + url.substringAfterLast('/'), token)) as AddResult.Added).repo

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
        repository.recordSync(repo.id, null, SyncResult.Success(1L, false))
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
