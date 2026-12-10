package com.totocastaldi.android.gitpull.settings

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList

/**
 * Language of the interface (REQ-SET-001): the system language, English or Italian. The choice is the per-app
 * language of Android, kept by the framework LocaleManager, so it survives restarts and is the one shown in the
 * system settings of the app; it is not part of the configuration of the repositories.
 */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    ITALIAN("it");

    companion object {
        /** The choice for the per-app locales given as BCP 47 language tags; an unknown language is the system one. */
        fun fromTags(tags: String): AppLanguage {
            val language = tags.split(',').first().trim().substringBefore('-').lowercase()
            return entries.firstOrNull { it != SYSTEM && it.tag == language } ?: SYSTEM
        }
    }
}

/** Reads and sets the per-app language through the framework LocaleManager (no AppCompat). */
class AppLanguageStore(context: Context) {
    private val locales = context.getSystemService(LocaleManager::class.java)

    fun current(): AppLanguage = AppLanguage.fromTags(locales.applicationLocales.toLanguageTags())

    /** Android applies the new language to the whole interface at once, recreating the activity. */
    fun set(language: AppLanguage) {
        locales.applicationLocales = LocaleList.forLanguageTags(language.tag)
    }
}
