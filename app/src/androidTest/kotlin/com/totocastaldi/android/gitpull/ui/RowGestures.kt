package com.totocastaldi.android.gitpull.ui

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft

/** Swipes the row to the left, uncovering its Edit and Remove icons (REQ-REPO-003). */
fun SemanticsNodeInteraction.swipeRowLeft(): SemanticsNodeInteraction = performTouchInput { swipeLeft() }

/** Opens the edit form of the only repository of the list, through the Edit icon of its row. */
fun SemanticsNodeInteractionsProvider.editTheRepo() {
    onNodeWithTag(TAG_REPO).swipeRowLeft()
    onNodeWithTag(TAG_EDIT).performClick()
}

/** Asks to remove the only repository of the list, through the Remove icon of its row. */
fun SemanticsNodeInteractionsProvider.removeTheRepo() {
    onNodeWithTag(TAG_REPO).swipeRowLeft()
    onNodeWithTag(TAG_REMOVE).performClick()
}
