package com.totocastaldi.android.gitpull.repo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How a pull updates the local copy (docs/design/invariants.md). */
@Serializable
enum class PullStrategy {
    @SerialName("FAST_FORWARD_ONLY")
    FAST_FORWARD_ONLY,

    @SerialName("OVERWRITE")
    OVERWRITE
}

/** Kind of failure of a synchronization, rendered by the app with its own string resources. */
@Serializable
enum class FailureReason {
    NETWORK,
    AUTHENTICATION,
    REMOTE_OR_BRANCH_NOT_FOUND,
    LOCAL_CHANGES,
    DIVERGED,
    WRONG_BRANCH,
    STORAGE,
    OTHER
}

/** Outcome of the last synchronization of a repository; times are epoch milliseconds. */
@Serializable
sealed interface SyncResult {
    @Serializable
    @SerialName("never")
    data object Never : SyncResult

    @Serializable
    @SerialName("success")
    data class Success(val time: Long, val upToDate: Boolean) : SyncResult

    @Serializable
    @SerialName("failure")
    data class Failure(val time: Long, val reason: FailureReason) : SyncResult
}

/**
 * One configured repository (docs/design/data-model.md). [folder] is the absolute path in the shared storage
 * (ADR-001); the token is never part of the configuration, only whether one is saved ([hasToken]).
 * [customName] is the name chosen by the user, null when the name derived from the URL is used. [cloned] tells
 * that a clone into [folder] succeeded, so that Sync pulls from then on; files written before the field existed
 * take it from a successful last synchronization. [launchPackage] is the package of the app started after a
 * successful Sync of the row (REQ-SYNC-004), null for none, also in files written before the field existed.
 */
@Serializable
data class RepoConfig(
    val id: String,
    val url: String,
    val branch: String? = null,
    val folder: String,
    val hasToken: Boolean = false,
    val strategy: PullStrategy = PullStrategy.FAST_FORWARD_ONLY,
    val lastSync: SyncResult = SyncResult.Never,
    @SerialName("name") val customName: String? = null,
    val cloned: Boolean = lastSync is SyncResult.Success,
    @SerialName("launchApp") val launchPackage: String? = null
) {
    /** Name shown in the list: the one chosen by the user, otherwise derived from the URL. */
    val name: String get() = customName ?: RepoNames.fromUrl(url)
}

/** Derivation of the displayed name of a repository. */
object RepoNames {
    /** Last path segment of [url] without a trailing `.git`; the whole URL if there is no path. */
    fun fromUrl(url: String): String {
        val segments = url.substringAfter("://").substringBefore('?').substringBefore('#').trimEnd('/').split('/')
        if (segments.size < 2) return url
        return segments.last().removeSuffix(".git").ifEmpty { url }
    }
}
