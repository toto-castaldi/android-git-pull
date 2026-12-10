package com.totocastaldi.android.gitpull.shortcut

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.PersistableBundle
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import com.totocastaldi.android.gitpull.R
import com.totocastaldi.android.gitpull.repo.PinnedShortcut
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.ShortcutChange
import com.totocastaldi.android.gitpull.repo.ShortcutPlan
import com.totocastaldi.android.gitpull.ui.InstalledApps

/**
 * The "Sync and open" shortcuts pinned to the Home screen (REQ-SYNC-005). A shortcut has the id of its repository,
 * the name of the repository as label and the icon of the chosen app marked with a sync badge; its intent opens
 * [ShortcutActivity] with the id of the repository only, never a URL or a token. Calls that build icons read the
 * installed apps: they run off the main thread.
 */
class HomeShortcuts(private val context: Context) {
    private val apps = InstalledApps(context)

    /** Asks the launcher to pin the shortcut of [repo], which has an app; false if the launcher cannot pin it. */
    fun requestPin(repo: RepoConfig): Boolean {
        val shortcut = shortcutOf(repo)?.takeIf { ShortcutManagerCompat.isRequestPinShortcutSupported(context) }
        return shortcut != null && ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }

    /**
     * Keeps the pinned shortcuts in step with the [repos]: updates label and icon after a change of name or app,
     * disables the shortcuts of removed repositories or of repositories without an app, enables them again when an
     * app is chosen again.
     */
    fun reconcile(repos: List<RepoConfig>) {
        val pinned = shortcuts(ShortcutManagerCompat.FLAG_MATCH_PINNED).map { it.first }
        val changes = ShortcutPlan.changes(pinned, repos)
        val disabled = changes.filterIsInstance<ShortcutChange.Disable>().map { it.id }
        if (disabled.isNotEmpty()) {
            ShortcutManagerCompat.disableShortcuts(
                context,
                disabled,
                context.getString(R.string.shortcut_unavailable)
            )
        }
        val updated = changes.filterIsInstance<ShortcutChange.Update>().mapNotNull { shortcutOf(it.repo) }
        if (updated.isNotEmpty()) {
            ShortcutManagerCompat.enableShortcuts(context, updated)
            ShortcutManagerCompat.updateShortcuts(context, updated)
        }
        reconcileMenu(repos)
    }

    /**
     * Sets the entries of the menu of the launcher icon (dynamic shortcuts) from the [repos] with an app, in the order
     * of the list and up to the maximum of the launcher, if they changed. A dynamic shortcut has the same id as the
     * pinned one of its repository, so both stay one shortcut with the same label and icon.
     */
    private fun reconcileMenu(repos: List<RepoConfig>) {
        val current = shortcuts(ShortcutManagerCompat.FLAG_MATCH_DYNAMIC).sortedBy { it.second }.map { it.first }
        val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context)
        val entries = ShortcutPlan.menu(current, repos, max) ?: return
        val dynamic = entries.mapIndexedNotNull { rank, repo -> shortcutOf(repo, rank) }
        ShortcutManagerCompat.setDynamicShortcuts(context, dynamic)
    }

    /** The shortcuts of the app that match [flags], with their rank. */
    private fun shortcuts(flags: Int): List<Pair<PinnedShortcut, Int>> =
        ShortcutManagerCompat.getShortcuts(context, flags).map {
            val shortcut = PinnedShortcut(
                it.id,
                it.shortLabel.toString(),
                it.extras?.getString(EXTRA_LAUNCH_APP),
                it.isEnabled
            )
            shortcut to it.rank
        }

    private fun shortcutOf(repo: RepoConfig, rank: Int = 0): ShortcutInfoCompat? {
        val packageName = repo.launchPackage ?: return null
        val intent = Intent(context, ShortcutActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .putExtra(ShortcutActivity.EXTRA_REPO_ID, repo.id)
        val extras = PersistableBundle().apply { putString(EXTRA_LAUNCH_APP, packageName) }
        return ShortcutInfoCompat.Builder(context, repo.id)
            .setShortLabel(repo.name)
            .setLongLabel(repo.name)
            .setIcon(iconOf(packageName))
            .setIntent(intent)
            .setExtras(extras)
            .setRank(rank)
            .build()
    }

    /**
     * The icon of the app [packageName] with a sync badge, as an adaptive bitmap: the layers of an adaptive icon fill
     * it, any other icon sits in its safe zone on a white background; the generic icon if the app is not installed.
     */
    private fun iconOf(packageName: String): IconCompat {
        val size = adaptiveSize()
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        when (val icon = apps.icon(packageName)) {
            is AdaptiveIconDrawable -> {
                icon.background?.drawIn(canvas, 0, size)
                icon.foreground?.drawIn(canvas, 0, size)
            }

            null -> {
                canvas.drawColor(Color.WHITE)
                ContextCompat.getDrawable(context, R.drawable.ic_app_generic)?.mutate()?.apply { setTint(Color.GRAY) }
                    ?.drawIn(canvas, inset(size), size - inset(size))
            }

            else -> {
                canvas.drawColor(Color.WHITE)
                icon.drawIn(canvas, inset(size), size - inset(size))
            }
        }
        drawBadge(canvas, size)
        return IconCompat.createWithAdaptiveBitmap(bitmap)
    }

    /** A sync badge in the lower right part of the safe zone, so that no launcher mask cuts it. */
    private fun drawBadge(canvas: Canvas, size: Int) {
        val radius = size * BADGE_RADIUS
        val center = size * BADGE_CENTER
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BADGE_COLOR }
        canvas.drawCircle(center, center, radius, paint)
        val glyph = (radius * BADGE_GLYPH).toInt()
        val sync = ContextCompat.getDrawable(context, R.drawable.ic_sync)?.mutate() ?: return
        sync.setTint(Color.WHITE)
        sync.setBounds(center.toInt() - glyph, center.toInt() - glyph, center.toInt() + glyph, center.toInt() + glyph)
        sync.draw(canvas)
    }

    /** The size of an adaptive icon (108 dp) for the launcher icons of the device. */
    private fun adaptiveSize(): Int {
        val launcher = context.getSystemService(ActivityManager::class.java).launcherLargeIconSize
        return (launcher * ADAPTIVE_SCALE).toInt()
    }

    private fun Drawable.drawIn(canvas: Canvas, start: Int, end: Int) {
        setBounds(start, start, end, end)
        draw(canvas)
    }

    private fun inset(size: Int) = (size * LEGACY_INSET).toInt()

    private companion object {
        const val EXTRA_LAUNCH_APP = "launchApp"

        /** An adaptive icon is 108 dp, of which the launcher shows the central 72 dp. */
        const val ADAPTIVE_SCALE = 1.5f

        /** A legacy icon fills the central 66 dp of the 108 dp safe zone. */
        const val LEGACY_INSET = 21f / 108f
        const val BADGE_RADIUS = 0.11f

        /** The badge touches the edge of the 66 dp safe circle: 0.5 + (33 / 108 − radius) / √2. */
        const val BADGE_CENTER = 0.638f
        const val BADGE_GLYPH = 0.7f

        /** The primary color of the Material 3 baseline scheme, white glyph on top. */
        const val BADGE_COLOR = 0xFF0B57D0.toInt()
    }
}
