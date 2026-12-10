package com.totocastaldi.android.gitpull.shortcut

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.totocastaldi.android.gitpull.R
import com.totocastaldi.android.gitpull.repo.FailureReason
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The screen of a "Sync and open" shortcut in each state (REQ-SYNC-005). */
@RunWith(AndroidJUnit4::class)
class ShortcutScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var openApp = 0
    private var close = 0
    private val actions = ShortcutActions(onOpenApp = { openApp++ }, onOpenAccessSettings = {}, onClose = { close++ })

    private fun show(state: ShortcutState) {
        compose.setContent { ShortcutScreen(state, actions) }
        compose.waitForIdle()
    }

    @Test
    fun whileSyncingTheNameAndTheProgressAreShown() {
        show(ShortcutState.Syncing("notes"))
        compose.onNodeWithText("notes").assertIsDisplayed()
        compose.onNodeWithTag(TAG_SHORTCUT_PROGRESS).assertIsDisplayed()
    }

    @Test
    fun afterAFailureTheReasonIsShownAndTheAppOpensOnlyFromTheButton() {
        // A package that is not installed: the button names the package.
        show(ShortcutState.Failed("notes", FailureReason.NETWORK, "com.example.absent"))
        val reason = context.getString(R.string.reason_network)
        compose.onNodeWithText(context.getString(R.string.shortcut_sync_failed, reason)).assertIsDisplayed()
        assertEquals(0, openApp)

        compose.onNodeWithText(context.getString(R.string.shortcut_open_app, "com.example.absent")).performClick()
        assertEquals(1, openApp)
    }

    @Test
    fun withoutAccessTheScreenAsksForIt() {
        show(ShortcutState.NeedsAccess("notes"))
        compose.onNodeWithTag(TAG_SHORTCUT_ACCESS).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.permission_open_settings)).assertIsDisplayed()
    }

    @Test
    fun anUnavailableShortcutSaysSoAndCloses() {
        show(ShortcutState.Unavailable)
        compose.onNodeWithText(context.getString(R.string.shortcut_unavailable)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.action_close)).performClick()
        assertEquals(1, close)
    }

    @Test
    fun anAppThatCannotBeOpenedIsReported() {
        show(ShortcutState.LaunchFailed("notes"))
        compose.onNodeWithText(context.getString(R.string.shortcut_launch_failed, "notes")).assertIsDisplayed()
    }
}
