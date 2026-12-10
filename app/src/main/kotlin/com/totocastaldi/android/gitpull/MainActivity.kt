package com.totocastaldi.android.gitpull

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.totocastaldi.android.gitpull.repo.AddResult
import com.totocastaldi.android.gitpull.repo.FolderChoice
import com.totocastaldi.android.gitpull.repo.FolderPaths
import com.totocastaldi.android.gitpull.repo.NewRepo
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoEdit
import com.totocastaldi.android.gitpull.settings.AppLanguageStore
import com.totocastaldi.android.gitpull.shortcut.rememberHomeShortcuts
import com.totocastaldi.android.gitpull.ui.AddRepoActions
import com.totocastaldi.android.gitpull.ui.AddRepoForm
import com.totocastaldi.android.gitpull.ui.AddRepoFormSaver
import com.totocastaldi.android.gitpull.ui.AddRepoScreen
import com.totocastaldi.android.gitpull.ui.EditOutcome
import com.totocastaldi.android.gitpull.ui.InstalledApps
import com.totocastaldi.android.gitpull.ui.LaunchRequest
import com.totocastaldi.android.gitpull.ui.RepoActions
import com.totocastaldi.android.gitpull.ui.RepoListActions
import com.totocastaldi.android.gitpull.ui.RepoListScreen
import com.totocastaldi.android.gitpull.ui.RepoViewModel
import com.totocastaldi.android.gitpull.ui.SaveOutcome
import com.totocastaldi.android.gitpull.ui.SettingsScreen
import com.totocastaldi.android.gitpull.ui.of
import com.totocastaldi.android.gitpull.ui.validationMessage

/** Single activity of the app: repository list, add and edit form and settings. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as GitPullApp
        setContent {
            MaterialTheme {
                val model: RepoViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { RepoViewModel(app.repository, app.syncer, io = app.io, running = app.running) }
                    }
                )
                App(model, onOpenAccessSettings = ::openAllFilesAccessSettings)
            }
        }
    }

    private fun openAllFilesAccessSettings() {
        startActivity(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", packageName, null))
        )
    }
}

@Composable
internal fun App(model: RepoViewModel, onOpenAccessSettings: () -> Unit) {
    val state by model.state.collectAsState()
    var adding by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) } // Still open after a change of language.
    val formState = rememberSaveable(stateSaver = AddRepoFormSaver) { mutableStateOf(AddRepoForm()) }
    var form by formState
    // Not saveable: the token must not end up in the saved instance state.
    val token = remember { TextFieldState() }
    var hasAccess by remember { mutableStateOf(Environment.isExternalStorageManager()) }
    var askAccess by rememberSaveable { mutableStateOf(!Environment.isExternalStorageManager()) }

    LaunchRequestedApp(state.launch, model::launchHandled)
    val onPin = rememberHomeShortcuts(state.loaded, state.repos)

    // At start and when coming back from the settings (ADR-001) or from a shortcut that recorded a Sync.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasAccess = Environment.isExternalStorageManager()
        if (hasAccess) askAccess = false
        model.refresh()
    }

    // Before adding and before saving: without the permission the user is asked to grant it.
    val requireAccess = {
        hasAccess = Environment.isExternalStorageManager()
        if (!hasAccess) askAccess = true
        hasAccess
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) form = form.withChoice(folderOf(uri))
    }

    if (adding) {
        BackHandler { adding = false }
        val host = FormHost(formState, token) { adding = false }
        val build = if (form.editing) ::editActions else ::addActions
        val actions = build(model, host, requireAccess) { folderPicker.launch(null) }
        AddRepoScreen(form, token, actions)
    } else if (settings) {
        LanguageSettings(onBack = { settings = false })
    } else {
        RepoListScreen(
            state = state,
            hasAllFilesAccess = hasAccess,
            actions = RepoListActions(
                onAdd = {
                    form = AddRepoForm()
                    token.clearText()
                    adding = true
                    requireAccess()
                },
                onOpenAccessSettings = onOpenAccessSettings,
                onSyncAll = { if (requireAccess()) model.syncAll() },
                onMessageShown = model::messageShown,
                onOpenSettings = { settings = true },
                repo = rowActions(model, requireAccess, onPin) { repo ->
                    form = AddRepoForm.of(repo)
                    token.clearText()
                    adding = true
                }
            )
        )
    }

    if (askAccess && !hasAccess) {
        AllFilesAccessDialog(onOpenAccessSettings, onClose = { askAccess = false })
    }
}

/** The settings screen with the per-app language of Android (REQ-SET-001). */
@Composable
private fun LanguageSettings(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val store = remember(context) { AppLanguageStore(context) }
    var language by remember { mutableStateOf(store.current()) }
    SettingsScreen(
        language = language,
        onLanguage = {
            language = it
            store.set(it)
        },
        onBack = onBack
    )
}

/**
 * Actions of a row: Sync, only with all files access (ADR-001), Edit and Remove (REQ-REPO-003), "Add to Home screen"
 * (REQ-SYNC-005).
 */
private fun rowActions(
    model: RepoViewModel,
    requireAccess: () -> Boolean,
    onPin: (RepoConfig) -> Unit,
    onEdit: (RepoConfig) -> Unit
) = RepoActions(
    onSync = { repo -> if (requireAccess()) model.sync(repo.id) },
    onEdit = onEdit,
    onRemove = { repo -> model.remove(repo.id) },
    onPin = onPin
)

/** Starts the app requested after a successful Sync of a row (REQ-SYNC-004) and tells whether it started. */
@Composable
private fun LaunchRequestedApp(launch: LaunchRequest?, onHandled: (Boolean) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(launch) {
        if (launch != null) onHandled(InstalledApps(context).start(launch.packageName))
    }
}

/** State shared by the add and edit form: the form, the token kept only in memory and how to close it. */
private class FormHost(val form: MutableState<AddRepoForm>, val token: TextFieldState, val onClose: () -> Unit)

/** Actions of the add form (REQ-REPO-002): the repository is saved only with all files access. */
private fun addActions(
    model: RepoViewModel,
    host: FormHost,
    requireAccess: () -> Boolean,
    onChooseFolder: () -> Unit
): AddRepoActions = with(host) {
    AddRepoActions(
        onChange = { form.value = it },
        onChooseFolder = onChooseFolder,
        onSave = {
            if (requireAccess()) {
                val saving = form.value.copy(saving = true, error = null)
                form.value = saving
                val new = NewRepo(
                    saving.url,
                    saving.branch,
                    saving.folder,
                    token.text.toString(),
                    saving.strategy,
                    saving.launchPackage
                )
                model.add(new) {
                    form.value = form.value.after(it)
                    if (it is SaveOutcome.Done && it.result is AddResult.Added) {
                        token.clearText()
                        onClose()
                    }
                }
            }
        },
        onBack = onClose
    )
}

/**
 * Actions of the edit form: choose another folder, save and remove the token (REQ-REPO-003). A new folder is saved
 * only with all files access, needed to check whether it already holds the working copy.
 */
private fun editActions(
    model: RepoViewModel,
    host: FormHost,
    requireAccess: () -> Boolean,
    onChooseFolder: () -> Unit
): AddRepoActions = with(host) {
    val id = requireNotNull(form.value.editingId)
    val update = { change: (AddRepoForm) -> AddRepoForm -> form.value = change(form.value) }
    AddRepoActions(
        onChange = { form.value = it },
        onChooseFolder = onChooseFolder,
        onSave = save@{
            val edited = form.value
            val savedFolder = model.state.value.repos.firstOrNull { it.id == id }?.folder
            if (edited.folder != savedFolder && !requireAccess()) return@save
            update { it.copy(saving = true, error = null) }
            val edit = RepoEdit(
                edited.name,
                edited.branch,
                token.text.toString(),
                edited.strategy,
                edited.launchPackage,
                edited.folder
            )
            model.update(id, edit) { outcome ->
                when (outcome) {
                    EditOutcome.Saved -> {
                        token.clearText()
                        onClose()
                    }

                    is EditOutcome.Rejected ->
                        update { it.copy(saving = false, error = validationMessage(outcome.error)) }

                    EditOutcome.Failed -> update { it.copy(saving = false, error = R.string.error_save_failed) }
                }
            }
        },
        onBack = onClose,
        onRemoveToken = {
            update { it.copy(saving = true, error = null) }
            model.removeToken(id) { removed ->
                update {
                    if (removed) {
                        it.copy(saving = false, hasToken = false)
                    } else {
                        it.copy(saving = false, error = R.string.error_remove_token_failed)
                    }
                }
            }
        }
    )
}

@Composable
private fun AllFilesAccessDialog(onOpenSettings: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.permission_title)) },
        text = { Text(stringResource(R.string.permission_text)) },
        confirmButton = {
            TextButton(onClick = {
                onClose()
                onOpenSettings()
            }) { Text(stringResource(R.string.permission_open_settings)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.permission_later)) } },
        modifier = Modifier.testTag(TAG_ACCESS_DIALOG)
    )
}

private fun folderOf(tree: Uri): FolderChoice = FolderPaths.fromTree(
    authority = tree.authority,
    treeDocumentId = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull(),
    externalRoot = Environment.getExternalStorageDirectory().path
)

/** The form after a save: empty once the repository is added, with the reason otherwise. */
private fun AddRepoForm.after(outcome: SaveOutcome): AddRepoForm = when (outcome) {
    is SaveOutcome.Done -> when (val result = outcome.result) {
        is AddResult.Added -> AddRepoForm()
        is AddResult.Rejected -> copy(saving = false, error = validationMessage(result.error))
    }

    SaveOutcome.Failed -> copy(saving = false, error = R.string.error_save_failed)
}

private fun AddRepoForm.withChoice(choice: FolderChoice): AddRepoForm = when (choice) {
    is FolderChoice.Path -> copy(folder = choice.path, error = null)
    FolderChoice.NotPrimaryStorage -> copy(error = R.string.error_folder_not_primary)
    FolderChoice.AppPrivateFolder -> copy(error = R.string.error_folder_app_private)
}

const val TAG_ACCESS_DIALOG = "accessDialog"
