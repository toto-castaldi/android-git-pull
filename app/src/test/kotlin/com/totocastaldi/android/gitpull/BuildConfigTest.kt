package com.totocastaldi.android.gitpull

import org.junit.Assert.assertEquals
import org.junit.Test

class BuildConfigTest {
    @Test
    fun applicationIdIsTheRecordedOne() {
        // docs/design/configuration.md: the release keeps the package base as applicationId, the debug build adds
        // the suffix ".debug" so that it installs beside the official app (TEC-004).
        val expected = when (BuildConfig.BUILD_TYPE) {
            "debug" -> "com.totocastaldi.android.gitpull.debug"
            else -> "com.totocastaldi.android.gitpull"
        }
        assertEquals(expected, BuildConfig.APPLICATION_ID)
    }
}
