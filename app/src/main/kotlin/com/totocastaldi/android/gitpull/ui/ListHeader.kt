package com.totocastaldi.android.gitpull.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.totocastaldi.android.gitpull.R

/**
 * What comes before the rows: the request for all files access if it is missing, the empty list message, or a short
 * note, once, on how to reach the actions of the rows.
 */
internal fun LazyListScope.header(state: RepoListState, hasAllFilesAccess: Boolean, onOpenAccessSettings: () -> Unit) {
    if (!hasAllFilesAccess) {
        item { AllFilesAccessCard(onOpenAccessSettings) }
    }
    if (state.loaded && state.repos.isEmpty()) {
        item {
            Box(modifier = Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.list_empty), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    if (state.repos.isNotEmpty()) {
        item(key = HINT_KEY) {
            Text(
                stringResource(R.string.list_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().testTag(TAG_HINT)
            )
        }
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

const val TAG_HINT = "hint"

private const val HINT_KEY = "hint"
