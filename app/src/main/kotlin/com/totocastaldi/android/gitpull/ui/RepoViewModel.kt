package com.totocastaldi.android.gitpull.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.totocastaldi.android.gitpull.repo.AddResult
import com.totocastaldi.android.gitpull.repo.NewRepo
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoEdit
import com.totocastaldi.android.gitpull.repo.RepoRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** State of the repository list. */
data class RepoListState(val loaded: Boolean = false, val repos: List<RepoConfig> = emptyList())

/** Outcome of a save request, as the add form shows it. */
sealed interface SaveOutcome {
    data class Done(val result: AddResult) : SaveOutcome

    data object Failed : SaveOutcome
}

/** Repository list, add, edit and remove flows; the repository is used from a single background thread. */
class RepoViewModel(
    private val repository: RepoRepository,
    private val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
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
