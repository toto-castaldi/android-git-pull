package com.totocastaldi.android.gitpull.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.totocastaldi.android.gitpull.git.GitFailure
import com.totocastaldi.android.gitpull.git.GitResult
import com.totocastaldi.android.gitpull.repo.AddResult
import com.totocastaldi.android.gitpull.repo.NewRepo
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoEdit
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoSyncer
import com.totocastaldi.android.gitpull.repo.canSync
import com.totocastaldi.android.gitpull.repo.toSyncResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** State of the repository list; [syncing] holds the ids of the repositories whose operation is running. */
data class RepoListState(
    val loaded: Boolean = false,
    val repos: List<RepoConfig> = emptyList(),
    val syncing: Set<String> = emptySet()
)

/** Outcome of a save request, as the add form shows it. */
sealed interface SaveOutcome {
    data class Done(val result: AddResult) : SaveOutcome

    data object Failed : SaveOutcome
}

/**
 * Repository list, add, edit, remove and sync flows. The repository is used from a single background thread
 * ([io]); git operations run on [gitDispatcher], so that the list stays usable while they run.
 */
class RepoViewModel(
    private val repository: RepoRepository,
    private val syncer: RepoSyncer,
    private val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
    private val gitDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Long = System::currentTimeMillis
) : ViewModel() {
    private val mutableState = MutableStateFlow(RepoListState())
    val state: StateFlow<RepoListState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val repos = withContext(io) { repository.list() }
            mutableState.update { it.copy(loaded = true, repos = repos) }
        }
    }

    fun add(new: NewRepo, onOutcome: (SaveOutcome) -> Unit) {
        viewModelScope.launch {
            val outcome = withContext(io) {
                runCatching { repository.add(new) }.fold(
                    onSuccess = { SaveOutcome.Done(it) },
                    // Only the type is kept: the message of an I/O or crypto exception is not shown.
                    onFailure = { SaveOutcome.Failed }
                )
            }
            if (outcome is SaveOutcome.Done && outcome.result is AddResult.Added) {
                val repos = withContext(io) { repository.list() }
                mutableState.update { it.copy(repos = repos) }
            }
            onOutcome(outcome)
        }
    }

    /** Applies [edit] to the repository [id]; [onDone] receives false if the change could not be saved. */
    fun update(id: String, edit: RepoEdit, onDone: (Boolean) -> Unit) = change(onDone) { repository.update(id, edit) }

    /** Deletes the token of the repository [id]. */
    fun removeToken(id: String, onDone: (Boolean) -> Unit) = change(onDone) { repository.removeToken(id) }

    /** Removes the repository [id] from the list, leaving the files of its folder as they are. */
    fun remove(id: String, onDone: (Boolean) -> Unit) = change(onDone) { repository.remove(id) }

    /**
     * Starts the Sync action of the repository [id] (REQ-SYNC-001): nothing happens if it is already running for
     * that repository (docs/design/invariants.md) or if the repository cannot be synchronized yet. At the end the
     * outcome is recorded with its time.
     */
    fun sync(id: String) {
        val repo = mutableState.value.repos.firstOrNull { it.id == id } ?: return
        if (id in mutableState.value.syncing || !repo.canSync()) return
        mutableState.update { it.copy(syncing = it.syncing + id) }
        viewModelScope.launch {
            val result = runSync(repo)
            val repos = withContext(io) {
                // Only the outcome is kept: the message of an I/O exception is not shown.
                runCatching { repository.recordSync(id, repo.branch, result.toSyncResult(now())) }
                repository.list()
            }
            mutableState.update { it.copy(repos = repos, syncing = it.syncing - id) }
        }
    }

    @Suppress("TooGenericExceptionCaught") // A failure of the token store or of the operation is an outcome.
    private suspend fun runSync(repo: RepoConfig): GitResult = try {
        val token = withContext(io) { repository.token(repo) }
        withContext(gitDispatcher) { syncer.sync(repo, token) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        GitResult.Failure(GitFailure.OTHER)
    }

    private fun change(onDone: (Boolean) -> Unit, action: () -> Unit) {
        viewModelScope.launch {
            // Only the outcome is kept: the message of an I/O or crypto exception is not shown.
            val succeeded = withContext(io) { runCatching(action).isSuccess }
            val repos = withContext(io) { repository.list() }
            mutableState.update { it.copy(repos = repos) }
            onDone(succeeded)
        }
    }
}
