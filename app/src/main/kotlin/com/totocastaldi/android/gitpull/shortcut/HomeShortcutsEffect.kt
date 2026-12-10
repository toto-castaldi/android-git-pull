package com.totocastaldi.android.gitpull.shortcut

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.totocastaldi.android.gitpull.repo.RepoConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Keeps the pinned "Sync and open" shortcuts in step with the [repos] of the list after every change, once they are
 * [loaded] (REQ-SYNC-005), and returns the action that asks the launcher to pin the shortcut of a repository. Icons
 * are built off the main thread; a failure of the launcher service leaves the shortcuts as they are.
 */
@Composable
fun rememberHomeShortcuts(loaded: Boolean, repos: List<RepoConfig>): (RepoConfig) -> Unit {
    val context = LocalContext.current
    val shortcuts = remember(context) { HomeShortcuts(context) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(loaded, repos) {
        if (loaded) withContext(Dispatchers.Default) { runCatching { shortcuts.reconcile(repos) } }
    }
    return remember(shortcuts, scope) {
        { repo -> scope.launch(Dispatchers.Default) { runCatching { shortcuts.requestPin(repo) } } }
    }
}
