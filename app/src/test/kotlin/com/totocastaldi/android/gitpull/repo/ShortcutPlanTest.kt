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

    @Test
    fun theMenuListsTheRepositoriesWithAnAppInTheOrderOfTheListUpToTheMaximum() {
        val none = RepoConfig("c", "https://h/none.git", null, "/f/none")
        val third = RepoConfig("d", "https://h/third.git", null, "/f/third", launchPackage = "com.third")
        assertEquals(listOf(docs, notes), ShortcutPlan.menu(emptyList(), listOf(docs, none, notes, third), 2))
        assertEquals(listOf(docs, notes, third), ShortcutPlan.menu(emptyList(), listOf(docs, none, notes, third), 5))
        assertEquals(emptyList<RepoConfig>(), ShortcutPlan.menu(listOf(pinned(notes)), listOf(none), 5))
    }

    @Test
    fun theMenuInStepIsLeftAlone() {
        assertEquals(null, ShortcutPlan.menu(listOf(pinned(notes), pinned(docs)), listOf(notes, docs), 5))
        assertEquals(null, ShortcutPlan.menu(emptyList(), emptyList(), 5))
    }

    @Test
    fun aChangeOfOrderNameOrAppOrAnAddedOrRemovedRepositoryRewritesTheMenu() {
        val current = listOf(pinned(notes), pinned(docs))
        assertEquals(listOf(docs, notes), ShortcutPlan.menu(current, listOf(docs, notes), 5))
        val renamed = notes.copy(customName = "Vault")
        assertEquals(listOf(renamed, docs), ShortcutPlan.menu(current, listOf(renamed, docs), 5))
        val otherApp = docs.copy(launchPackage = "com.other")
        assertEquals(listOf(notes, otherApp), ShortcutPlan.menu(current, listOf(notes, otherApp), 5))
        assertEquals(listOf(notes), ShortcutPlan.menu(current, listOf(notes, docs.copy(launchPackage = null)), 5))
        val third = RepoConfig("d", "https://h/third.git", null, "/f/third", launchPackage = "com.third")
        assertEquals(listOf(notes, docs, third), ShortcutPlan.menu(current, listOf(notes, docs, third), 5))
    }
}
