package com.totocastaldi.android.gitpull.repo

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class LaunchableAppsTest {
    @Test
    fun appsAreSortedByNameOncePerPackageWithoutThisApp() {
        val apps = listOf(
            LaunchableApp("com.z", "zeta"),
            LaunchableApp("com.self", "Git Pull"),
            LaunchableApp("com.b", "Beta"),
            LaunchableApp("com.a", "alpha"),
            LaunchableApp("com.b", "Beta (second activity)"),
            LaunchableApp("com.e", "Évolution")
        )

        val sorted = LaunchableApps.forChoice(apps, ownPackage = "com.self", locale = Locale.ENGLISH)

        assertEquals(listOf("com.a", "com.b", "com.e", "com.z"), sorted.map { it.packageName })
    }
}
