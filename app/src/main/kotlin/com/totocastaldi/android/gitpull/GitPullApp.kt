package com.totocastaldi.android.gitpull

import android.app.Application
import com.totocastaldi.android.gitpull.repo.GitRepoSyncer
import com.totocastaldi.android.gitpull.repo.GitWorkingCopyCheck
import com.totocastaldi.android.gitpull.repo.KeystoreTokenStore
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoStore
import com.totocastaldi.android.gitpull.repo.RepoSyncer
import java.io.File

/** Application object: owns the configuration and the tokens, both in the private storage, and git. */
class GitPullApp : Application() {
    val repository: RepoRepository by lazy {
        RepoRepository(
            persistence = RepoStore(File(filesDir, CONFIG_FILE)),
            tokens = KeystoreTokenStore(File(filesDir, TOKENS_DIR)),
            workingCopy = GitWorkingCopyCheck()
        )
    }

    val syncer: RepoSyncer by lazy { GitRepoSyncer() }

    companion object {
        const val CONFIG_FILE = "repos.json"
        const val TOKENS_DIR = "tokens"
    }
}
