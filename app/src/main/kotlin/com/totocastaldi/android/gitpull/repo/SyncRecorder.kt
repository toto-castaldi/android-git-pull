package com.totocastaldi.android.gitpull.repo

import com.totocastaldi.android.gitpull.git.GitFailure
import com.totocastaldi.android.gitpull.git.GitResult
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The ids of the repositories whose Sync is running, shared by the list and the "Sync and open" shortcuts, so that
 * two synchronizations of the same repository never run together (docs/design/invariants.md).
 */
class RunningSyncs {
    private val ids = ConcurrentHashMap.newKeySet<String>()

    /** Marks [id] as running; false if it already is. */
    fun tryStart(id: String): Boolean = ids.add(id)

    fun finish(id: String) {
        ids.remove(id)
    }
}

/** The outcome of a git operation and the list of repositories once it is recorded. */
data class RecordedSync(val result: GitResult, val repos: List<RepoConfig>)

/**
 * Runs the Sync of a repository and records its outcome. The repository is used only on [io], a single thread
 * shared by every screen; git operations run on [gitDispatcher]; [running] holds the repositories being synchronized.
 */
class SyncRecorder(
    private val repository: RepoRepository,
    private val syncer: RepoSyncer,
    private val io: CoroutineDispatcher,
    private val running: RunningSyncs,
    private val gitDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Long = System::currentTimeMillis
) {
    /** Marks the repository [id] as being synchronized; false if it already is, and then it must not start. */
    fun tryStart(id: String): Boolean = running.tryStart(id)

    /**
     * Synchronizes [repo], already marked with [tryStart], with its token and records the outcome with its time, if
     * the repository still exists and still follows the branch and folder used; then [repo] is no longer marked. A
     * failure of the token store or of the operation is an outcome.
     */
    suspend fun syncAndRecord(repo: RepoConfig): RecordedSync = try {
        record(repo)
    } finally {
        running.finish(repo.id)
    }

    @Suppress("TooGenericExceptionCaught") // A failure of the token store or of the operation is an outcome.
    private suspend fun record(repo: RepoConfig): RecordedSync {
        val result = try {
            val token = withContext(io) { repository.token(repo) }
            withContext(gitDispatcher) { syncer.sync(repo, token) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            GitResult.Failure(GitFailure.OTHER)
        }
        val repos = withContext(io) {
            // Only the outcome is kept: the message of an I/O exception is not shown.
            runCatching { repository.recordSync(repo.id, repo.branch, repo.folder, result.toSyncResult(now())) }
            repository.list()
        }
        return RecordedSync(result, repos)
    }
}
