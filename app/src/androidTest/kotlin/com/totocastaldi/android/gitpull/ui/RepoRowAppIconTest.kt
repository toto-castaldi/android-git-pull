package com.totocastaldi.android.gitpull.ui

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.totocastaldi.android.gitpull.R
import com.totocastaldi.android.gitpull.repo.RepoConfig
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The row shows the icon of the app started after its Sync, a generic icon if it is gone, nothing without app. */
@RunWith(AndroidJUnit4::class)
class RepoRowAppIconTest {
    @get:Rule
    val compose = createComposeRule()

    private val installed = mapOf("com.notes" to "Notes", "com.reader" to "Reader")
    private val lookup = object : AppLookup {
        override fun label(packageName: String): String? = installed[packageName]
        override fun icon(packageName: String): Drawable? =
            if (packageName in installed) ColorDrawable(Color.BLUE) else null
    }
    private val repo = RepoConfig(id = "r", url = "https://h/r.git", folder = "/f/r", launchPackage = "com.notes")
    private var repos by mutableStateOf(listOf(repo))

    private fun showList() {
        compose.setContent {
            CompositionLocalProvider(LocalAppLookup provides lookup) {
                RepoListScreen(
                    RepoListState(loaded = true, repos = repos),
                    hasAllFilesAccess = true,
                    RepoListActions(
                        onAdd = {},
                        onOpenAccessSettings = {},
                        onSyncAll = {},
                        onMessageShown = {},
                        repo = RepoActions(onSync = {}, onEdit = {}, onRemove = {})
                    )
                )
            }
        }
        compose.waitForIdle()
    }

    // The text in the language of the device: the test does not depend on it.
    private fun opens(app: String): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.repo_launch_app_icon, app)

    private fun icon() = compose.onNodeWithTag(TAG_REPO_APP_ICON, useUnmergedTree = true)
    private fun genericIcon() = compose.onNodeWithTag(TAG_REPO_APP_ICON_GENERIC, useUnmergedTree = true)

    @Test
    fun aRowWithAnInstalledAppShowsItsIconBesideTheTexts() {
        showList()

        icon().assertIsDisplayed().assertContentDescriptionEquals(opens("Notes"))
        genericIcon().assertDoesNotExist()
        val row = compose.onNodeWithTag(TAG_REPO).fetchSemanticsNode().boundsInRoot
        val iconBounds = icon().fetchSemanticsNode().boundsInRoot
        val url = compose.onNodeWithText(repo.url, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("Icon $iconBounds outside the row $row", row.contains(iconBounds.center))
        assertTrue("URL $url outside the row $row", url.left >= row.left && url.right <= row.right)
        assertTrue("URL $url under the icon $iconBounds", url.right <= iconBounds.left)
    }

    @Test
    fun aRowWithoutAppShowsNoIcon() {
        repos = listOf(repo.copy(launchPackage = null))
        showList()

        icon().assertDoesNotExist()
        genericIcon().assertDoesNotExist()
    }

    @Test
    fun anAppNoLongerInstalledShowsTheGenericIcon() {
        repos = listOf(repo.copy(launchPackage = "com.gone"))
        showList()

        genericIcon().assertIsDisplayed().assertContentDescriptionEquals(opens("com.gone"))
        icon().assertDoesNotExist()
    }

    @Test
    fun changingOrRemovingTheAppUpdatesTheRow() {
        showList()

        repos = listOf(repo.copy(launchPackage = "com.reader"))
        compose.waitForIdle()
        icon().assertContentDescriptionEquals(opens("Reader"))

        repos = listOf(repo.copy(launchPackage = null))
        compose.waitForIdle()
        icon().assertDoesNotExist()
    }
}
