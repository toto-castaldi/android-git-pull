package com.totocastaldi.android.gitpull.repo

import java.util.UUID

/** What the user fills in to add a repository (REQ-REPO-002). */
data class NewRepo(
    val url: String,
    val branch: String,
    val folder: String?,
    val token: String,
    val strategy: PullStrategy = PullStrategy.FAST_FORWARD_ONLY,
    val launchPackage: String? = null
) {
    // The token never appears in logs or messages, not even through toString.
    override fun toString(): String =
        "NewRepo(url=$url, branch=$branch, folder=$folder, strategy=$strategy, launchPackage=$launchPackage)"
}

/**
 * What the user can change in a repository (REQ-REPO-003); the URL never changes. An empty [token]
 * keeps the saved one, any other value replaces it. An empty [name] means the name derived from the URL; a null
 * [launchPackage] means no app started after the sync (REQ-SYNC-004); a null [folder] keeps the current folder.
 */
data class RepoEdit(
    val name: String,
    val branch: String,
    val token: String,
    val strategy: PullStrategy,
    val launchPackage: String? = null,
    val folder: String? = null
) {
    // The token never appears in logs or messages, not even through toString.
    override fun toString(): String =
        "RepoEdit(name=$name, branch=$branch, strategy=$strategy, launchPackage=$launchPackage, folder=$folder)"
}

/** Whether a folder already holds a valid working copy of a URL and branch (docs/design/invariants.md). */
fun interface WorkingCopyCheck {
    fun isWorkingCopy(url: String, branch: String?, folder: String): Boolean
}

/** Outcome of adding a repository. */
sealed interface AddResult {
    data class Added(val repo: RepoConfig) : AddResult

    data class Rejected(val error: ValidationError) : AddResult
}

/** Outcome of editing a repository. */
sealed interface EditResult {
    data class Updated(val repo: RepoConfig) : EditResult

    data class Rejected(val error: ValidationError) : EditResult
}

/** Persistence of the configured repositories, behind [RepoRepository] so that tests can use memory. */
interface RepoPersistence {
    fun load(): List<RepoConfig>

    fun save(repos: List<RepoConfig>)
}

/**
 * The configured repositories and their tokens. Not thread safe: callers use one thread at a time. [workingCopy]
 * tells, when the folder of a repository changes, whether the new one already holds its working copy.
 */
class RepoRepository(
    private val persistence: RepoPersistence,
    private val tokens: TokenStore,
    private val workingCopy: WorkingCopyCheck = WorkingCopyCheck { _, _, _ -> false },
    private val newId: () -> String = { UUID.randomUUID().toString() }
) {
    private var cache: List<RepoConfig>? = null

    fun list(): List<RepoConfig> = cache ?: persistence.load().also { cache = it }

    /** Validates [new] and saves it as never synchronized; the token is saved encrypted, apart. */
    fun add(new: NewRepo): AddResult {
        val existing = list()
        RepoValidation.validate(new.url, new.folder, existing)?.let { return AddResult.Rejected(it) }
        val id = newId()
        val token = new.token.trim()
        val repo = RepoConfig(
            id = id,
            url = new.url.trim(),
            branch = new.branch.trim().ifEmpty { null },
            folder = requireNotNull(new.folder),
            hasToken = token.isNotEmpty(),
            strategy = new.strategy,
            launchPackage = new.launchPackage?.trim()?.ifEmpty { null }
        )
        if (repo.hasToken) tokens.save(id, token)
        val updated = existing + repo
        runCatching { persistence.save(updated) }.onFailure {
            // No token is left without its repository.
            if (repo.hasToken) tokens.delete(id)
            throw it
        }
        cache = updated
        return AddResult.Added(repo)
    }

    /**
     * Applies [edit] to the repository [id]. A new folder is checked as when adding, against the other repositories;
     * the files of the previous folder are not touched. A new branch or folder makes it never synchronized again; with
     * a new folder the repository counts as cloned only if that folder already holds its working copy (same URL and
     * branch), so that the next Sync pulls it, otherwise clones it. Name, strategy, app to start and token keep its
     * last synchronization. If the configuration cannot be saved, the token saved before is put back.
     */
    fun update(id: String, edit: RepoEdit): EditResult {
        val existing = list()
        val old = existing.first { it.id == id }
        val folder = edit.folder?.takeUnless { it == old.folder }
        if (folder != null) {
            RepoValidation.validateFolder(folder, existing - old)?.let { return EditResult.Rejected(it) }
        }
        val token = edit.token.trim()
        val repo = edited(old, edit, folder, token)
        val previousToken = if (token.isNotEmpty() && old.hasToken) tokens.read(id) else null
        if (token.isNotEmpty()) tokens.save(id, token)
        val updated = existing.map { if (it.id == id) repo else it }
        runCatching { persistence.save(updated) }.onFailure {
            if (token.isNotEmpty()) {
                if (previousToken != null) tokens.save(id, previousToken) else tokens.delete(id)
            }
            throw it
        }
        cache = updated
        return EditResult.Updated(repo)
    }

    /** [old] after [edit], with [folder] the new folder (null if unchanged) and [token] the trimmed new token. */
    private fun edited(old: RepoConfig, edit: RepoEdit, folder: String?, token: String): RepoConfig {
        val branch = edit.branch.trim().ifEmpty { null }
        return old.copy(
            customName = edit.name.trim().takeUnless { it.isEmpty() || it == RepoNames.fromUrl(old.url) },
            branch = branch,
            folder = folder ?: old.folder,
            strategy = edit.strategy,
            launchPackage = edit.launchPackage?.trim()?.ifEmpty { null },
            hasToken = old.hasToken || token.isNotEmpty(),
            lastSync = if (branch == old.branch && folder == null) old.lastSync else SyncResult.Never,
            cloned = if (folder == null) old.cloned else workingCopy.isWorkingCopy(old.url, branch, folder)
        )
    }

    /** Deletes the token of the repository [id] from the Keystore store and returns the repository. */
    fun removeToken(id: String): RepoConfig {
        val existing = list()
        val repo = existing.first { it.id == id }.copy(hasToken = false)
        val updated = existing.map { if (it.id == id) repo else it }
        persistence.save(updated)
        cache = updated
        tokens.delete(id)
        return repo
    }

    /** The saved token of [repo], null if it has none. */
    fun token(repo: RepoConfig): String? = if (repo.hasToken) tokens.read(repo.id) else null

    /**
     * Records [result] as the last synchronization of the repository [id], if it still exists and still follows
     * [branch] in [folder], the branch and folder the operation used; otherwise nothing changes. A success marks the
     * repository as cloned. Returns the updated repository.
     */
    fun recordSync(id: String, branch: String?, folder: String, result: SyncResult): RepoConfig? {
        val existing = list()
        val repo = existing.firstOrNull { it.id == id && it.branch == branch && it.folder == folder }
            ?.let { it.copy(lastSync = result, cloned = it.cloned || result is SyncResult.Success) } ?: return null
        val updated = existing.map { if (it.id == id) repo else it }
        persistence.save(updated)
        cache = updated
        return repo
    }

    /**
     * Removes the repository [id] from the list and deletes its token. The files of its folder are not
     * touched (docs/design/invariants.md).
     */
    fun remove(id: String) {
        val existing = list()
        val repo = existing.firstOrNull { it.id == id } ?: return
        val updated = existing - repo
        persistence.save(updated)
        cache = updated
        tokens.delete(id)
    }
}
