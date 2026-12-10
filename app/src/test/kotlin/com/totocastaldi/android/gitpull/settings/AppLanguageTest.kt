package com.totocastaldi.android.gitpull.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun noPerAppLocaleIsTheSystemLanguage() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTags(""))
    }

    @Test
    fun englishAndItalianAreRecognizedAlsoWithARegion() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTags("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTags("en-US"))
        assertEquals(AppLanguage.ITALIAN, AppLanguage.fromTags("it"))
        assertEquals(AppLanguage.ITALIAN, AppLanguage.fromTags("it-IT,en"))
    }

    @Test
    fun anotherLanguageIsShownAsTheSystemLanguage() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTags("fr-FR"))
    }

    @Test
    fun theSystemLanguageClearsThePerAppLocale() {
        assertEquals("", AppLanguage.SYSTEM.tag)
    }
}
