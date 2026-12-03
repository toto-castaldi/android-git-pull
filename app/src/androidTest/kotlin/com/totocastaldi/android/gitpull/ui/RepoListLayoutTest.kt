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

/** The floating "Add repository" button never covers a row, not even the last one, whose tap starts its Sync. */
@RunWith(AndroidJUnit4::class)
class RepoListLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    private val repos = (1..REPOS).map { RepoConfig(id = "r$it", url = "https://h/r$it.git", folder = "/f/r$it") }

    @Test
    fun theLastRowIsAboveTheFloatingButtonAndTappable() {
        val synced = mutableListOf<String>()
        compose.setContent {
            RepoListScreen(
                RepoListState(loaded = true, repos = repos),
                hasAllFilesAccess = true,
                RepoListActions(
                    onAdd = {},
                    onOpenAccessSettings = {},
                    onSyncAll = {},
                    onMessageShown = {},
                    repo = RepoActions(onSync = { synced += it.id }, onEdit = {}, onRemove = {})
                )
            )
        }
        // The last row as far down as the list scrolls: at its end (the note above the rows is the first item).
        compose.onNodeWithTag(TAG_LIST).performScrollToIndex(repos.size)
        compose.waitForIdle()

        val fab = compose.onNodeWithTag(TAG_ADD).fetchSemanticsNode().boundsInRoot
        val rows = compose.onAllNodesWithTag(TAG_REPO).fetchSemanticsNodes()
        val last = rows.maxBy { it.boundsInRoot.bottom }

        assertTrue("Row ${last.boundsInRoot} under the button $fab", last.boundsInRoot.bottom <= fab.top)
        // A tap in the middle of the last row reaches it.
        compose.onAllNodesWithTag(TAG_REPO)[rows.indexOf(last)].performTouchInput { click(center) }
        assertEquals(repos.last().id, synced.single())
    }

    private companion object {
        const val REPOS = 8
    }
}
