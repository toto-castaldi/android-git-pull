package com.totocastaldi.android.gitpull

import android.app.Application
import com.totocastaldi.android.gitpull.repo.GitRepoSyncer
import com.totocastaldi.android.gitpull.repo.GitWorkingCopyCheck
import com.totocastaldi.android.gitpull.repo.KeystoreTokenStore
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoStore
import com.totocastaldi.android.gitpull.repo.RepoSyncer
import com.totocastaldi.android.gitpull.repo.RunningSyncs
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Application object: owns the configuration and the tokens, both in the private storage, and git. The list and the
 * "Sync and open" shortcuts share the thread of the configuration ([io]) and the running synchronizations.
 */
class GitPullApp : Application() {
    val repository: RepoRepository by lazy {
        RepoRepository(
            persistence = RepoStore(File(filesDir, CONFIG_FILE)),
            tokens = KeystoreTokenStore(File(filesDir, TOKENS_DIR)),
            workingCopy = GitWorkingCopyCheck()
        )
    }

    val syncer: RepoSyncer by lazy { GitRepoSyncer() }

    /** The single thread that uses [repository], which is not thread safe. */
    val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    val running = RunningSyncs()

    companion object {
        const val CONFIG_FILE = "repos.json"
        const val TOKENS_DIR = "tokens"
    }
}
