package com.totocastaldi.android.gitpull.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.totocastaldi.android.gitpull.R
import com.totocastaldi.android.gitpull.repo.LaunchableApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An app of the choice with its icon, null if it has none. */
private class AppEntry(val app: LaunchableApp, val icon: ImageBitmap?)

/**
 * The app to start after a successful sync (REQ-SYNC-004): its icon and name, or "None", and a button that opens
 * the choice among the apps that can be opened from the launcher, sorted by name, with "None" to remove it.
 */
@Composable
fun LaunchAppField(selected: String?, enabled: Boolean, onSelect: (String?) -> Unit) {
    val context = LocalContext.current
    val apps = remember(context) { InstalledApps(context) }
    val iconSize = with(LocalDensity.current) { ICON_SIZE.roundToPx() }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val current by produceState<AppEntry?>(null, selected) {
        value = selected?.let { pkg ->
            withContext(Dispatchers.IO) {
                // An app no longer installed is shown with its package name.
                AppEntry(
                    LaunchableApp(pkg, apps.label(pkg) ?: pkg),
                    apps.icon(pkg)?.toBitmap(iconSize, iconSize)?.asImageBitmap()
                )
            }
        }
    }
    Text(stringResource(R.string.field_launch_app), style = MaterialTheme.typography.titleSmall)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        current?.let { AppIcon(it.icon) }
        Text(
            current?.app?.label ?: if (selected == null) stringResource(R.string.launch_app_none) else selected,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag(TAG_LAUNCH_APP)
        )
    }
    Text(stringResource(R.string.field_launch_app_hint), style = MaterialTheme.typography.bodySmall)
    OutlinedButton(
        onClick = { choosing = true },
        enabled = enabled,
        modifier = Modifier.testTag(TAG_CHOOSE_LAUNCH_APP)
    ) { Text(stringResource(R.string.action_choose_launch_app)) }
    if (choosing) {
        LaunchAppDialog(
            apps = apps,
            iconSize = iconSize,
            selected = selected,
            onSelect = {
                choosing = false
                onSelect(it)
            },
            onDismiss = { choosing = false }
        )
    }
}

@Composable
private fun LaunchAppDialog(
    apps: InstalledApps,
    iconSize: Int,
    selected: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val entries by produceState<List<AppEntry>?>(null) {
        value = withContext(Dispatchers.IO) {
            apps.launchable().map {
                AppEntry(it, apps.icon(it.packageName)?.toBitmap(iconSize, iconSize)?.asImageBitmap())
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.launch_app_title)) },
        text = {
            val list = entries
            if (list == null) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(
                        max = DIALOG_LIST_HEIGHT
                    ).selectableGroup().testTag(TAG_LAUNCH_APP_LIST)
                ) {
                    item {
                        AppOption(
                            null,
                            stringResource(R.string.launch_app_none),
                            selected == null,
                            TAG_LAUNCH_APP_NONE
                        ) {
                            onSelect(null)
                        }
                    }
                    items(list, key = { it.app.packageName }) { entry ->
                        AppOption(
                            entry.icon,
                            entry.app.label,
                            entry.app.packageName == selected,
                            TAG_LAUNCH_APP_OPTION + entry.app.packageName
                        ) { onSelect(entry.app.packageName) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        modifier = Modifier.testTag(TAG_LAUNCH_APP_DIALOG)
    )
}

@Composable
private fun AppOption(icon: ImageBitmap?, label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RadioButton(selected = selected, onClick = null)
        AppIcon(icon)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun AppIcon(icon: ImageBitmap?) {
    if (icon != null) {
        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(ICON_SIZE))
    } else {
        Spacer(modifier = Modifier.size(ICON_SIZE))
    }
}

private val ICON_SIZE = 32.dp
private val DIALOG_LIST_HEIGHT = 400.dp

const val TAG_LAUNCH_APP = "launchApp"
const val TAG_CHOOSE_LAUNCH_APP = "chooseLaunchApp"
const val TAG_LAUNCH_APP_DIALOG = "launchAppDialog"
const val TAG_LAUNCH_APP_LIST = "launchAppList"
const val TAG_LAUNCH_APP_NONE = "launchAppNone"
const val TAG_LAUNCH_APP_OPTION = "launchAppOption:"
