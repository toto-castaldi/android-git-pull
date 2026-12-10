package com.totocastaldi.android.gitpull

import android.app.LocaleManager
import android.content.res.Configuration
import android.os.LocaleList
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.totocastaldi.android.gitpull.settings.AppLanguage
import com.totocastaldi.android.gitpull.ui.TAG_MENU
import com.totocastaldi.android.gitpull.ui.TAG_MENU_SETTINGS
import com.totocastaldi.android.gitpull.ui.languageTag
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Settings opened from the ⋮ menu and choice of the per-app language (REQ-SET-001), on the debug app. */
@RunWith(AndroidJUnit4::class)
class SettingsFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val locales = context.getSystemService(LocaleManager::class.java)

    @Before
    fun systemLanguage() = resetLanguage()

    @After
    fun resetLanguage() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            locales.applicationLocales = LocaleList.getEmptyLocaleList()
        }
    }

    @Test
    fun settingsOpenFromTheMenuAndBackReturnsToTheList() {
        openSettings()
        compose.onNodeWithTag(languageTag(AppLanguage.SYSTEM)).assertIsSelected()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

        compose.onNodeWithTag(TAG_MENU).assertExists()
    }

    @Test
    fun italianTranslatesTheInterfaceAndSystemDefaultRestoresIt() {
        openSettings()

        compose.onNodeWithTag(languageTag(AppLanguage.ITALIAN)).performClick()
        compose.waitForIdle()

        assertEquals("it", locales.applicationLocales.toLanguageTags())
        compose.onNodeWithTag(languageTag(AppLanguage.ITALIAN)).assertIsSelected()
        compose.onNodeWithText(italian(R.string.settings_title)).assertExists()
        compose.onNodeWithText(italian(R.string.settings_language)).assertExists()
        compose.onNodeWithText(italian(R.string.action_back)).performClick()
        compose.onNodeWithText(italian(R.string.action_sync_all)).assertExists()

        compose.onNodeWithTag(TAG_MENU).performClick()
        compose.onNodeWithTag(TAG_MENU_SETTINGS).performClick()
        compose.onNodeWithTag(languageTag(AppLanguage.SYSTEM)).performClick()
        compose.waitForIdle()

        assertEquals("", locales.applicationLocales.toLanguageTags())
        compose.onNodeWithTag(languageTag(AppLanguage.SYSTEM)).assertIsSelected()
        compose.onNodeWithText(system(R.string.settings_title)).assertExists()
    }

    private fun openSettings() {
        compose.onNodeWithTag(TAG_MENU).performClick()
        compose.onNodeWithTag(TAG_MENU_SETTINGS).performClick()
        compose.onNodeWithText(system(R.string.settings_title)).assertExists()
    }

    private fun italian(id: Int): String = localized(Locale.ITALIAN, id)

    private fun system(id: Int): String = localized(Locale.getDefault(), id)

    private fun localized(locale: Locale, id: Int): String {
        val configuration = Configuration(context.resources.configuration).apply { setLocale(locale) }
        return context.createConfigurationContext(configuration).getString(id)
    }
}
