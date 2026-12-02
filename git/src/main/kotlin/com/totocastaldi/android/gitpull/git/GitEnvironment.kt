package com.totocastaldi.android.gitpull.git

import org.eclipse.jgit.lib.Config
import org.eclipse.jgit.storage.file.FileBasedConfig
import org.eclipse.jgit.util.FS
import org.eclipse.jgit.util.SystemReader

/**
 * Makes JGit ignore any git configuration outside the repositories (system, user and JGit's own files): on
 * Android there is no valid home to read them from, and the operations must not depend on the machine.
 */
internal object GitEnvironment {
    @Volatile private var installed = false

    @Synchronized
    fun isolate() {
        if (installed) return
        SystemReader.setInstance(object : SystemReader.Delegate(SystemReader.getInstance()) {
            override fun openUserConfig(parent: Config?, fs: FS): FileBasedConfig = EmptyConfig(parent, fs)

            override fun openSystemConfig(parent: Config?, fs: FS): FileBasedConfig = EmptyConfig(parent, fs)

            override fun openJGitConfig(parent: Config?, fs: FS): FileBasedConfig = EmptyConfig(parent, fs)
        })
        installed = true
    }

    private class EmptyConfig(parent: Config?, fs: FS) : FileBasedConfig(parent, null, fs) {
        override fun load() = Unit

        override fun save() = Unit

        override fun isOutdated(): Boolean = false
    }
}
