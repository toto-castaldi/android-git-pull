package com.totocastaldi.android.gitpull.shortcut

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.totocastaldi.android.gitpull.GitPullApp
import com.totocastaldi.android.gitpull.repo.SyncRecorder
import com.totocastaldi.android.gitpull.ui.InstalledApps

/** What the shortcut screen does on the user's actions. */
class ShortcutActions(val onOpenApp: () -> Unit, val onOpenAccessSettings: () -> Unit, val onClose: () -> Unit)

/**
 * The screen opened by a "Sync and open" shortcut (REQ-SYNC-005): it synchronizes the repository named by the
 * intent and starts its app, without showing the list. It runs in its own task, left out of the recent apps, so that
 * it closes when the app starts; the launcher of Git Pull keeps opening the list.
 */
class ShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as GitPullApp
        val repoId = intent.getStringExtra(EXTRA_REPO_ID)
        val apps = InstalledApps(this)
        setContent {
            MaterialTheme {
                val model: ShortcutViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            val recorder = SyncRecorder(app.repository, app.syncer, app.io, app.running)
                            ShortcutViewModel(repoId, app.repository, app.io, recorder)
                        }
                    }
                )
                val state by model.state.collectAsState()
                // At start and when coming back from the settings of all files access (ADR-001).
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.open(Environment.isExternalStorageManager()) }
                LaunchedEffect(state) {
                    when (val current = state) {
                        is ShortcutState.Launch -> model.launchHandled(apps.start(current.packageName))
                        ShortcutState.Done -> finish()
                        else -> Unit
                    }
                }
                ShortcutScreen(
                    state = state,
                    actions = ShortcutActions(
                        onOpenApp = model::openApp,
                        onOpenAccessSettings = ::openAllFilesAccessSettings,
                        onClose = ::finish
                    )
                )
            }
        }
    }

    private fun openAllFilesAccessSettings() {
        startActivity(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", packageName, null))
        )
    }

    companion object {
        /** The id of the repository of the shortcut, the only data its intent carries. */
        const val EXTRA_REPO_ID = "repoId"
    }
}
