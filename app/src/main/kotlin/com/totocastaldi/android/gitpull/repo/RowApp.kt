package com.totocastaldi.android.gitpull.repo

/**
 * The app chosen to start after the sync of a repository, as its row shows it (REQ-REPO-001): its [name] for
 * accessibility, the package name if it is not [installed], in which case the row shows a generic icon.
 */
data class RowApp(val packageName: String, val name: String, val installed: Boolean) {
    companion object {
        /** The app of [repo] given the name of its installed app, null if [repo] has no app chosen. */
        fun of(repo: RepoConfig, installedLabel: (String) -> String?): RowApp? = repo.launchPackage?.let { pkg ->
            val label = installedLabel(pkg)
            RowApp(pkg, label ?: pkg, installed = label != null)
        }
    }
}
