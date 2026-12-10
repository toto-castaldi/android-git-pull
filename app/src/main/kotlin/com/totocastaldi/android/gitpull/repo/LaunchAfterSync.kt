package com.totocastaldi.android.gitpull.repo

import com.totocastaldi.android.gitpull.git.GitResult

/**
 * How a synchronization was started: the Sync action of a row, "Update all" (REQ-SYNC-003) or a "Sync and open"
 * shortcut (REQ-SYNC-005).
 */
enum class SyncTrigger {
    ROW,
    UPDATE_ALL,
    SHORTCUT
}

/** Whether an app is started after a synchronization (REQ-SYNC-004, REQ-SYNC-005). */
object LaunchAfterSync {
    /**
     * The package of the app to start after the synchronization of [repo] that ended with [result]: the app chosen
     * for the repository after a successful Sync of its row (clone, pull or "up to date") and after any Sync of a
     * shortcut, also a failed one; null after a failed Sync of the row, during "Update all" or when no app is chosen.
     */
    fun packageToLaunch(repo: RepoConfig, result: GitResult, trigger: SyncTrigger): String? = repo.launchPackage
        .takeIf {
            when (trigger) {
                SyncTrigger.ROW -> result is GitResult.Success
                SyncTrigger.UPDATE_ALL -> false
                SyncTrigger.SHORTCUT -> true
            }
        }
}
