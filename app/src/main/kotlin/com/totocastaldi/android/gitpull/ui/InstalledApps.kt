package com.totocastaldi.android.gitpull.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import com.totocastaldi.android.gitpull.repo.LaunchableApp
import com.totocastaldi.android.gitpull.repo.LaunchableApps

/** Name and icon of the installed apps, replaceable in the tests of the list. */
interface AppLookup {
    /** The name of the app [packageName], null if it is not installed. */
    fun label(packageName: String): String?

    /** The icon of the app [packageName], null if it is not installed. */
    fun icon(packageName: String): Drawable?
}

/**
 * The installed apps that can be opened from the launcher. The manifest makes them visible with a `<queries>`
 * element limited to the launcher activities, without `QUERY_ALL_PACKAGES` (REQ-SYNC-004).
 */
class InstalledApps(private val context: Context) : AppLookup {
    private val packageManager: PackageManager get() = context.packageManager

    /** The apps the user can choose from, sorted by name. */
    fun launchable(): List<LaunchableApp> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0)).map {
            LaunchableApp(it.activityInfo.packageName, it.loadLabel(packageManager).toString())
        }
        return LaunchableApps.forChoice(apps, context.packageName)
    }

    /** The name of the app [packageName], null if it is not installed. */
    override fun label(packageName: String): String? = runCatching {
        val info = packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        packageManager.getApplicationLabel(info).toString()
    }.getOrNull()

    /** The icon of the app [packageName], null if it is not installed. */
    override fun icon(packageName: String): Drawable? =
        runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()

    /**
     * Starts the app [packageName] with its launcher intent (REQ-SYNC-004); false if it is not installed or cannot
     * be started.
     */
    fun start(packageName: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        return runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }
}
