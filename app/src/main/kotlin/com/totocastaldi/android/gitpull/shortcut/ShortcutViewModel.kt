package com.totocastaldi.android.gitpull.shortcut

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.totocastaldi.android.gitpull.git.GitResult
import com.totocastaldi.android.gitpull.repo.FailureReason
import com.totocastaldi.android.gitpull.repo.LaunchAfterSync
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.ShortcutPlan
import com.totocastaldi.android.gitpull.repo.ShortcutStart
import com.totocastaldi.android.gitpull.repo.SyncRecorder
import com.totocastaldi.android.gitpull.repo.SyncTrigger
import com.totocastaldi.android.gitpull.repo.toFailureReason
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the screen of a "Sync and open" shortcut shows (REQ-SYNC-005). */
sealed interface ShortcutState {
    /** The repository is being read. */
    data object Loading : ShortcutState

    /** The repository was removed or has no app any more. */
    data object Unavailable : ShortcutState

    /** All files access is missing: nothing is synchronized nor started until it is granted. */
    data class NeedsAccess(val name: String) : ShortcutState

    /** The Sync of the repository [name] is running. */
    data class Syncing(val name: String) : ShortcutState

    /** The app [packageName] is to be started now. */
    data class Launch(val name: String, val packageName: String) : ShortcutState

    /**
     * The Sync failed with [reason], or did not start because the repository was already synchronizing ([reason]
     * null): the app [packageName] starts when the user asks for it.
     */
    data class Failed(val name: String, val reason: FailureReason?, val packageName: String) : ShortcutState

    /** The app chosen for the repository [name] could not be started (REQ-SYNC-004). */
    data class LaunchFailed(val name: String) : ShortcutState

    /** The app was started: the screen closes. */
    data object Done : ShortcutState
}

/**
 * The flow of a "Sync and open" shortcut of the repository [repoId] (REQ-SYNC-005): checks all files access,
 * synchronizes with the strategy of the repository, records the outcome as the list does and then asks to start the
 * chosen app, at once after a success, on the user's request after a failure. It shares with the list the thread of
 * the configuration ([io]) and, through [recorder], the running synchronizations.
 */
class ShortcutViewModel(
    private val repoId: String?,
    private val repository: RepoRepository,
    private val io: CoroutineDispatcher,
    private val recorder: SyncRecorder
) : ViewModel() {
    private val mutableState = MutableStateFlow<ShortcutState>(ShortcutState.Loading)
    val state: StateFlow<ShortcutState> = mutableState.asStateFlow()
    private var opening = false

    /**
     * Opens the shortcut, when the screen is shown and when it comes back from the settings, with [hasAccess] telling
     * whether the app has all files access. Once the Sync has started, nothing happens.
     */
    fun open(hasAccess: Boolean) {
        val current = mutableState.value
        if (opening || (current !is ShortcutState.Loading && current !is ShortcutState.NeedsAccess)) return
        opening = true
        viewModelScope.launch {
            try {
                val repos = withContext(io) { repository.list() }
                mutableState.value = when (val start = ShortcutPlan.start(repoId, repos, hasAccess)) {
                    ShortcutStart.Unavailable -> ShortcutState.Unavailable
                    is ShortcutStart.NeedsAccess -> ShortcutState.NeedsAccess(start.repo.name)
                    is ShortcutStart.Sync -> sync(start.repo)
                }
            } finally {
                opening = false
            }
        }
    }

    /** After a failure, the user asks to start the app anyway. */
    fun openApp() {
        val current = mutableState.value
        if (current is ShortcutState.Failed) {
            mutableState.value = ShortcutState.Launch(current.name, current.packageName)
        }
    }

    /** The requested app has been handled: started, or not ([started] false), and then the screen says so. */
    fun launchHandled(started: Boolean) {
        val current = mutableState.value as? ShortcutState.Launch ?: return
        mutableState.value = if (started) ShortcutState.Done else ShortcutState.LaunchFailed(current.name)
    }

    private suspend fun sync(repo: RepoConfig): ShortcutState {
        val packageName = requireNotNull(repo.launchPackage)
        if (!recorder.tryStart(repo.id)) return ShortcutState.Failed(repo.name, null, packageName)
        mutableState.value = ShortcutState.Syncing(repo.name)
        val result = recorder.syncAndRecord(repo).result
        val launch = LaunchAfterSync.packageToLaunch(repo, result, SyncTrigger.SHORTCUT) ?: packageName
        return when (result) {
            is GitResult.Success -> ShortcutState.Launch(repo.name, launch)
            is GitResult.Failure -> ShortcutState.Failed(repo.name, result.reason.toFailureReason(), launch)
        }
    }
}
