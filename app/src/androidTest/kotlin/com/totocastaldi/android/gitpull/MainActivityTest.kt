package com.totocastaldi.android.gitpull

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun startsAndShowsTheAppName() {
        compose.onNodeWithText(compose.activity.getString(R.string.app_name)).assertExists()
    }

    @Test
    fun apkContainsTheApacheLicense() {
        val license = compose.activity.assets.open("LICENSE").bufferedReader().use { it.readText() }

        assertTrue(license.contains("Apache License"))
        assertTrue(license.contains("Version 2.0, January 2004"))
    }
}
