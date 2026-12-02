package com.totocastaldi.android.gitpull.repo

import java.util.UUID

/** What the user fills in to add a repository (REQ-REPO-002). */
data class NewRepo(
    val url: String,
    val branch: String,
    val folder: String?,
    val token: String,
    val strategy: PullStrategy = PullStrategy.FAST_FORWARD_ONLY
) {
    // The token never appears in logs or messages, not even through toString.
    override fun toString(): String = "NewRepo(url=$url, branch=$branch, folder=$folder, strategy=$strategy)"
}

/** Outcome of adding a repository. */
sealed interface AddResult {
    data class Added(val repo: RepoConfig) : AddResult

    data class Rejected(val error: ValidationError) : AddResult
}

/** Persistence of the configured repositories, behind [RepoRepository] so that tests can use memory. */
interface RepoPersistence {
    fun load(): List<RepoConfig>

    fun save(repos: List<RepoConfig>)
}

/** The configured repositories and their tokens. Not thread safe: callers use one thread at a time. */
class RepoRepository(
    private val persistence: RepoPersistence,
    private val tokens: TokenStore,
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
            strategy = new.strategy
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
}
