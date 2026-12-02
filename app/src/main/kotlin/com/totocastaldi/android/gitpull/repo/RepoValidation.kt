package com.totocastaldi.android.gitpull.repo

import java.net.URI

/** Why a new repository is refused; each value has its own message in the string resources. */
enum class ValidationError {
    URL_EMPTY,
    URL_NOT_HTTPS,
    URL_INVALID,
    URL_WITH_CREDENTIALS,
    FOLDER_MISSING,
    FOLDER_IN_USE
}

/** Rules of a new repository (REQ-REPO-002, docs/design/data-model.md). */
object RepoValidation {
    /** The first rule broken by [url] and [folder] against the [existing] repositories, or null. */
    fun validate(url: String, folder: String?, existing: List<RepoConfig>): ValidationError? =
        validateUrl(url) ?: validateFolder(folder, existing)

    fun validateUrl(url: String): ValidationError? {
        val trimmed = url.trim()
        val uri = runCatching { URI(trimmed) }.getOrNull()
        return when {
            trimmed.isEmpty() -> ValidationError.URL_EMPTY

            !trimmed.startsWith("https://", ignoreCase = true) -> ValidationError.URL_NOT_HTTPS

            uri == null || uri.host.isNullOrEmpty() -> ValidationError.URL_INVALID

            // Credentials in the URL would end up in .git/config and in logs: the token has its own field.
            uri.rawUserInfo != null -> ValidationError.URL_WITH_CREDENTIALS

            else -> null
        }
    }

    fun validateFolder(folder: String?, existing: List<RepoConfig>): ValidationError? {
        if (folder.isNullOrBlank()) return ValidationError.FOLDER_MISSING
        return if (existing.any { overlaps(it.folder, folder) }) ValidationError.FOLDER_IN_USE else null
    }

    /** True if the two folders are the same, or one contains the other. */
    fun overlaps(a: String, b: String): Boolean {
        val first = normalize(a)
        val second = normalize(b)
        return first == second || first.startsWith("$second/") || second.startsWith("$first/")
    }

    private fun normalize(path: String): String {
        val parts = ArrayDeque<String>()
        path.split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> parts.removeLastOrNull()
                else -> parts.addLast(part)
            }
        }
        return parts.joinToString(separator = "/", prefix = "/")
    }
}
