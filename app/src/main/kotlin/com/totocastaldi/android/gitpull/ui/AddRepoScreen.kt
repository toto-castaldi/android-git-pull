package com.totocastaldi.android.gitpull.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.totocastaldi.android.gitpull.R
import com.totocastaldi.android.gitpull.repo.PullStrategy
import com.totocastaldi.android.gitpull.repo.RepoNames
import com.totocastaldi.android.gitpull.repo.ValidationError

/**
 * Form to add a repository (REQ-REPO-002) or to edit one (REQ-REPO-003): when editing, URL and folder are
 * read only and the token and the repository can be removed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRepoScreen(form: AddRepoForm, token: TextFieldState, actions: AddRepoActions) {
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (form.editing) R.string.edit_title else R.string.add_title)) },
                navigationIcon = { TextButton(onClick = actions.onBack) { Text(stringResource(R.string.action_back)) } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextFields(form, token, actions)
            StrategyField(form, actions.onChange)
            LaunchAppField(form.launchPackage, enabled = !form.saving) {
                actions.onChange(form.copy(launchPackage = it, error = null))
            }
            form.error?.let {
                Text(
                    stringResource(it),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag(TAG_ERROR)
                )
            }
            Button(onClick = actions.onSave, enabled = !form.saving, modifier = Modifier.testTag(TAG_SAVE)) {
                Text(stringResource(R.string.action_save))
            }
            if (form.editing) {
                OutlinedButton(
                    onClick = { confirmRemove = true },
                    enabled = !form.saving,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag(TAG_REMOVE)
                ) { Text(stringResource(R.string.action_remove)) }
            }
        }
    }
    if (confirmRemove) {
        RemoveDialog(
            name = form.name.ifBlank { RepoNames.fromUrl(form.url) },
            onConfirm = {
                confirmRemove = false
                actions.onRemove()
            },
            onDismiss = { confirmRemove = false }
        )
    }
}

@Composable
private fun RemoveDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.remove_title, name)) },
        text = { Text(stringResource(R.string.remove_text)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag(TAG_CONFIRM_REMOVE)) {
                Text(stringResource(R.string.action_remove))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
private fun TextFields(form: AddRepoForm, token: TextFieldState, actions: AddRepoActions) {
    if (form.editing) {
        OutlinedTextField(
            value = form.name,
            onValueChange = { actions.onChange(form.copy(name = it, error = null)) },
            label = { Text(stringResource(R.string.field_name)) },
            supportingText = { Text(stringResource(R.string.field_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag(TAG_NAME)
        )
    }
    // URL and folder do not change after adding (REQ-REPO-003).
    OutlinedTextField(
        value = form.url,
        onValueChange = { actions.onChange(form.copy(url = it, error = null)) },
        label = { Text(stringResource(R.string.field_url)) },
        readOnly = form.editing,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().testTag(TAG_URL)
    )
    OutlinedTextField(
        value = form.branch,
        onValueChange = { actions.onChange(form.copy(branch = it, error = null)) },
        label = { Text(stringResource(R.string.field_branch)) },
        supportingText = { Text(stringResource(R.string.field_branch_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().testTag(TAG_BRANCH)
    )
    Text(stringResource(R.string.field_folder), style = MaterialTheme.typography.titleSmall)
    Text(
        form.folder ?: stringResource(R.string.folder_none),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag(TAG_FOLDER)
    )
    if (!form.editing) {
        OutlinedButton(onClick = actions.onChooseFolder, modifier = Modifier.testTag(TAG_CHOOSE_FOLDER)) {
            Text(stringResource(R.string.action_choose_folder))
        }
    }
    // Password keyboard: no autocorrection, suggestions or learning of what is typed (security.md); the
    // secure field also hides the text and blocks copying it.
    OutlinedSecureTextField(
        state = token,
        label = { Text(stringResource(R.string.field_token)) },
        supportingText = {
            Text(stringResource(if (form.hasToken) R.string.field_token_keep_hint else R.string.field_token_hint))
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().testTag(TAG_TOKEN)
    )
    if (form.editing && form.hasToken) {
        OutlinedButton(
            onClick = actions.onRemoveToken,
            enabled = !form.saving,
            modifier = Modifier.testTag(TAG_REMOVE_TOKEN)
        ) { Text(stringResource(R.string.action_remove_token)) }
    }
}

@Composable
private fun StrategyField(form: AddRepoForm, onChange: (AddRepoForm) -> Unit) {
    Text(stringResource(R.string.field_strategy), style = MaterialTheme.typography.titleSmall)
    Column(modifier = Modifier.selectableGroup()) {
        StrategyOption(form, PullStrategy.FAST_FORWARD_ONLY, R.string.strategy_fast_forward_only_hint, onChange)
        StrategyOption(form, PullStrategy.OVERWRITE, R.string.strategy_overwrite_hint, onChange)
    }
}

@Composable
private fun StrategyOption(
    form: AddRepoForm,
    strategy: PullStrategy,
    @StringRes hint: Int,
    onChange: (AddRepoForm) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .selectable(
                selected = form.strategy == strategy,
                onClick = { onChange(form.copy(strategy = strategy)) },
                role = Role.RadioButton
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = form.strategy == strategy, onClick = null)
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(stringResource(strategyLabel(strategy)), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(hint), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@StringRes
fun strategyLabel(strategy: PullStrategy): Int = when (strategy) {
    PullStrategy.FAST_FORWARD_ONLY -> R.string.strategy_fast_forward_only
    PullStrategy.OVERWRITE -> R.string.strategy_overwrite
}

@StringRes
fun validationMessage(error: ValidationError): Int = when (error) {
    ValidationError.URL_EMPTY -> R.string.error_url_empty
    ValidationError.URL_NOT_HTTPS -> R.string.error_url_not_https
    ValidationError.URL_INVALID -> R.string.error_url_invalid
    ValidationError.URL_WITH_CREDENTIALS -> R.string.error_url_with_credentials
    ValidationError.FOLDER_MISSING -> R.string.error_folder_missing
    ValidationError.FOLDER_IN_USE -> R.string.error_folder_in_use
}

const val TAG_URL = "url"
const val TAG_BRANCH = "branch"
const val TAG_FOLDER = "folder"
const val TAG_CHOOSE_FOLDER = "chooseFolder"
const val TAG_TOKEN = "token"
const val TAG_SAVE = "save"
const val TAG_ERROR = "error"
const val TAG_NAME = "name"
const val TAG_REMOVE_TOKEN = "removeToken"
const val TAG_REMOVE = "remove"
const val TAG_CONFIRM_REMOVE = "confirmRemove"
