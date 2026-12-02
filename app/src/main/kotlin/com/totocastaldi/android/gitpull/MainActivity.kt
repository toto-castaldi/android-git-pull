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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.totocastaldi.android.gitpull.ui.AddRepoActions
import com.totocastaldi.android.gitpull.ui.AddRepoForm
import com.totocastaldi.android.gitpull.ui.AddRepoFormSaver
import com.totocastaldi.android.gitpull.ui.AddRepoScreen
import com.totocastaldi.android.gitpull.ui.RepoListScreen
import com.totocastaldi.android.gitpull.ui.RepoViewModel
import com.totocastaldi.android.gitpull.ui.SaveOutcome
import com.totocastaldi.android.gitpull.ui.validationMessage

/** Single activity of the app: repository list and add form. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as GitPullApp).repository
        setContent {
            MaterialTheme {
                val model: RepoViewModel =
                    viewModel(factory = viewModelFactory { initializer { RepoViewModel(repository) } })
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
    var form by rememberSaveable(stateSaver = AddRepoFormSaver) { mutableStateOf(AddRepoForm()) }
    // Not saveable: the token must not end up in the saved instance state.
    val token = remember { TextFieldState() }
    var hasAccess by remember { mutableStateOf(Environment.isExternalStorageManager()) }
    var askAccess by rememberSaveable { mutableStateOf(!Environment.isExternalStorageManager()) }

    // At start and when coming back from the settings (ADR-001).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasAccess = Environment.isExternalStorageManager()
        if (hasAccess) askAccess = false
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
        val actions = AddRepoActions(
            onChange = { form = it },
            onChooseFolder = { folderPicker.launch(null) },
            onSave = {
                if (requireAccess()) {
                    form = form.copy(saving = true, error = null)
                    model.add(NewRepo(form.url, form.branch, form.folder, token.text.toString(), form.strategy)) {
                        form = form.after(it)
                        adding = !(it is SaveOutcome.Done && it.result is AddResult.Added)
                        if (!adding) token.clearText()
                    }
                }
            },
            onBack = { adding = false }
        )
        AddRepoScreen(form, token, actions)
    } else {
        RepoListScreen(
            state = state,
            hasAllFilesAccess = hasAccess,
            onAdd = {
                form = AddRepoForm()
                token.clearText()
                adding = true
                requireAccess()
            },
            onOpenAccessSettings = onOpenAccessSettings
        )
    }

    if (askAccess && !hasAccess) {
        AllFilesAccessDialog(onOpenAccessSettings, onClose = { askAccess = false })
    }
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
