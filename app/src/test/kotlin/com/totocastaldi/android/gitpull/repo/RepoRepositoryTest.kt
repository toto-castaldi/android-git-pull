package com.totocastaldi.android.gitpull.repo

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoRepositoryTest {
    private class MemoryPersistence(var saved: List<RepoConfig> = emptyList(), var fail: Boolean = false) :
        RepoPersistence {
        override fun load() = saved

        override fun save(repos: List<RepoConfig>) {
            if (fail) throw IOException("disk full")
            saved = repos
        }
    }

    private class MemoryTokens : TokenStore {
        val tokens = mutableMapOf<String, String>()

        override fun save(repoId: String, token: String) {
            tokens[repoId] = token
        }

        override fun read(repoId: String) = tokens[repoId]

        override fun delete(repoId: String) {
            tokens.remove(repoId)
        }
    }

    private val persistence = MemoryPersistence()
    private val tokens = MemoryTokens()
    private var next = 0
    private val repository = RepoRepository(persistence, tokens) { "id${next++}" }

    @Test
    fun addsANeverSynchronizedRepositoryWithItsTokenApart() {
        val result = repository.add(
            NewRepo(
                " https://github.com/me/notes.git ",
                " main ",
                "/storage/emulated/0/Notes",
                " tok123 ",
                PullStrategy.OVERWRITE
            )
        )

        val repo = (result as AddResult.Added).repo
        assertEquals(
            RepoConfig(
                "id0",
                "https://github.com/me/notes.git",
                "main",
                "/storage/emulated/0/Notes",
                true,
                PullStrategy.OVERWRITE
            ),
            repo
        )
        assertEquals(SyncResult.Never, repo.lastSync)
        assertEquals("notes", repo.name)
        assertEquals(listOf(repo), persistence.saved)
        assertEquals("tok123", tokens.read("id0"))
        assertFalse(RepoConfigCodec.encode(persistence.saved).contains("tok123"))
    }

    @Test
    fun emptyBranchAndTokenAreAbsent() {
        val repo = (repository.add(NewRepo("https://h/x.git", "  ", "/f", "")) as AddResult.Added).repo

        assertNull(repo.branch)
        assertFalse(repo.hasToken)
        assertEquals(PullStrategy.FAST_FORWARD_ONLY, repo.strategy)
        assertTrue(tokens.tokens.isEmpty())
    }

    @Test
    fun rejectedRepositoryChangesNothing() {
        repository.add(NewRepo("https://h/x.git", "", "/f/a", ""))

        assertEquals(
            AddResult.Rejected(ValidationError.FOLDER_IN_USE),
            repository.add(NewRepo("https://h/y.git", "", "/f/a/b", "t"))
        )
        assertEquals(
            AddResult.Rejected(ValidationError.URL_NOT_HTTPS),
            repository.add(NewRepo("http://h/y.git", "", "/g", "t"))
        )
        assertEquals(1, persistence.saved.size)
        assertTrue(tokens.tokens.isEmpty())
    }

    @Test
    fun tokenIsRemovedIfTheConfigurationCannotBeSaved() {
        persistence.fail = true

        val error = runCatching { repository.add(NewRepo("https://h/x.git", "", "/f", "t")) }.exceptionOrNull()

        assertTrue(error is IOException)
        assertTrue(tokens.tokens.isEmpty())
        assertTrue(repository.list().isEmpty())
    }

    private fun added(token: String = "old-token", branch: String = "main"): RepoConfig {
        val repo = (repository.add(NewRepo("https://h/notes.git", branch, "/f/notes", token)) as AddResult.Added).repo
        val synced = repo.copy(lastSync = SyncResult.Success(5L, true))
        persistence.saved = listOf(synced)
        return synced
    }

    /** The repository after [edit], which must be accepted. */
    private fun RepoRepository.edit(id: String, edit: RepoEdit) = (update(id, edit) as EditResult.Updated).repo

    private fun reloaded() = RepoRepository(persistence, tokens).list().single()

    @Test
    fun editChangesNameBranchStrategyAndTokenButNotUrl() {
        val repo = added()

        val updated = repository.edit(
            repo.id,
            RepoEdit(" My notes ", " dev ", " new-token ", PullStrategy.OVERWRITE)
        )

        assertEquals(
            repo.copy(
                customName = "My notes",
                branch = "dev",
                strategy = PullStrategy.OVERWRITE,
                lastSync = SyncResult.Never
            ),
            updated
        )
        assertEquals("My notes", updated.name)
        assertEquals(updated, reloaded())
        assertEquals("new-token", tokens.read(repo.id))
    }

    @Test
    fun newBranchResetsTheLastSynchronizationOtherChangesKeepIt() {
        val repo = added()
        // A fresh repository reads the synchronized state set by added().
        val repository = RepoRepository(persistence, tokens)

        val renamed = repository.edit(repo.id, RepoEdit("Other", "main", "", PullStrategy.OVERWRITE))
        assertEquals(SyncResult.Success(5L, true), renamed.lastSync)

        val rebranched = repository.edit(repo.id, RepoEdit("Other", "", "", PullStrategy.OVERWRITE))
        assertNull(rebranched.branch)
        assertEquals(SyncResult.Never, rebranched.lastSync)
        // The folder still holds the clone: the next Sync pulls and reports another branch, it never switches.
        assertEquals(repo.cloned, rebranched.cloned)
    }

    @Test
    fun emptyTokenKeepsTheSavedOne() {
        val repo = added()

        val updated = RepoRepository(persistence, tokens).edit(repo.id, RepoEdit("", "main", "  ", repo.strategy))

        assertTrue(updated.hasToken)
        assertEquals("old-token", tokens.read(repo.id))
    }

    @Test
    fun emptyOrDerivedNameMeansTheNameFromTheUrl() {
        val repo = added()
        val repository = RepoRepository(persistence, tokens)

        assertNull(repository.edit(repo.id, RepoEdit("  ", "main", "", repo.strategy)).customName)
        assertNull(repository.edit(repo.id, RepoEdit("notes", "main", "", repo.strategy)).customName)
        assertEquals("notes", reloaded().name)
    }

    @Test
    fun failedEditPutsTheOldTokenBack() {
        val repo = added()
        val repository = RepoRepository(persistence, tokens)
        persistence.fail = true

        val error = runCatching {
            repository.edit(repo.id, RepoEdit("x", "dev", "new-token", repo.strategy))
        }.exceptionOrNull()

        assertTrue(error is IOException)
        assertEquals("old-token", tokens.read(repo.id))
        assertEquals(repo, repository.list().single())
    }

    @Test
    fun failedEditDoesNotLeaveANewToken() {
        val repo = added(token = "")
        val repository = RepoRepository(persistence, tokens)
        persistence.fail = true

        runCatching { repository.edit(repo.id, RepoEdit("", "main", "new-token", repo.strategy)) }

        assertTrue(tokens.tokens.isEmpty())
        assertFalse(repository.list().single().hasToken)
    }

    @Test
    fun removeTokenDeletesItAndKeepsTheRest() {
        val repo = added()
        val repository = RepoRepository(persistence, tokens)

        assertEquals(repo.copy(hasToken = false), repository.removeToken(repo.id))
        assertEquals(repo.copy(hasToken = false), reloaded())
        assertTrue(tokens.tokens.isEmpty())
    }

    @Test
    fun removeDeletesTheRepositoryAndItsToken() {
        val repo = added()
        repository.add(NewRepo("https://h/other.git", "", "/f/other", "other-token"))
        val repository = RepoRepository(persistence, tokens)

        repository.remove(repo.id)

        assertEquals(listOf("other"), repository.list().map { it.name })
        assertEquals(listOf("other"), persistence.saved.map { it.name })
        assertNull(tokens.read(repo.id))
        assertEquals("other-token", tokens.read("id1"))
    }

    @Test
    fun failedRemoveKeepsTheRepositoryAndItsToken() {
        val repo = added()
        val repository = RepoRepository(persistence, tokens)
        persistence.fail = true

        assertTrue(runCatching { repository.remove(repo.id) }.exceptionOrNull() is IOException)
        assertEquals(listOf(repo), repository.list())
        assertEquals("old-token", tokens.read(repo.id))
    }

    @Test
    fun editDoesNotPrintTheToken() {
        assertFalse(RepoEdit("n", "", "secret-token", PullStrategy.OVERWRITE).toString().contains("secret-token"))
    }

    @Test
    fun newRepoDoesNotPrintTheToken() {
        assertFalse(NewRepo("https://h/x.git", "", "/f", "secret-token").toString().contains("secret-token"))
    }

    @Test
    fun recordSyncSavesTheOutcomeOfTheRepository() {
        val repo = (repository.add(NewRepo("https://h/notes.git", "main", "/f/notes", "")) as AddResult.Added).repo
        val result = SyncResult.Failure(9L, FailureReason.NETWORK)

        assertEquals(result, repository.recordSync(repo.id, "main", "/f/notes", result)?.lastSync)
        assertEquals(result, reloaded().lastSync)
        assertFalse(reloaded().cloned)
    }

    @Test
    fun aSuccessfulSyncMarksTheRepositoryClonedAndAFailureKeepsIt() {
        val repo = (repository.add(NewRepo("https://h/notes.git", "main", "/f/notes", "")) as AddResult.Added).repo

        assertTrue(repository.recordSync(repo.id, "main", "/f/notes", SyncResult.Success(9L, false))!!.cloned)
        val failed = repository.recordSync(
            repo.id,
            "main",
            "/f/notes",
            SyncResult.Failure(10L, FailureReason.DIVERGED)
        )!!

        assertTrue(failed.cloned)
        assertEquals(SyncResult.Failure(10L, FailureReason.DIVERGED), reloaded().lastSync)
        assertTrue(reloaded().cloned)
    }

    @Test
    fun recordSyncIgnoresARemovedRepositoryOrAChangedBranch() {
        val repo = (repository.add(NewRepo("https://h/notes.git", "main", "/f/notes", "")) as AddResult.Added).repo

        assertNull(repository.recordSync(repo.id, "other", "/f/notes", SyncResult.Success(9L, false)))
        assertNull(repository.recordSync("missing", "main", "/f/notes", SyncResult.Success(9L, false)))
        assertEquals(SyncResult.Never, reloaded().lastSync)
    }

    @Test
    fun tokenIsReadOnlyForARepositoryThatHasOne() {
        val withToken = (repository.add(NewRepo("https://h/a.git", "", "/f/a", "tok")) as AddResult.Added).repo
        val without = (repository.add(NewRepo("https://h/b.git", "", "/f/b", "")) as AddResult.Added).repo

        assertEquals("tok", repository.token(withToken))
        assertNull(repository.token(without))
    }

    @Test
    fun theAppToLaunchIsSavedOnAddChangedAndRemovedOnEdit() {
        val added = repository.add(NewRepo("https://h/notes.git", "", "/f/notes", "", launchPackage = " com.notes "))
        val repo = (added as AddResult.Added).repo
        assertEquals("com.notes", reloaded().launchPackage)

        repository.edit(repo.id, RepoEdit("", "", "", repo.strategy, "com.other"))
        assertEquals("com.other", reloaded().launchPackage)

        val removed = repository.edit(repo.id, RepoEdit("", "", "", repo.strategy, null))
        assertNull(removed.launchPackage)
        assertNull(reloaded().launchPackage)
    }

    @Test
    fun changingTheAppToLaunchKeepsTheLastSynchronization() {
        val repo = added()
        repository.recordSync(repo.id, "main", "/f/notes", SyncResult.Success(1L, false))

        val updated = repository.edit(repo.id, RepoEdit("", "main", "", repo.strategy, "com.notes"))

        assertEquals(SyncResult.Success(1L, false), updated.lastSync)
    }

    @Test
    fun recordSyncIgnoresAChangedFolder() {
        val repo = (repository.add(NewRepo("https://h/notes.git", "main", "/f/notes", "")) as AddResult.Added).repo

        assertNull(repository.recordSync(repo.id, "main", "/f/old", SyncResult.Success(9L, false)))
        assertEquals(SyncResult.Never, reloaded().lastSync)
    }

    /** Folders that already hold the working copy of their URL and branch, for [WorkingCopyCheck]. */
    private val workingCopies = mutableSetOf<Triple<String, String?, String>>()
    private val checked = mutableListOf<String>()
    private val checking = RepoRepository(persistence, tokens, { url, branch, folder ->
        checked += folder
        Triple(url, branch, folder) in workingCopies
    }) { "id${next++}" }

    @Test
    fun aNewFolderWithTheWorkingCopyIsAdoptedAsClonedAndNeverSynchronized() {
        val repo = added()
        workingCopies += Triple(repo.url, "main", "/f/moved")

        val moved = checking.edit(repo.id, RepoEdit("", "main", "", repo.strategy, folder = "/f/moved"))

        assertEquals(repo.copy(folder = "/f/moved", lastSync = SyncResult.Never, cloned = true), moved)
        assertEquals(moved, reloaded())
        assertEquals(listOf("/f/moved"), checked)
    }

    @Test
    fun aNewFolderWithoutTheWorkingCopyIsNotCloned() {
        val repo = added()
        // Same folder content but another branch: not the working copy of the repository.
        workingCopies += Triple(repo.url, "dev", "/f/empty")

        val moved = checking.edit(repo.id, RepoEdit("", "main", "", repo.strategy, folder = "/f/empty"))

        assertEquals(repo.copy(folder = "/f/empty", lastSync = SyncResult.Never, cloned = false), moved)
    }

    @Test
    fun aNewFolderIsCheckedWithTheNewBranch() {
        val repo = added()
        workingCopies += Triple(repo.url, null, "/f/moved")

        assertTrue(checking.edit(repo.id, RepoEdit("", "", "", repo.strategy, folder = "/f/moved")).cloned)
    }

    @Test
    fun aNewFolderUsedByAnotherRepositoryIsRejectedAndNothingChanges() {
        val repo = added()
        checking.add(NewRepo("https://h/other.git", "", "/f/other", ""))
        val before = persistence.saved

        listOf("/f/other", "/f/other/sub", "/f").forEach { folder ->
            val result = checking.update(repo.id, RepoEdit("", "main", "", repo.strategy, folder = folder))
            assertEquals(EditResult.Rejected(ValidationError.FOLDER_IN_USE), result)
        }
        assertEquals(before, persistence.saved)
        assertTrue(checked.isEmpty())
    }

    @Test
    fun aFolderInsideItsOwnPreviousFolderIsAccepted() {
        val repo = added()

        val moved = checking.edit(repo.id, RepoEdit("", "main", "", repo.strategy, folder = "/f/notes/sub"))

        assertEquals("/f/notes/sub", moved.folder)
    }

    @Test
    fun savingTheSameFolderKeepsClonedAndLastSynchronization() {
        val repo = added().copy(cloned = true)
        persistence.saved = listOf(repo)

        val same = checking.edit(repo.id, RepoEdit("", "main", "", repo.strategy, folder = repo.folder))

        assertEquals(repo, same)
        assertTrue(checked.isEmpty())
    }
}
