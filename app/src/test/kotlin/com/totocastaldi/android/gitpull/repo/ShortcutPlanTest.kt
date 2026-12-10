package com.totocastaldi.android.gitpull.repo

import org.junit.Assert.assertEquals
import org.junit.Test

/** The decisions of the "Sync and open" shortcuts (REQ-SYNC-005). */
class ShortcutPlanTest {
    private val notes = RepoConfig("a", "https://h/notes.git", null, "/f/notes", launchPackage = "com.notes")
    private val docs = RepoConfig("b", "https://h/docs.git", null, "/f/docs", launchPackage = "com.docs")

    private fun pinned(repo: RepoConfig, enabled: Boolean = true) =
        PinnedShortcut(repo.id, repo.name, repo.launchPackage, enabled)

    @Test
    fun withAccessTheShortcutSynchronizesItsRepositoryAndOpensItsApp() {
        assertEquals(ShortcutStart.Sync(notes, "com.notes"), ShortcutPlan.start("a", listOf(docs, notes), true))
    }

    @Test
    fun withoutAccessNothingIsSynchronizedNorStarted() {
        assertEquals(ShortcutStart.NeedsAccess(notes), ShortcutPlan.start("a", listOf(notes), false))
    }

    @Test
    fun theShortcutOfARemovedRepositoryOrWithoutAppIsUnavailable() {
        assertEquals(ShortcutStart.Unavailable, ShortcutPlan.start("a", listOf(docs), true))
        assertEquals(ShortcutStart.Unavailable, ShortcutPlan.start("a", listOf(notes.copy(launchPackage = null)), true))
        assertEquals(ShortcutStart.Unavailable, ShortcutPlan.start(null, listOf(notes), false))
    }

    @Test
    fun shortcutsInStepAreLeftAlone() {
        val pinned = listOf(pinned(notes), pinned(docs))
        assertEquals(emptyList<ShortcutChange>(), ShortcutPlan.changes(pinned, listOf(notes, docs)))
    }

    @Test
    fun aNewNameOrAppUpdatesTheShortcut() {
        val renamed = notes.copy(customName = "Vault")
        val otherApp = docs.copy(launchPackage = "com.other")
        assertEquals(
            listOf(ShortcutChange.Update(renamed), ShortcutChange.Update(otherApp)),
            ShortcutPlan.changes(listOf(pinned(notes), pinned(docs)), listOf(renamed, otherApp))
        )
    }

    @Test
    fun aRemovedRepositoryOrOneWithoutAppDisablesItsShortcut() {
        assertEquals(
            listOf(ShortcutChange.Disable("a"), ShortcutChange.Disable("b")),
            ShortcutPlan.changes(listOf(pinned(notes), pinned(docs)), listOf(docs.copy(launchPackage = null)))
        )
    }

    @Test
    fun aDisabledShortcutStaysDisabledAndIsEnabledAgainWhenAnAppIsChosen() {
        val disabled = pinned(notes, enabled = false)
        assertEquals(emptyList<ShortcutChange>(), ShortcutPlan.changes(listOf(disabled), emptyList()))
        assertEquals(listOf(ShortcutChange.Update(notes)), ShortcutPlan.changes(listOf(disabled), listOf(notes)))
    }
}
