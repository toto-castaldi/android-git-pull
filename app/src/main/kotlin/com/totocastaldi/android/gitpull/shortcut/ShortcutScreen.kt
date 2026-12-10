package com.totocastaldi.android.gitpull.shortcut

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.totocastaldi.android.gitpull.R
import com.totocastaldi.android.gitpull.ui.InstalledApps
import com.totocastaldi.android.gitpull.ui.reasonLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The essential screen of a "Sync and open" shortcut (REQ-SYNC-005): the name of the repository and a progress
 * indicator while it synchronizes; after a failure the reason and a button that opens the app; the request of all
 * files access; the messages of an unavailable shortcut and of an app that could not be opened (REQ-SYNC-004).
 */
@Composable
fun ShortcutScreen(state: ShortcutState, actions: ShortcutActions) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (state) {
                ShortcutState.Loading, ShortcutState.Done -> Unit

                is ShortcutState.Syncing -> Syncing(state.name)

                is ShortcutState.Launch -> Syncing(state.name)

                is ShortcutState.Failed -> Failed(state, actions)

                is ShortcutState.NeedsAccess -> NeedsAccess(state.name, actions)

                ShortcutState.Unavailable -> Message(stringResource(R.string.shortcut_unavailable), actions.onClose)

                is ShortcutState.LaunchFailed ->
                    Message(stringResource(R.string.shortcut_launch_failed, state.name), actions.onClose)
            }
        }
    }
}

@Composable
private fun Title(name: String) {
    Text(name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
}

@Composable
private fun Syncing(name: String) {
    Title(name)
    CircularProgressIndicator(modifier = Modifier.testTag(TAG_SHORTCUT_PROGRESS))
    Text(stringResource(R.string.sync_running), style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun Failed(state: ShortcutState.Failed, actions: ShortcutActions) {
    Title(state.name)
    val reason = state.reason
    val text = if (reason == null) {
        stringResource(R.string.shortcut_already_syncing)
    } else {
        stringResource(R.string.shortcut_sync_failed, stringResource(reasonLabel(reason)))
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag(TAG_SHORTCUT_FAILURE)
    )
    Button(onClick = actions.onOpenApp, modifier = Modifier.testTag(TAG_SHORTCUT_OPEN_APP)) {
        Text(stringResource(R.string.shortcut_open_app, appName(state.packageName)))
    }
    TextButton(onClick = actions.onClose) { Text(stringResource(R.string.action_close)) }
}

@Composable
private fun NeedsAccess(name: String, actions: ShortcutActions) {
    Title(name)
    Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.shortcut_permission_text),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag(TAG_SHORTCUT_ACCESS)
    )
    Button(onClick = actions.onOpenAccessSettings) { Text(stringResource(R.string.permission_open_settings)) }
    TextButton(onClick = actions.onClose) { Text(stringResource(R.string.action_close)) }
}

@Composable
private fun Message(text: String, onClose: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag(TAG_SHORTCUT_MESSAGE)
    )
    TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) }
}

/** The name of the app [packageName], the package name if it is not installed; read off the main thread. */
@Composable
private fun appName(packageName: String): String {
    val context = LocalContext.current
    val apps = remember(context) { InstalledApps(context) }
    val name by produceState(packageName, packageName) {
        value = withContext(Dispatchers.Default) { apps.label(packageName) } ?: packageName
    }
    return name
}

const val TAG_SHORTCUT_PROGRESS = "shortcutProgress"
const val TAG_SHORTCUT_FAILURE = "shortcutFailure"
const val TAG_SHORTCUT_OPEN_APP = "shortcutOpenApp"
const val TAG_SHORTCUT_ACCESS = "shortcutAccess"
const val TAG_SHORTCUT_MESSAGE = "shortcutMessage"
