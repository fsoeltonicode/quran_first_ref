package com.quranfirst.app.platform.android.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FocusAccessTest {
    private val now = 10_000L
    private val window = 5 * 60 * 1000L
    private val targets = setOf("com.sample.reader", "com.sample.maps")

    @Test
    fun returnsMostRecentSelectedTargetBeforeQuranFirstResumes() {
        val result = selectPreviousSelectedTargetForeground(
            events = listOf(
                ForegroundEvent("com.sample.reader", 7_000L),
                ForegroundEvent("com.sample.maps", 8_500L),
                ForegroundEvent("com.sec.android.app.launcher", 9_000L),
                ForegroundEvent("com.quranfirst.app", 9_500L),
            ),
            ownPackageName = "com.quranfirst.app",
            targetPackages = targets,
            nowMillis = now,
            lookbackMillis = window,
        )

        assertEquals("com.sample.maps", result?.packageName)
        assertEquals(1L, result?.ageSeconds)
    }

    @Test
    fun ignoresMoreRecentUnselectedAppsAndSystemScreens() {
        val result = selectPreviousSelectedTargetForeground(
            events = listOf(
                ForegroundEvent("com.sample.reader", 7_000L),
                ForegroundEvent("com.android.settings", 8_700L),
                ForegroundEvent("com.sec.android.app.launcher", 9_000L),
                ForegroundEvent("com.quranfirst.app", 9_500L),
            ),
            ownPackageName = "com.quranfirst.app",
            targetPackages = targets,
            nowMillis = now,
            lookbackMillis = window,
        )

        assertEquals("com.sample.reader", result?.packageName)
    }

    @Test
    fun doesNotReturnAnUnselectedAppWhenNoTargetWasUsed() {
        val result = selectPreviousSelectedTargetForeground(
            events = listOf(
                ForegroundEvent("com.android.settings", 8_700L),
                ForegroundEvent("com.sec.android.app.launcher", 9_000L),
                ForegroundEvent("com.quranfirst.app", 9_500L),
            ),
            ownPackageName = "com.quranfirst.app",
            targetPackages = targets,
            nowMillis = now,
            lookbackMillis = window,
        )

        assertNull(result)
    }

    @Test
    fun doesNotSelectTargetEventsThatOccurredAfterQuranFirstResumed() {
        val result = selectPreviousSelectedTargetForeground(
            events = listOf(
                ForegroundEvent("com.sample.reader", 8_000L),
                ForegroundEvent("com.quranfirst.app", 9_000L),
                ForegroundEvent("com.sample.maps", 9_500L),
            ),
            ownPackageName = "com.quranfirst.app",
            targetPackages = targets,
            nowMillis = now,
            lookbackMillis = window,
        )

        assertEquals("com.sample.reader", result?.packageName)
    }

    @Test
    fun returnsNullWhenQuranFirstResumeEventIsMissing() {
        val result = selectPreviousSelectedTargetForeground(
            events = listOf(ForegroundEvent("com.sample.reader", 9_000L)),
            ownPackageName = "com.quranfirst.app",
            targetPackages = targets,
            nowMillis = now,
            lookbackMillis = window,
        )

        assertNull(result)
    }

    @Test
    fun returnsNullWhenNoTargetPackagesAreSelected() {
        val result = selectPreviousSelectedTargetForeground(
            events = listOf(
                ForegroundEvent("com.sample.reader", 9_000L),
                ForegroundEvent("com.quranfirst.app", 9_500L),
            ),
            ownPackageName = "com.quranfirst.app",
            targetPackages = emptySet(),
            nowMillis = now,
            lookbackMillis = window,
        )

        assertNull(result)
    }
}
