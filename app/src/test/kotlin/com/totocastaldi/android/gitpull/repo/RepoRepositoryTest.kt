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

    @Test
    fun newRepoDoesNotPrintTheToken() {
        assertFalse(NewRepo("https://h/x.git", "", "/f", "secret-token").toString().contains("secret-token"))
    }
}
