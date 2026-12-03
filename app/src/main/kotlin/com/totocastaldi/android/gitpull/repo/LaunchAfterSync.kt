package com.totocastaldi.android.gitpull.repo

import com.totocastaldi.android.gitpull.git.GitResult

/** How a synchronization was started: the Sync action of a row or "Update all" (REQ-SYNC-003). */
enum class SyncTrigger {
    ROW,
    UPDATE_ALL
}

/** Whether an app is started after a synchronization (REQ-SYNC-004). */
object LaunchAfterSync {
    /**
     * The package of the app to start after the synchronization of [repo] that ended with [result]: the app chosen
     * for the repository, only after a successful Sync of its row (clone, pull or "up to date"); null after a
     * failure, during "Update all" or when no app is chosen.
     */
    fun packageToLaunch(repo: RepoConfig, result: GitResult, trigger: SyncTrigger): String? =
        repo.launchPackage.takeIf { result is GitResult.Success && trigger == SyncTrigger.ROW }
}
