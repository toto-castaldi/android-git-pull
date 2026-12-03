package com.totocastaldi.android.gitpull.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.saveable.mapSaver
import com.totocastaldi.android.gitpull.repo.PullStrategy
import com.totocastaldi.android.gitpull.repo.RepoConfig

/**
 * Content of the add and edit form except the token, which has its own field state kept only in memory.
 * [editingId] is the repository being edited, null when adding; [hasToken] tells whether it has a saved token.
 */
data class AddRepoForm(
    val editingId: String? = null,
    val name: String = "",
    val hasToken: Boolean = false,
    val url: String = "",
    val branch: String = "",
    val folder: String? = null,
    val strategy: PullStrategy = PullStrategy.FAST_FORWARD_ONLY,
    val launchPackage: String? = null,
    @param:StringRes val error: Int? = null,
    val saving: Boolean = false
) {
    val editing: Boolean get() = editingId != null

    companion object
}

/** What the user can do in the form; the last two only when editing. */
class AddRepoActions(
    val onChange: (AddRepoForm) -> Unit,
    val onChooseFolder: () -> Unit,
    val onSave: () -> Unit,
    val onBack: () -> Unit,
    val onRemoveToken: () -> Unit = {},
    val onRemove: () -> Unit = {}
)

/** The edit form of [repo], with the name shown in the list. */
fun AddRepoForm.Companion.of(repo: RepoConfig) = AddRepoForm(
    editingId = repo.id,
    name = repo.name,
    hasToken = repo.hasToken,
    url = repo.url,
    branch = repo.branch.orEmpty(),
    folder = repo.folder,
    strategy = repo.strategy,
    launchPackage = repo.launchPackage
)

/** Saves the form, which holds no token, across configuration changes. */
val AddRepoFormSaver = mapSaver(
    save = { form: AddRepoForm ->
        mapOf(
            "editingId" to form.editingId,
            "name" to form.name,
            "hasToken" to form.hasToken,
            "url" to form.url,
            "branch" to form.branch,
            "folder" to form.folder,
            "strategy" to form.strategy.name,
            "launchPackage" to form.launchPackage,
            "error" to form.error
        )
    },
    restore = {
        AddRepoForm(
            editingId = it["editingId"] as String?,
            name = it["name"] as String,
            hasToken = it["hasToken"] as Boolean,
            url = it["url"] as String,
            branch = it["branch"] as String,
            folder = it["folder"] as String?,
            strategy = PullStrategy.valueOf(it["strategy"] as String),
            launchPackage = it["launchPackage"] as String?,
            error = it["error"] as Int?
        )
    }
)
