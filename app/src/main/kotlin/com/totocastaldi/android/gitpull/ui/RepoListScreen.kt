package com.totocastaldi.android.gitpull.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.totocastaldi.android.gitpull.R
import com.totocastaldi.android.gitpull.repo.FailureReason
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RowApp
import com.totocastaldi.android.gitpull.repo.SyncResult
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * List of the configured repositories (REQ-REPO-001); a tap on a row starts its Sync (REQ-SYNC-001, REQ-SYNC-002),
 * shown as running until its outcome is recorded. Swiping a row to the left shows its Edit and Remove icons
 * (REQ-REPO-003), on one row at a time: while they are shown, a tap on a row or on the list only hides them. A
 * short note above the rows tells how to reach these actions. "Update all" in the top bar synchronizes every
 * repository (REQ-SYNC-003): while it runs the actions of the rows and the add button are disabled, and at the end a
 * snackbar counts the successes and the failures. Snackbars also tell
 * when the app chosen for a repository could not be started after its Sync (REQ-SYNC-004) and when a repository
 * could not be removed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoListScreen(state: RepoListState, hasAllFilesAccess: Boolean, actions: RepoListActions) {
    val snackbar = remember { SnackbarHostState() }
    Messages(state, snackbar, actions.onMessageShown)
    val selection = RowSelection(
        open = rememberSaveable { mutableStateOf(null) },
        removing = rememberSaveable { mutableStateOf(null) }
    )
    val listState = rememberLazyListState()
    LaunchedEffect(listState.isScrollInProgress, state.updatingAll) {
        if (listState.isScrollInProgress || state.updatingAll) selection.open = null
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    TextButton(
                        onClick = actions.onSyncAll,
                        enabled = !state.updatingAll && state.syncing.isEmpty() && state.repos.isNotEmpty(),
                        modifier = Modifier.testTag(TAG_SYNC_ALL)
                    ) { Text(stringResource(R.string.action_sync_all)) }
                    OverflowMenu(actions.onOpenSettings)
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar, modifier = Modifier.testTag(TAG_SNACKBAR)) },
        floatingActionButton = { AddButton(enabled = !state.updatingAll, onAdd = actions.onAdd) }
    ) { padding ->
        LazyColumn(
            state = listState,
            // A tap outside the rows hides the icons of the open row.
            modifier = Modifier.fillMaxSize().padding(padding).testTag(TAG_LIST)
                .pointerInput(Unit) { detectTapGestures { selection.open = null } },
            // Room below the last row for the floating button, so that it never covers the last row.
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = LIST_BOTTOM_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            header(state, hasAllFilesAccess, actions.onOpenAccessSettings)
            items(state.repos, key = { it.id }) { repo -> RepoItem(repo, state, selection, actions.repo) }
        }
    }
    state.repos.firstOrNull { it.id == selection.removing }?.let { repo ->
        RemoveDialog(
            name = repo.name,
            onConfirm = {
                selection.removing = null
                actions.repo.onRemove(repo)
            },
            onDismiss = { selection.removing = null }
        )
    }
}

/** The row whose Edit and Remove icons are shown, and the repository whose removal waits for confirmation. */
private class RowSelection(open: MutableState<String?>, removing: MutableState<String?>) {
    var open by open
    var removing by removing
}

/** A row of the list: a tap starts its Sync, a swipe to the left shows its Edit and Remove icons. */
@Composable
private fun RepoItem(repo: RepoConfig, state: RepoListState, selection: RowSelection, actions: RepoActions) {
    val status = RowStatus(
        syncing = repo.id in state.syncing,
        waiting = repo.id in state.waiting,
        enabled = !state.updatingAll
    )
    SwipeableRow(
        open = selection.open == repo.id,
        enabled = status.enabled,
        onOpenChange = { open ->
            if (open) {
                selection.open = repo.id
            } else if (selection.open == repo.id) {
                selection.open = null
            }
        },
        actions = RowActions(
            onEdit = {
                selection.open = null
                actions.onEdit(repo)
            },
            onRemove = {
                selection.open = null
                selection.removing = repo.id
            },
            onPin = if (repo.launchPackage != null) {
                {
                    selection.open = null
                    actions.onPin(repo)
                }
            } else {
                null
            }
        )
    ) {
        RepoCard(repo = repo, status = status) {
            // With the icons of a row shown, a tap only hides them.
            if (selection.open != null) {
                selection.open = null
            } else if (!status.syncing) {
                actions.onSync(repo)
            }
        }
    }
}

/** What the list does on the user's actions; [repo] holds the actions of a row. */
class RepoListActions(
    val onAdd: () -> Unit,
    val onOpenAccessSettings: () -> Unit,
    val onSyncAll: () -> Unit,
    val onMessageShown: (ShownMessage) -> Unit,
    val repo: RepoActions,
    val onOpenSettings: () -> Unit = {}
)

/**
 * The actions of a row: Sync on a tap, Edit and Remove from the icons shown by a swipe (REQ-REPO-003), and "Add to
 * Home screen" for a repository with an app (REQ-SYNC-005).
 */
class RepoActions(
    val onSync: (RepoConfig) -> Unit,
    val onEdit: (RepoConfig) -> Unit,
    val onRemove: (RepoConfig) -> Unit,
    val onPin: (RepoConfig) -> Unit = {}
)

/**
 * The snackbars of the list: the summary of "Update all", the app that could not be started after a Sync and the
 * repository that could not be removed.
 */
@Composable
private fun Messages(state: RepoListState, snackbar: SnackbarHostState, onShown: (ShownMessage) -> Unit) {
    val resources = LocalResources.current
    val summary = state.summary
    LaunchedEffect(summary) {
        if (summary != null) {
            snackbar.showSnackbar(resources.getString(R.string.update_all_summary, summary.succeeded, summary.failed))
            onShown(ShownMessage.UPDATE_ALL_SUMMARY)
        }
    }
    val launchFailed = state.launchFailed
    LaunchedEffect(launchFailed) {
        if (launchFailed != null) {
            snackbar.showSnackbar(resources.getString(R.string.launch_app_failed, launchFailed))
            onShown(ShownMessage.LAUNCH_FAILED)
        }
    }
    val removeFailed = state.removeFailed
    LaunchedEffect(removeFailed) {
        if (removeFailed != null) {
            snackbar.showSnackbar(resources.getString(R.string.error_remove_failed, removeFailed))
            onShown(ShownMessage.REMOVE_FAILED)
        }
    }
}

/** What a row shows: its operation running or waiting for "Update all", and whether its actions are enabled. */
private data class RowStatus(val syncing: Boolean, val waiting: Boolean, val enabled: Boolean)

/**
 * The add button, showing only the "+" icon with its accessibility description; a floating button has no disabled
 * state, so it is drawn and announced as disabled here.
 */
@Composable
private fun AddButton(enabled: Boolean, onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FloatingActionButton(
        onClick = { if (enabled) onAdd() },
        containerColor = if (enabled) colors.primaryContainer else colors.surfaceContainerHighest,
        contentColor = if (enabled) colors.onPrimaryContainer else colors.onSurface.copy(alpha = DISABLED_ALPHA),
        elevation = if (enabled) {
            FloatingActionButtonDefaults.elevation()
        } else {
            FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)
        },
        modifier = Modifier.testTag(TAG_ADD).semantics { if (!enabled) disabled() }
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.action_add_repo))
    }
}

@Composable
private fun RepoCard(repo: RepoConfig, status: RowStatus, onClick: () -> Unit) {
    val syncLabel = stringResource(R.string.action_sync)
    Card(
        onClick = onClick,
        enabled = status.enabled,
        modifier = Modifier.fillMaxWidth().testTag(TAG_REPO).semantics { onClick(label = syncLabel, action = null) }
    ) {
        // The app icon at the end of the row (Material 3 trailing element): the texts keep their place, and a row
        // without an app keeps the layout it had.
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            RepoTexts(repo, status, Modifier.weight(1f))
            RowAppIcon(repo)
        }
    }
}

/** Name, URL, folder, branch, strategy, token and outcome of the repository, with its running operation. */
@Composable
private fun RepoTexts(repo: RepoConfig, status: RowStatus, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(repo.name, style = MaterialTheme.typography.titleMedium)
        Text(repo.url, style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.repo_folder, repo.folder), style = MaterialTheme.typography.bodySmall)
        val branch = repo.branch
        Text(
            if (branch ==
                null
            ) {
                stringResource(R.string.repo_branch_default)
            } else {
                stringResource(R.string.repo_branch, branch)
            },
            style = MaterialTheme.typography.bodySmall
        )
        Text(stringResource(strategyLabel(repo.strategy)), style = MaterialTheme.typography.bodySmall)
        if (repo.hasToken) {
            Text(stringResource(R.string.repo_token_saved), style = MaterialTheme.typography.bodySmall)
        }
        Text(syncText(repo.lastSync), style = MaterialTheme.typography.labelLarge)
        SyncStatus(status)
    }
}

/** The operation of the row, running or waiting for "Update all"; nothing otherwise. */
@Composable
private fun SyncStatus(status: RowStatus) {
    if (!status.syncing && !status.waiting) return
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (status.syncing) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp).testTag(TAG_SYNC_PROGRESS), strokeWidth = 2.dp)
            Text(stringResource(R.string.sync_running), style = MaterialTheme.typography.bodyMedium)
        } else if (status.waiting) {
            Text(
                stringResource(R.string.sync_waiting),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag(TAG_SYNC_WAITING)
            )
        }
    }
}

@Composable
private fun syncText(result: SyncResult): String = when (result) {
    SyncResult.Never -> stringResource(R.string.sync_never)

    is SyncResult.Success -> stringResource(
        if (result.upToDate) R.string.sync_success_up_to_date else R.string.sync_success,
        formatTime(result.time)
    )

    is SyncResult.Failure -> stringResource(
        R.string.sync_failure,
        formatTime(result.time),
        stringResource(reasonLabel(result.reason))
    )
}

private fun formatTime(time: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time))

internal fun reasonLabel(reason: FailureReason): Int = when (reason) {
    FailureReason.NETWORK -> R.string.reason_network
    FailureReason.AUTHENTICATION -> R.string.reason_authentication
    FailureReason.REMOTE_OR_BRANCH_NOT_FOUND -> R.string.reason_remote_or_branch_not_found
    FailureReason.LOCAL_CHANGES -> R.string.reason_local_changes
    FailureReason.DIVERGED -> R.string.reason_diverged
    FailureReason.WRONG_BRANCH -> R.string.reason_wrong_branch
    FailureReason.STORAGE -> R.string.reason_storage
    FailureReason.OTHER -> R.string.reason_other
}

const val TAG_ADD = "add"
const val TAG_LIST = "repoList"
const val TAG_REPO = "repo"
const val TAG_ACCESS_CARD = "accessCard"
const val TAG_SYNC_PROGRESS = "syncProgress"
const val TAG_SYNC_WAITING = "syncWaiting"
const val TAG_SYNC_ALL = "syncAll"
const val TAG_SNACKBAR = "snackbar"

private const val DISABLED_ALPHA = 0.38f

/** Height of the extended floating button (56 dp) plus its margin (16 dp) and the 16 dp of the list. */
private val LIST_BOTTOM_PADDING = 88.dp
