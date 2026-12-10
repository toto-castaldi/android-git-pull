package com.totocastaldi.android.gitpull.ui

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.totocastaldi.android.gitpull.R
import kotlin.math.roundToInt

/**
 * The Edit and Remove icons of a row (REQ-REPO-003) and, for a repository with an app, "Add to Home screen"
 * ([onPin] not null, REQ-SYNC-005).
 */
internal class RowActions(val onEdit: () -> Unit, val onRemove: () -> Unit, val onPin: (() -> Unit)? = null)

/** Position of a row: closed, or swiped to the left with its icons shown. */
private enum class RowPosition { CLOSED, OPEN }

/**
 * A row that can be swiped to the left, uncovering the Edit and Remove icons behind it, after "Add to Home screen"
 * when the row has it; [open] says whether they are
 * shown, [onOpenChange] tells when the user opens or closes the row.
 */
@Composable
internal fun SwipeableRow(
    open: Boolean,
    enabled: Boolean,
    onOpenChange: (Boolean) -> Unit,
    actions: RowActions,
    content: @Composable () -> Unit
) {
    val width = if (actions.onPin != null) ACTIONS_WIDTH_WITH_PIN else ACTIONS_WIDTH
    val revealed = with(LocalDensity.current) { width.toPx() }
    val drag = remember { AnchoredDraggableState(if (open) RowPosition.OPEN else RowPosition.CLOSED) }
    SideEffect {
        drag.updateAnchors(
            DraggableAnchors {
                RowPosition.CLOSED at 0f
                RowPosition.OPEN at -revealed
            }
        )
    }
    val target = if (open) RowPosition.OPEN else RowPosition.CLOSED
    LaunchedEffect(target) { if (drag.settledValue != target) drag.animateTo(target) }
    val currentOnOpenChange by rememberUpdatedState(onOpenChange)
    LaunchedEffect(drag) {
        snapshotFlow { drag.settledValue }.collect { currentOnOpenChange(it == RowPosition.OPEN) }
    }
    val offset = if (drag.offset.isNaN()) 0f else drag.offset
    val labels = accessibilityActions(actions)
    Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        if (offset < 0f) ActionIcons(actions, Modifier.matchParentSize())
        Box(
            modifier = Modifier.fillMaxWidth()
                .offset { IntOffset(offset.roundToInt(), 0) }
                .anchoredDraggable(drag, Orientation.Horizontal, enabled = enabled)
                // Without swiping, as with TalkBack, the icons are reached as actions of the row.
                .semantics { customActions = labels }
        ) { content() }
    }
}

/** The icons uncovered by a swipe, aligned to the end of the row. */
@Composable
private fun ActionIcons(actions: RowActions, modifier: Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        actions.onPin?.let { onPin ->
            IconButton(onClick = onPin, modifier = Modifier.testTag(TAG_ADD_TO_HOME)) {
                Icon(
                    painterResource(R.drawable.ic_add_to_home_screen),
                    contentDescription = stringResource(R.string.action_add_to_home)
                )
            }
        }
        IconButton(onClick = actions.onEdit, modifier = Modifier.testTag(TAG_EDIT)) {
            Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.action_edit))
        }
        IconButton(onClick = actions.onRemove, modifier = Modifier.testTag(TAG_REMOVE)) {
            Icon(
                painterResource(R.drawable.ic_delete),
                contentDescription = stringResource(R.string.action_remove),
                tint = MaterialTheme.colorScheme.error
            )
        }
        Spacer(modifier = Modifier.width(ACTIONS_END_PADDING))
    }
}

/** The icons of a row as accessibility actions, in the order they are shown. */
@Composable
private fun accessibilityActions(actions: RowActions): List<CustomAccessibilityAction> {
    val pinLabel = stringResource(R.string.action_add_to_home)
    val editLabel = stringResource(R.string.action_edit)
    val removeLabel = stringResource(R.string.action_remove)
    return listOfNotNull(
        actions.onPin?.let { onPin ->
            CustomAccessibilityAction(pinLabel) {
                onPin()
                true
            }
        },
        CustomAccessibilityAction(editLabel) {
            actions.onEdit()
            true
        },
        CustomAccessibilityAction(removeLabel) {
            actions.onRemove()
            true
        }
    )
}

@Composable
internal fun RemoveDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.remove_title, name)) },
        text = { Text(stringResource(R.string.remove_text)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag(TAG_CONFIRM_REMOVE)) {
                Text(stringResource(R.string.action_remove))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

const val TAG_ADD_TO_HOME = "addToHome"
const val TAG_EDIT = "edit"
const val TAG_REMOVE = "remove"
const val TAG_CONFIRM_REMOVE = "confirmRemove"

/** Width uncovered by swiping a row: two 48 dp icon buttons and their margin. */
private val ACTIONS_WIDTH = 112.dp

/** Width uncovered by swiping a row with "Add to Home screen": three 48 dp icon buttons and their margin. */
private val ACTIONS_WIDTH_WITH_PIN = 160.dp
private val ACTIONS_END_PADDING = 8.dp
