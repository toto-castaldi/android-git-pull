package com.totocastaldi.android.gitpull.ui

import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.totocastaldi.android.gitpull.repo.RepoConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The floating "Add repository" button never covers the Sync button of a row, not even of the last one. */
@RunWith(AndroidJUnit4::class)
class RepoListLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    private val repos = (1..REPOS).map { RepoConfig(id = "r$it", url = "https://h/r$it.git", folder = "/f/r$it") }

    @Test
    fun theSyncButtonOfTheLastRowIsAboveTheFloatingButtonAndTappable() {
        val synced = mutableListOf<String>()
        compose.setContent {
            RepoListScreen(
                RepoListState(loaded = true, repos = repos),
                hasAllFilesAccess = true,
                RepoListActions(
                    onAdd = {},
                    onEdit = {},
                    onOpenAccessSettings = {},
                    onSync = { synced += it.id },
                    onSyncAll = {},
                    onSummaryShown = {}
                )
            )
        }
        // The last row as far down as the list scrolls: at its end.
        compose.onNodeWithTag(TAG_LIST).performScrollToIndex(repos.lastIndex)
        compose.waitForIdle()

        val fab = compose.onNodeWithTag(TAG_ADD).fetchSemanticsNode().boundsInRoot
        val syncButtons = compose.onAllNodesWithTag(TAG_SYNC).fetchSemanticsNodes()
        val last = syncButtons.maxBy { it.boundsInRoot.bottom }

        assertTrue("Sync ${last.boundsInRoot} under the button $fab", last.boundsInRoot.bottom <= fab.top)
        // A tap in the middle of the last Sync button reaches it.
        compose.onAllNodesWithTag(TAG_SYNC)[syncButtons.indexOf(last)].performTouchInput { click(center) }
        assertEquals(repos.last().id, synced.single())
    }

    private companion object {
        const val REPOS = 8
    }
}
