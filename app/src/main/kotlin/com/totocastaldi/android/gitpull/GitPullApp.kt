package com.totocastaldi.android.gitpull

import android.app.Application
import com.totocastaldi.android.gitpull.repo.KeystoreTokenStore
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoStore
import java.io.File

/** Application object: owns the configuration and the tokens, both in the private storage. */
class GitPullApp : Application() {
    val repository: RepoRepository by lazy {
        RepoRepository(
            persistence = RepoStore(File(filesDir, CONFIG_FILE)),
            tokens = KeystoreTokenStore(File(filesDir, TOKENS_DIR))
        )
    }

    companion object {
        const val CONFIG_FILE = "repos.json"
        const val TOKENS_DIR = "tokens"
    }
}
