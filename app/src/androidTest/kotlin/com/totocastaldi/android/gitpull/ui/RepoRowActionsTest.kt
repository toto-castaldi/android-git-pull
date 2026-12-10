package com.totocastaldi.android.gitpull.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.totocastaldi.android.gitpull.R
import com.totocastaldi.android.gitpull.repo.RepoConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Actions of a row of the list (US-008): a tap starts its Sync, a swipe to the left shows Edit and Remove. */
@RunWith(AndroidJUnit4::class)
class RepoRowActionsTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repos = listOf(
        RepoConfig(id = "r1", url = "https://h/first.git", folder = "/f/first"),
        RepoConfig(id = "r2", url = "https://h/second.git", folder = "/f/second")
    )
    private val synced = mutableListOf<String>()
    private val edited = mutableListOf<String>()
    private val removed = mutableListOf<String>()
    private val pinned = mutableListOf<String>()
    private var state by mutableStateOf(RepoListState(loaded = true, repos = repos))

    private fun start() = compose.setContent {
        RepoListScreen(
            state,
            hasAllFilesAccess = true,
            RepoListActions(
                onAdd = {},
                onOpenAccessSettings = {},
                onSyncAll = {},
                onMessageShown = {},
                repo = RepoActions(
                    onSync = { synced += it.id },
                    onEdit = { edited += it.id },
                    onRemove = { removed += it.id },
                    onPin = { pinned += it.id }
                )
            )
        )
    }

    private fun row(index: Int) = compose.onAllNodesWithTag(TAG_REPO)[index]

    private fun iconsShown() = compose.onAllNodesWithTag(TAG_EDIT).fetchSemanticsNodes().size

    @Test
    fun aTapStartsTheSyncAndTheRowHasNoSyncButton() {
        start()

        compose.onNodeWithText(context.getString(R.string.action_sync)).assertDoesNotExist()
        row(1).performClick()

        assertEquals(listOf("r2"), synced)
    }

    @Test
    fun aSingleNoteAboveTheRowsExplainsTheActions() {
        start()

        compose.onNodeWithTag(TAG_HINT).assertIsDisplayed()
            .assert(hasText(context.getString(R.string.list_hint)))
        assertEquals(1, compose.onAllNodesWithTag(TAG_HINT).fetchSemanticsNodes().size)
        val hint = compose.onNodeWithTag(TAG_HINT).fetchSemanticsNode().boundsInRoot
        assertTrue(hint.bottom <= row(0).fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun anEmptyListHasNoNote() {
        state = state.copy(repos = emptyList())
        start()

        compose.onNodeWithTag(TAG_HINT).assertDoesNotExist()
    }

    @Test
    fun aTapDuringTheSyncOfTheRowStartsNothing() {
        state = state.copy(syncing = setOf("r1"))
        start()

        row(0).performClick()

        assertTrue(synced.isEmpty())
    }

    @Test
    fun aSwipeToTheLeftShowsTheIconsWithTheirDescriptionsAndASwipeBackHidesThem() {
        start()
        assertEquals(0, iconsShown())

        row(0).swipeRowLeft()

        compose.onNodeWithTag(TAG_EDIT).assertIsDisplayed()
            .assert(hasContentDescription(context.getString(R.string.action_edit)))
        compose.onNodeWithTag(TAG_REMOVE).assertIsDisplayed()
            .assert(hasContentDescription(context.getString(R.string.action_remove)))
        row(0).performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertEquals(0, iconsShown())
    }

    @Test
    fun aTapOnAnOpenRowOnlyHidesTheIconsAndASecondTapSyncs() {
        start()
        row(0).swipeRowLeft()

        row(0).performClick()
        compose.waitForIdle()
        assertEquals(0, iconsShown())
        assertTrue(synced.isEmpty())

        row(0).performClick()
        assertEquals(listOf("r1"), synced)
    }

    @Test
    fun aTapOnAnotherRowHidesTheIconsWithoutSyncing() {
        start()
        row(0).swipeRowLeft()

        row(1).performClick()
        compose.waitForIdle()

        assertEquals(0, iconsShown())
        assertTrue(synced.isEmpty())
    }

    @Test
    fun onlyOneRowAtATimeShowsTheIcons() {
        start()
        row(0).swipeRowLeft()
        row(1).swipeRowLeft()
        compose.waitForIdle()

        assertEquals(1, iconsShown())
        compose.onNodeWithTag(TAG_EDIT).performClick()
        assertEquals(listOf("r2"), edited)
    }

    @Test
    fun editOpensTheFormOfTheRowAndHidesTheIcons() {
        start()
        row(0).swipeRowLeft()

        compose.onNodeWithTag(TAG_EDIT).performClick()
        compose.waitForIdle()

        assertEquals(listOf("r1"), edited)
        assertEquals(0, iconsShown())
        assertTrue(synced.isEmpty())
    }

    @Test
    fun removeAsksForConfirmationAndCancelChangesNothing() {
        start()
        row(1).swipeRowLeft()
        compose.onNodeWithTag(TAG_REMOVE).performClick()

        compose.onNodeWithText(context.getString(R.string.remove_title, "second")).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.action_cancel)).performClick()
        compose.onNodeWithTag(TAG_CONFIRM_REMOVE).assertDoesNotExist()
        assertTrue(removed.isEmpty())

        row(1).swipeRowLeft()
        compose.onNodeWithTag(TAG_REMOVE).performClick()
        compose.onNodeWithTag(TAG_CONFIRM_REMOVE).performClick()
        assertEquals(listOf("r2"), removed)
        assertTrue(synced.isEmpty())
    }

    @Test
    fun whileUpdateAllRunsTheRowsDoNotOpen() {
        state = state.copy(updatingAll = true, waiting = setOf("r1", "r2"))
        start()

        row(0).swipeRowLeft()
        compose.waitForIdle()

        assertEquals(0, iconsShown())
    }

    @Test
    fun addToHomeScreenIsShownOnlyForARepositoryWithAnApp() {
        state = state.copy(repos = listOf(repos[0], repos[1].copy(launchPackage = "com.example.absent")))
        start()

        row(0).swipeRowLeft()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithTag(TAG_ADD_TO_HOME).fetchSemanticsNodes().size)

        row(1).swipeRowLeft()
        compose.onNodeWithTag(TAG_ADD_TO_HOME)
            .assertContentDescriptionEquals(context.getString(R.string.action_add_to_home))
            .performClick()
        assertEquals(listOf("r2"), pinned)
        assertTrue(synced.isEmpty())
    }
}
