package com.totocastaldi.android.gitpull.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.totocastaldi.android.gitpull.R
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RowApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where the rows read name and icon of the apps; null means the installed apps of the device. */
val LocalAppLookup = staticCompositionLocalOf<AppLookup?> { null }

/** The app shown in a row and its launcher icon, null if it is not installed. */
private class ShownApp(val app: RowApp, val icon: ImageBitmap?)

/**
 * The launcher icon of the app started after the Sync of [repo] (REQ-REPO-001, REQ-SYNC-004), the generic icon of
 * this app (`ic_app_generic`) if it is no longer installed, nothing if [repo] has no app. Its description names the
 * app.
 */
@Composable
internal fun RowAppIcon(repo: RepoConfig) {
    val packageName = repo.launchPackage ?: return
    val context = LocalContext.current
    val lookup = LocalAppLookup.current ?: remember(context) { InstalledApps(context) }
    val size = with(LocalDensity.current) { ROW_APP_ICON_SIZE.roundToPx() }
    val shown by produceState<ShownApp?>(null, packageName, lookup, size) {
        value = withContext(Dispatchers.Default) {
            RowApp.of(repo, lookup::label)?.let { app ->
                val icon = if (app.installed) lookup.icon(packageName) else null
                ShownApp(app, icon?.toBitmap(size, size)?.asImageBitmap())
            }
        }
    }
    val current = shown
    if (current == null) {
        // The room of the icon while it loads, so that the texts do not move.
        Spacer(modifier = Modifier.size(ROW_APP_ICON_SIZE))
        return
    }
    val description = stringResource(R.string.repo_launch_app_icon, current.app.name)
    val icon = current.icon
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = description,
            modifier = Modifier.size(ROW_APP_ICON_SIZE).testTag(TAG_REPO_APP_ICON)
        )
    } else {
        Icon(
            painter = painterResource(R.drawable.ic_app_generic),
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(ROW_APP_ICON_SIZE).testTag(TAG_REPO_APP_ICON_GENERIC)
        )
    }
}

const val TAG_REPO_APP_ICON = "repoAppIcon"
const val TAG_REPO_APP_ICON_GENERIC = "repoAppIconGeneric"

/** Size of an app icon as the leading or trailing image of a Material 3 list item. */
private val ROW_APP_ICON_SIZE = 40.dp
