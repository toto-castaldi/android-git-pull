package com.totocastaldi.android.gitpull.git

import org.junit.Assert.assertFalse
import org.junit.Test

/** The module boundary of docs/design/modules.md: :git sees neither :app nor the UI framework. */
class ModuleBoundaryTest {
    @Test
    fun appClassesAreNotOnTheClasspath() {
        assertFalse(isOnClasspath("com.totocastaldi.android.gitpull.MainActivity"))
    }

    @Test
    fun composeIsNotOnTheClasspath() {
        assertFalse(isOnClasspath("androidx.compose.runtime.Composer"))
    }

    private fun isOnClasspath(className: String): Boolean =
        runCatching { Class.forName(className, false, javaClass.classLoader) }.isSuccess
}
