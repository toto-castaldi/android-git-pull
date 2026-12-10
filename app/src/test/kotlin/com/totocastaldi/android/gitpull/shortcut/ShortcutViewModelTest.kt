package com.totocastaldi.android.gitpull.shortcut

import com.totocastaldi.android.gitpull.git.GitFailure
import com.totocastaldi.android.gitpull.git.GitResult
import com.totocastaldi.android.gitpull.repo.AddResult
import com.totocastaldi.android.gitpull.repo.FailureReason
import com.totocastaldi.android.gitpull.repo.NewRepo
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoPersistence
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoSyncer
import com.totocastaldi.android.gitpull.repo.RunningSyncs
import com.totocastaldi.android.gitpull.repo.SyncRecorder
import com.totocastaldi.android.gitpull.repo.SyncResult
import com.totocastaldi.android.gitpull.repo.TokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** The flow of a "Sync and open" shortcut, with a simulated git operation (REQ-SYNC-005). */
@OptIn(ExperimentalCoroutinesApi::class)
class ShortcutViewModelTest {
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

    private val dispatcher = StandardTestDispatcher()
    private val persistence = MemoryPersistence()
    private val repository = RepoRepository(persistence, MemoryTokens())
    private val running = RunningSyncs()
    private val synced = mutableListOf<Pair<String, String?>>()
    private var outcome: GitResult = GitResult.Success(upToDate = false)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun add(launch: String? = "com.notes", token: String = ""): RepoConfig {
        val new = NewRepo("https://h/notes.git", "", "/f/notes", token, launchPackage = launch)
        return (repository.add(new) as AddResult.Added).repo
    }

    private fun TestScope.open(id: String?, hasAccess: Boolean = true): ShortcutViewModel {
        val syncer = RepoSyncer { repo, token ->
            synced += repo.id to token
            outcome
        }
        val recorder = SyncRecorder(repository, syncer, dispatcher, running, gitDispatcher = dispatcher, now = { NOW })
        val model = ShortcutViewModel(id, repository, dispatcher, recorder)
        model.open(hasAccess)
        advanceUntilIdle()
        return model
    }

    @Test
    fun aSuccessfulSyncIsRecordedAndStartsTheApp() = runTest(dispatcher) {
        val repo = add(token = "tok")
        val model = open(repo.id)

        assertEquals(listOf(repo.id to "tok"), synced)
        assertEquals(SyncResult.Success(NOW, false), persistence.saved.single().lastSync)
        assertEquals(ShortcutState.Launch("notes", "com.notes"), model.state.value)

        model.launchHandled(started = true)
        assertEquals(ShortcutState.Done, model.state.value)
    }

    @Test
    fun aFailedSyncIsRecordedShowsTheReasonAndStartsTheAppOnRequest() = runTest(dispatcher) {
        val repo = add()
        outcome = GitResult.Failure(GitFailure.NETWORK)
        val model = open(repo.id)

        assertEquals(SyncResult.Failure(NOW, FailureReason.NETWORK), persistence.saved.single().lastSync)
        assertEquals(ShortcutState.Failed("notes", FailureReason.NETWORK, "com.notes"), model.state.value)

        model.openApp()
        assertEquals(ShortcutState.Launch("notes", "com.notes"), model.state.value)
    }

    @Test
    fun anAppThatCannotBeStartedIsReported() = runTest(dispatcher) {
        val model = open(add().id)

        model.launchHandled(started = false)
        assertEquals(ShortcutState.LaunchFailed("notes"), model.state.value)
    }

    @Test
    fun withoutAccessNothingIsSynchronizedUntilItIsGranted() = runTest(dispatcher) {
        val repo = add()
        val model = open(repo.id, hasAccess = false)

        assertEquals(ShortcutState.NeedsAccess("notes"), model.state.value)
        assertTrue(synced.isEmpty())
        assertEquals(SyncResult.Never, persistence.saved.single().lastSync)

        model.open(hasAccess = true)
        advanceUntilIdle()
        assertEquals(ShortcutState.Launch("notes", "com.notes"), model.state.value)
    }

    @Test
    fun aRemovedRepositoryOrOneWithoutAppIsUnavailable() = runTest(dispatcher) {
        assertEquals(ShortcutState.Unavailable, open("gone").state.value)
        assertEquals(ShortcutState.Unavailable, open(add(launch = null).id).state.value)
        assertTrue(synced.isEmpty())
    }

    @Test
    fun aRepositoryAlreadySynchronizingIsNotSynchronizedTwice() = runTest(dispatcher) {
        val repo = add()
        running.tryStart(repo.id)
        val model = open(repo.id)

        assertTrue(synced.isEmpty())
        assertEquals(ShortcutState.Failed("notes", null, "com.notes"), model.state.value)
    }

    @Test
    fun onceStartedTheShortcutDoesNotSynchronizeAgainOnResume() = runTest(dispatcher) {
        val model = open(add().id)
        model.open(hasAccess = true)
        advanceUntilIdle()

        assertEquals(1, synced.size)
    }

    private companion object {
        const val NOW = 1_000L
    }
}
