package com.totocastaldi.android.gitpull.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.totocastaldi.android.gitpull.R
import com.totocastaldi.android.gitpull.repo.FailureReason
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.SyncResult
import java.text.DateFormat
import java.util.Date

/**
 * List of the configured repositories (REQ-REPO-001); a tap on one opens its edit form (REQ-REPO-003), its
 * Sync button starts its operation (REQ-SYNC-001), shown as running until its outcome is recorded. "Update all"
 * in the top bar synchronizes every repository (REQ-SYNC-003): while it runs the actions of the rows and the add
 * button are disabled, and at the end a snackbar counts the successes and the failures. A snackbar also tells when
 * the app chosen for a repository could not be started after its Sync (REQ-SYNC-004).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoListScreen(state: RepoListState, hasAllFilesAccess: Boolean, actions: RepoListActions) {
    val snackbar = remember { SnackbarHostState() }
    Messages(state, snackbar, actions.onMessageShown)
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
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar, modifier = Modifier.testTag(TAG_SNACKBAR)) },
        floatingActionButton = { AddButton(enabled = !state.updatingAll, onAdd = actions.onAdd) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag(TAG_LIST),
            // Room below the last row for the floating button, so that it never covers a Sync button.
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = LIST_BOTTOM_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!hasAllFilesAccess) {
                item { AllFilesAccessCard(actions.onOpenAccessSettings) }
            }
            if (state.loaded && state.repos.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.list_empty), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            items(state.repos, key = { it.id }) { repo ->
                RepoCard(
                    repo = repo,
                    status = RowStatus(
                        syncing = repo.id in state.syncing,
                        waiting = repo.id in state.waiting,
                        enabled = !state.updatingAll
                    ),
                    onClick = { actions.onEdit(repo) },
                    onSync = { actions.onSync(repo) }
                )
            }
        }
    }
}

/** What the list does on the user's actions. */
class RepoListActions(
    val onAdd: () -> Unit,
    val onEdit: (RepoConfig) -> Unit,
    val onOpenAccessSettings: () -> Unit,
    val onSync: (RepoConfig) -> Unit,
    val onSyncAll: () -> Unit,
    val onMessageShown: (ShownMessage) -> Unit
)

/** The snackbars of the list: the summary of "Update all" and the app that could not be started after a Sync. */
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
}

/** What a row shows: its operation running or waiting for "Update all", and whether its actions are enabled. */
private data class RowStatus(val syncing: Boolean, val waiting: Boolean, val enabled: Boolean)

/** The add button; a floating button has no disabled state, so it is drawn and announced as disabled here. */
@Composable
private fun AddButton(enabled: Boolean, onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ExtendedFloatingActionButton(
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
        Text(stringResource(R.string.action_add_repo))
    }
}

@Composable
private fun AllFilesAccessCard(onOpenAccessSettings: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth().testTag(TAG_ACCESS_CARD)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.permission_text), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onOpenAccessSettings) { Text(stringResource(R.string.permission_open_settings)) }
        }
    }
}

@Composable
private fun RepoCard(repo: RepoConfig, status: RowStatus, onClick: () -> Unit, onSync: () -> Unit) {
    Card(onClick = onClick, enabled = status.enabled, modifier = Modifier.fillMaxWidth().testTag(TAG_REPO)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
            SyncRow(status = status, onSync = onSync)
        }
    }
}

@Composable
private fun SyncRow(status: RowStatus, onSync: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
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
        FilledTonalButton(
            onClick = onSync,
            enabled = status.enabled && !status.syncing,
            modifier = Modifier.testTag(TAG_SYNC)
        ) { Text(stringResource(R.string.action_sync)) }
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

private fun reasonLabel(reason: FailureReason): Int = when (reason) {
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
const val TAG_SYNC = "sync"
const val TAG_SYNC_PROGRESS = "syncProgress"
const val TAG_SYNC_WAITING = "syncWaiting"
const val TAG_SYNC_ALL = "syncAll"
const val TAG_SNACKBAR = "snackbar"

private const val DISABLED_ALPHA = 0.38f

/** Height of the extended floating button (56 dp) plus its margin (16 dp) and the 16 dp of the list. */
private val LIST_BOTTOM_PADDING = 88.dp
