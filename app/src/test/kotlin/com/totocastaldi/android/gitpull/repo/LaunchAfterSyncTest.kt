package com.totocastaldi.android.gitpull.repo

import com.totocastaldi.android.gitpull.git.GitFailure
import com.totocastaldi.android.gitpull.git.GitResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** When an app is started after a synchronization (REQ-SYNC-004). */
class LaunchAfterSyncTest {
    private val withApp = RepoConfig("a", "https://h/a.git", null, "/f/a", launchPackage = "com.notes")
    private val withoutApp = withApp.copy(launchPackage = null)

    @Test
    fun aSuccessfulSyncOfTheRowStartsTheChosenApp() {
        assertEquals("com.notes", LaunchAfterSync.packageToLaunch(withApp, GitResult.Success(false), SyncTrigger.ROW))
    }

    @Test
    fun anUpToDateSyncOfTheRowStartsTheChosenApp() {
        assertEquals("com.notes", LaunchAfterSync.packageToLaunch(withApp, GitResult.Success(true), SyncTrigger.ROW))
    }

    @Test
    fun aFailedSyncStartsNoApp() {
        GitFailure.entries.forEach {
            assertNull(LaunchAfterSync.packageToLaunch(withApp, GitResult.Failure(it), SyncTrigger.ROW))
        }
    }

    @Test
    fun withoutAChosenAppNoAppIsStarted() {
        assertNull(LaunchAfterSync.packageToLaunch(withoutApp, GitResult.Success(false), SyncTrigger.ROW))
    }

    @Test
    fun updateAllStartsNoApp() {
        assertNull(LaunchAfterSync.packageToLaunch(withApp, GitResult.Success(false), SyncTrigger.UPDATE_ALL))
        assertNull(LaunchAfterSync.packageToLaunch(withApp, GitResult.Success(true), SyncTrigger.UPDATE_ALL))
    }

    @Test
    fun aShortcutStartsTheChosenAppAfterASuccess() {
        assertEquals(
            "com.notes",
            LaunchAfterSync.packageToLaunch(withApp, GitResult.Success(false), SyncTrigger.SHORTCUT)
        )
    }

    @Test
    fun aShortcutStartsTheChosenAppAlsoAfterAFailure() {
        GitFailure.entries.forEach {
            assertEquals(
                "com.notes",
                LaunchAfterSync.packageToLaunch(withApp, GitResult.Failure(it), SyncTrigger.SHORTCUT)
            )
        }
    }

    @Test
    fun aShortcutWithoutAChosenAppStartsNoApp() {
        assertNull(LaunchAfterSync.packageToLaunch(withoutApp, GitResult.Success(false), SyncTrigger.SHORTCUT))
    }
}
