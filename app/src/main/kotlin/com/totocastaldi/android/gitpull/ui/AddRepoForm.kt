package com.totocastaldi.android.gitpull.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.saveable.mapSaver
import com.totocastaldi.android.gitpull.repo.PullStrategy

/** Content of the add form except the token, which has its own field state kept only in memory. */
data class AddRepoForm(
    val url: String = "",
    val branch: String = "",
    val folder: String? = null,
    val strategy: PullStrategy = PullStrategy.FAST_FORWARD_ONLY,
    @param:StringRes val error: Int? = null,
    val saving: Boolean = false
)

/** What the user can do in the add form. */
class AddRepoActions(
    val onChange: (AddRepoForm) -> Unit,
    val onChooseFolder: () -> Unit,
    val onSave: () -> Unit,
    val onBack: () -> Unit
)

/** Saves the form, which holds no token, across configuration changes. */
val AddRepoFormSaver = mapSaver(
    save = { form: AddRepoForm ->
        mapOf(
            "url" to form.url,
            "branch" to form.branch,
            "folder" to form.folder,
            "strategy" to form.strategy.name,
            "error" to form.error
        )
    },
    restore = {
        AddRepoForm(
            url = it["url"] as String,
            branch = it["branch"] as String,
            folder = it["folder"] as String?,
            strategy = PullStrategy.valueOf(it["strategy"] as String),
            error = it["error"] as Int?
        )
    }
)
