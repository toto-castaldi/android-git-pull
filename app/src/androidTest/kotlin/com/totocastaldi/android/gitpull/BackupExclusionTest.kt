package com.totocastaldi.android.gitpull

import android.content.pm.ApplicationInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser

/** Configuration and tokens, both under filesDir, stay out of backups and device transfers (REQ-NFR-001). */
@RunWith(AndroidJUnit4::class)
class BackupExclusionTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun backupIsOff() {
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test
    fun extractionRulesExcludeThePrivateFiles() {
        val excluded = mutableMapOf<String, MutableSet<String>>()
        var section = ""
        val parser = context.resources.getXml(R.xml.data_extraction_rules)
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            when (parser.name) {
                "cloud-backup", "device-transfer" -> section = parser.name
                "exclude" -> excluded.getOrPut(section) { mutableSetOf() }.add(parser.getAttributeValue(null, "domain"))
            }
        }

        listOf("cloud-backup", "device-transfer").forEach {
            assertTrue(it, excluded[it].orEmpty().containsAll(listOf("root", "file")))
        }
    }
}
