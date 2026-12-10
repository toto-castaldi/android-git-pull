package com.totocastaldi.android.gitpull.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.totocastaldi.android.gitpull.git.GitResult
import com.totocastaldi.android.gitpull.repo.AddResult
import com.totocastaldi.android.gitpull.repo.EditResult
import com.totocastaldi.android.gitpull.repo.LaunchAfterSync
import com.totocastaldi.android.gitpull.repo.NewRepo
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoEdit
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoSyncer
import com.totocastaldi.android.gitpull.repo.RunningSyncs
import com.totocastaldi.android.gitpull.repo.SyncRecorder
import com.totocastaldi.android.gitpull.repo.SyncTrigger
import com.totocastaldi.android.gitpull.repo.ValidationError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * State of the repository list; [syncing] holds the ids of the repositories whose operation is running. While
 * "Update all" runs, [updatingAll] is true and [waiting] holds the ids still to be synchronized; [summary] is the
 * outcome of the last run, until it is shown. [launch] is the app to start after a successful Sync of a row, until
 * it is started (REQ-SYNC-004); [launchFailed] is the name of the repository whose app could not be started, until
 * the message is shown. [removeFailed] is the name of the repository that could not be removed, until the message is
 * shown.
 */
data class RepoListState(
    val loaded: Boolean = false,
    val repos: List<RepoConfig> = emptyList(),
    val syncing: Set<String> = emptySet(),
    val updatingAll: Boolean = false,
    val waiting: Set<String> = emptySet(),
    val summary: UpdateAllSummary? = null,
    val launch: LaunchRequest? = null,
    val launchFailed: String? = null,
    val removeFailed: String? = null
)

/** A one-time message of the list, forgotten once it is shown. */
enum class ShownMessage {
    UPDATE_ALL_SUMMARY,
    LAUNCH_FAILED,
    REMOVE_FAILED
}

/** The app [packageName] to start after the Sync of the repository [repoName] (REQ-SYNC-004). */
data class LaunchRequest(val packageName: String, val repoName: String)

/** How many repositories "Update all" synchronized and how many failed (REQ-SYNC-003). */
data class UpdateAllSummary(val succeeded: Int, val failed: Int)

/** Outcome of a save request, as the add form shows it. */
sealed interface SaveOutcome {
    data class Done(val result: AddResult) : SaveOutcome

    data object Failed : SaveOutcome
}

/** Outcome of an edit request, as the edit form shows it. */
sealed interface EditOutcome {
    data object Saved : EditOutcome

    data class Rejected(val error: ValidationError) : EditOutcome

    data object Failed : EditOutcome
}

/**
 * Repository list, add, edit, remove and sync flows. The repository is used from a single background thread
 * ([io]), shared with the "Sync and open" shortcuts as [running]; git operations run on [gitDispatcher], so that
 * the list stays usable while they run.
 */
class RepoViewModel(
    private val repository: RepoRepository,
    syncer: RepoSyncer,
    private val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
    gitDispatcher: CoroutineDispatcher = Dispatchers.IO,
    now: () -> Long = System::currentTimeMillis,
    running: RunningSyncs = RunningSyncs()
) : ViewModel() {
    private val mutableState = MutableStateFlow(RepoListState())
    val state: StateFlow<RepoListState> = mutableState.asStateFlow()
    private val recorder = SyncRecorder(repository, syncer, io, running, gitDispatcher, now)

    init {
        refresh()
    }

    /** Reads the list again, for example after a shortcut recorded the outcome of a Sync (REQ-SYNC-005). */
    fun refresh() {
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

    /**
     * Applies [edit] to the repository [id]; [onOutcome] receives the reason if a new folder is refused, or
     * [EditOutcome.Failed] if the change could not be saved. A new folder is checked with JGit, off the main thread.
     */
    fun update(id: String, edit: RepoEdit, onOutcome: (EditOutcome) -> Unit) {
        viewModelScope.launch {
            val outcome = withContext(io) {
                // Only the outcome is kept: the message of an I/O or crypto exception is not shown.
                runCatching { repository.update(id, edit) }.fold(
                    onSuccess = {
                        when (it) {
                            is EditResult.Updated -> EditOutcome.Saved
                            is EditResult.Rejected -> EditOutcome.Rejected(it.error)
                        }
                    },
                    onFailure = { EditOutcome.Failed }
                )
            }
            val repos = withContext(io) { repository.list() }
            mutableState.update { it.copy(repos = repos) }
            onOutcome(outcome)
        }
    }

    /** Deletes the token of the repository [id]. */
    fun removeToken(id: String, onDone: (Boolean) -> Unit) = change(onDone) { repository.removeToken(id) }

    /**
     * Removes the repository [id] from the list, leaving the files of its folder as they are; if it cannot be removed,
     * [RepoListState.removeFailed] names it.
     */
    fun remove(id: String, onDone: (Boolean) -> Unit = {}) {
        val name = mutableState.value.repos.firstOrNull { it.id == id }?.name
        change({ removed ->
            if (!removed) mutableState.update { it.copy(removeFailed = name) }
            onDone(removed)
        }) { repository.remove(id) }
    }

    /**
     * Starts the Sync action of the repository [id], a clone or a pull (REQ-SYNC-001, REQ-SYNC-002): nothing
     * happens if it is already running for that repository, also from a shortcut (docs/design/invariants.md). At the
     * end the outcome is recorded with its time; after a success the app chosen for the repository, if any, is
     * requested in [RepoListState.launch] (REQ-SYNC-004).
     */
    fun sync(id: String) {
        val current = mutableState.value
        if (current.updatingAll || id in current.syncing) return
        val repo = current.repos.firstOrNull { it.id == id }?.takeIf { recorder.tryStart(id) } ?: return
        mutableState.update { it.copy(syncing = it.syncing + id) }
        viewModelScope.launch {
            val recorded = recorder.syncAndRecord(repo)
            mutableState.update { it.copy(repos = recorded.repos, syncing = it.syncing - id) }
            val result = recorded.result
            // The configuration as it is now: the app may have been changed or the repository removed meanwhile.
            val latest = mutableState.value.repos.firstOrNull { it.id == id } ?: return@launch
            LaunchAfterSync.packageToLaunch(latest, result, SyncTrigger.ROW)?.let { pkg ->
                mutableState.update { it.copy(launch = LaunchRequest(pkg, latest.name)) }
            }
        }
    }

    /**
     * The requested app has been handled: if it could not be started ([started] false), [RepoListState.launchFailed]
     * names its repository; the outcome of the Sync stays as recorded.
     */
    fun launchHandled(started: Boolean) = mutableState.update {
        it.copy(launch = null, launchFailed = if (started) it.launchFailed else it.launch?.repoName)
    }

    /**
     * Starts "Update all" (REQ-SYNC-003): every repository of the list, one at a time in the order of the list, is
     * cloned or pulled as by its Sync action; a failure does not stop the others. Nothing happens if an operation is
     * already running. A repository whose Sync a shortcut is running is skipped and counted as failed. At the end
     * [RepoListState.summary] counts the successes and the failures. No app is started (REQ-SYNC-004).
     */
    fun syncAll() {
        val current = mutableState.value
        if (current.updatingAll || current.syncing.isNotEmpty() || current.repos.isEmpty()) return
        val repos = current.repos
        mutableState.update { it.copy(updatingAll = true, waiting = repos.map { r -> r.id }.toSet(), summary = null) }
        viewModelScope.launch {
            var succeeded = 0
            for (repo in repos) {
                if (!recorder.tryStart(repo.id)) {
                    mutableState.update { it.copy(waiting = it.waiting - repo.id) }
                    continue
                }
                mutableState.update { it.copy(syncing = it.syncing + repo.id, waiting = it.waiting - repo.id) }
                val recorded = recorder.syncAndRecord(repo)
                mutableState.update { it.copy(repos = recorded.repos, syncing = it.syncing - repo.id) }
                if (recorded.result is GitResult.Success) succeeded++
            }
            mutableState.update {
                it.copy(updatingAll = false, summary = UpdateAllSummary(succeeded, repos.size - succeeded))
            }
        }
    }

    /**
     * Forgets the summary of "Update all", the failed start of an app or the failed removal once [message]
     * is shown.
     */
    fun messageShown(message: ShownMessage) = mutableState.update {
        when (message) {
            ShownMessage.UPDATE_ALL_SUMMARY -> it.copy(summary = null)
            ShownMessage.LAUNCH_FAILED -> it.copy(launchFailed = null)
            ShownMessage.REMOVE_FAILED -> it.copy(removeFailed = null)
        }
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
