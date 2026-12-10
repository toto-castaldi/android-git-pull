package com.totocastaldi.android.gitpull.repo

/** What the screen of a "Sync and open" shortcut does when it opens (REQ-SYNC-005). */
sealed interface ShortcutStart {
    /** The repository was removed or has no app any more: the shortcut is no longer available. */
    data object Unavailable : ShortcutStart

    /** Without all files access nothing is synchronized nor started: the screen asks for it (ADR-001). */
    data class NeedsAccess(val repo: RepoConfig) : ShortcutStart

    /** The Sync of [repo] starts, then its app [packageName]. */
    data class Sync(val repo: RepoConfig, val packageName: String) : ShortcutStart
}

/**
 * A shortcut as the launcher keeps it, pinned to the Home screen or in the menu of the launcher icon: its repository
 * [id], label, app and state.
 */
data class PinnedShortcut(val id: String, val label: String, val packageName: String?, val enabled: Boolean)

/** A change of a pinned shortcut after a change of the configuration. */
sealed interface ShortcutChange {
    /** Enable the shortcut of [repo] and set its label and icon from the name and the app of [repo]. */
    data class Update(val repo: RepoConfig) : ShortcutChange

    /** Disable the shortcut of the repository [id], removed or without an app. */
    data class Disable(val id: String) : ShortcutChange
}

/** The decisions of the "Sync and open" shortcuts, apart from Android (REQ-SYNC-005). */
object ShortcutPlan {
    /** What the shortcut of the repository [id] does, given the [repos] and whether the app has all files access. */
    fun start(id: String?, repos: List<RepoConfig>, hasAccess: Boolean): ShortcutStart {
        val repo = repos.firstOrNull { it.id == id }
        val packageName = repo?.launchPackage ?: return ShortcutStart.Unavailable
        return if (hasAccess) ShortcutStart.Sync(repo, packageName) else ShortcutStart.NeedsAccess(repo)
    }

    /**
     * The changes that keep the [pinned] shortcuts in step with the [repos]: a shortcut whose repository was removed
     * or has no app is disabled; one whose repository changed name or app, or was disabled and has an app again, is
     * updated. Shortcuts already in step are left alone, since the launcher limits how often they change.
     */
    fun changes(pinned: List<PinnedShortcut>, repos: List<RepoConfig>): List<ShortcutChange> =
        pinned.mapNotNull { shortcut ->
            val repo = repos.firstOrNull { it.id == shortcut.id }
            when {
                repo?.launchPackage == null -> ShortcutChange.Disable(shortcut.id).takeIf { shortcut.enabled }

                !shortcut.enabled || shortcut.label != repo.name || shortcut.packageName != repo.launchPackage ->
                    ShortcutChange.Update(repo)

                else -> null
            }
        }

    /**
     * The entries of the menu of the launcher icon: the repositories of [repos] with an app, in the order of the list,
     * at most [max]. Null if the [current] entries, in their order, already show them with the same label and app,
     * since the launcher limits how often shortcuts change.
     */
    fun menu(current: List<PinnedShortcut>, repos: List<RepoConfig>, max: Int): List<RepoConfig>? {
        val entries = repos.filter { it.launchPackage != null }.take(max.coerceAtLeast(0))
        val inStep = current.size == entries.size && current.zip(entries).all { (shortcut, repo) ->
            shortcut.id == repo.id && shortcut.label == repo.name && shortcut.packageName == repo.launchPackage
        }
        return entries.takeUnless { inStep }
    }
}
