package com.totocastaldi.android.gitpull.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The app icon of a repository row (REQ-REPO-001). */
class RowAppTest {
    private val withApp = RepoConfig("a", "https://h/a.git", null, "/f/a", launchPackage = "com.notes")

    @Test
    fun aRepositoryWithAnInstalledAppShowsItsName() {
        assertEquals(RowApp("com.notes", "Notes", installed = true), RowApp.of(withApp) { "Notes" })
    }

    @Test
    fun aRepositoryWithoutAppShowsNoIcon() {
        assertNull(RowApp.of(withApp.copy(launchPackage = null)) { "Notes" })
    }

    @Test
    fun anAppNoLongerInstalledShowsThePackageWithTheGenericIcon() {
        assertEquals(RowApp("com.notes", "com.notes", installed = false), RowApp.of(withApp) { null })
    }
}
