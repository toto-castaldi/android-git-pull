package com.totocastaldi.android.gitpull.repo

import org.junit.Assert.assertEquals
import org.junit.Test

class RepoNamesTest {
    @Test
    fun nameIsTheLastSegmentWithoutGit() {
        assertEquals("notes", RepoNames.fromUrl("https://github.com/me/notes.git"))
        assertEquals("notes", RepoNames.fromUrl("https://github.com/me/notes"))
        assertEquals("notes", RepoNames.fromUrl("https://github.com/me/notes.git/"))
        assertEquals("notes", RepoNames.fromUrl("https://git.example.com/a/b/notes.git?x=1"))
    }

    @Test
    fun urlWithoutPathIsShownWhole() {
        assertEquals("https://example.com", RepoNames.fromUrl("https://example.com"))
        assertEquals("https://example.com/.git", RepoNames.fromUrl("https://example.com/.git"))
    }
}
