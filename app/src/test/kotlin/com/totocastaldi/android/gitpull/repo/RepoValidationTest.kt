package com.totocastaldi.android.gitpull.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoValidationTest {
    private val existing =
        listOf(RepoConfig(id = "a", url = "https://host/a.git", folder = "/storage/emulated/0/Notes/a"))

    @Test
    fun acceptsAnHttpsUrlAndAFreeFolder() {
        assertNull(RepoValidation.validate("https://github.com/me/notes.git", "/storage/emulated/0/Notes/b", existing))
        assertNull(RepoValidation.validate(" HTTPS://github.com/me/notes ", "/storage/emulated/0/Other", existing))
    }

    @Test
    fun rejectsUrlsThatAreNotHttps() {
        listOf(
            "http://github.com/me/notes.git",
            "git@github.com:me/notes.git",
            "ssh://git@github.com/me/notes.git",
            "file:///sdcard/notes",
            "github.com/me/notes.git"
        ).forEach { assertEquals(it, ValidationError.URL_NOT_HTTPS, RepoValidation.validateUrl(it)) }
    }

    @Test
    fun rejectsEmptyInvalidAndCredentialUrls() {
        assertEquals(ValidationError.URL_EMPTY, RepoValidation.validateUrl("  "))
        assertEquals(ValidationError.URL_INVALID, RepoValidation.validateUrl("https://exa mple.com/x"))
        assertEquals(ValidationError.URL_INVALID, RepoValidation.validateUrl("https:///path"))
        assertEquals(
            ValidationError.URL_WITH_CREDENTIALS,
            RepoValidation.validateUrl("https://me:secret@github.com/x.git")
        )
    }

    @Test
    fun rejectsAMissingFolder() {
        assertEquals(ValidationError.FOLDER_MISSING, RepoValidation.validate("https://h/x.git", null, existing))
        assertEquals(ValidationError.FOLDER_MISSING, RepoValidation.validate("https://h/x.git", " ", existing))
    }

    @Test
    fun rejectsTheSameFolder() {
        assertEquals(
            ValidationError.FOLDER_IN_USE,
            RepoValidation.validate("https://h/x.git", "/storage/emulated/0/Notes/a/", existing)
        )
        assertEquals(
            ValidationError.FOLDER_IN_USE,
            RepoValidation.validate("https://h/x.git", "/storage/emulated/0/Notes/./b/../a", existing)
        )
    }

    @Test
    fun rejectsAFolderInsideOrContainingAnotherOne() {
        assertEquals(
            ValidationError.FOLDER_IN_USE,
            RepoValidation.validate("https://h/x.git", "/storage/emulated/0/Notes/a/sub", existing)
        )
        assertEquals(
            ValidationError.FOLDER_IN_USE,
            RepoValidation.validate("https://h/x.git", "/storage/emulated/0/Notes", existing)
        )
        assertEquals(
            ValidationError.FOLDER_IN_USE,
            RepoValidation.validate("https://h/x.git", "/storage/emulated/0", existing)
        )
    }

    @Test
    fun aCommonPrefixIsNotContainment() {
        assertFalse(RepoValidation.overlaps("/storage/emulated/0/Notes/a", "/storage/emulated/0/Notes/ab"))
        assertTrue(RepoValidation.overlaps("/x/y", "/x/y/z"))
    }

    @Test
    fun urlIsCheckedBeforeFolder() {
        assertEquals(ValidationError.URL_NOT_HTTPS, RepoValidation.validate("http://h/x", null, existing))
    }
}
