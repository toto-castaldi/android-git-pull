package com.totocastaldi.android.gitpull

import org.junit.Assert.assertEquals
import org.junit.Test

class BuildConfigTest {
    @Test
    fun applicationIdIsTheRecordedOne() {
        // docs/design/configuration.md: applicationId and package base.
        assertEquals("com.totocastaldi.android.gitpull", BuildConfig.APPLICATION_ID)
    }
}
