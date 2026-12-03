package com.totocastaldi.android.gitpull.repo

import java.text.Collator
import java.util.Locale

/** An installed app that can be opened from the launcher, as the user chooses it (REQ-SYNC-004). */
data class LaunchableApp(val packageName: String, val label: String)

/** Order of the apps in the choice of the app to start after a sync, without Android. */
object LaunchableApps {
    /**
     * [apps] once per package, without [ownPackage] (starting this app again is pointless), sorted by name
     * alphabetically for [locale], then by package.
     */
    fun forChoice(
        apps: List<LaunchableApp>,
        ownPackage: String,
        locale: Locale = Locale.getDefault()
    ): List<LaunchableApp> {
        val collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
        return apps.filter { it.packageName != ownPackage }
            .distinctBy { it.packageName }
            .sortedWith(compareBy(collator) { app: LaunchableApp -> app.label }.thenBy { it.packageName })
    }
}
