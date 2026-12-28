package com.quranfirst.app.platform.android.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FocusAccessTest {
    private val now = 10_000L
    private val window = 5 * 60 * 1000L

    @Test
    fun skipsSamsungLauncherAndReturnsAppOpenedBeforeQuranFirst() {
        val result = selectPreviousExternalForeground(
            events = listOf(
                ForegroundEvent("com.whatsapp", 8_000L),
                ForegroundEvent("com.sec.android.app.launcher", 9_000L),
                ForegroundEvent("com.quranfirst.app", 9_500L),
            ),
            ownPackageName = "com.quranfirst.app",
            homePackageName = "com.sec.android.app.launcher",
            nowMillis = now,
            lookbackMillis = window,
        )

        assertEquals("com.whatsapp", result?.packageName)
        assertEquals(2L, result?.ageSeconds)
    }

    @Test
    fun returnsMostRecentNonLauncherAppBeforeQuranFirst() {
        val result = selectPreviousExternalForeground(
            events = listOf(
                ForegroundEvent("com.whatsapp", 7_000L),
                ForegroundEvent("com.chrome", 8_500L),
                ForegroundEvent("com.sec.android.app.launcher", 9_000L),
                ForegroundEvent("com.quranfirst.app", 9_500L),
            ),
            ownPackageName = "com.quranfirst.app",
            homePackageName = "com.sec.android.app.launcher",
            nowMillis = now,
            lookbackMillis = window,
        )

        assertEquals("com.chrome", result?.packageName)
    }

    @Test
    fun doesNotSelectEventsThatOccurredAfterQuranFirstResumed() {
        val result = selectPreviousExternalForeground(
            events = listOf(
                ForegroundEvent("com.whatsapp", 8_000L),
                ForegroundEvent("com.quranfirst.app", 9_000L),
                ForegroundEvent("com.chrome", 9_500L),
            ),
            ownPackageName = "com.quranfirst.app",
            homePackageName = "com.sec.android.app.launcher",
            nowMillis = now,
            lookbackMillis = window,
        )

        assertEquals("com.whatsapp", result?.packageName)
    }

    @Test
    fun returnsNullWhenQuranFirstResumeEventIsMissing() {
        val result = selectPreviousExternalForeground(
            events = listOf(ForegroundEvent("com.whatsapp", 9_000L)),
            ownPackageName = "com.quranfirst.app",
            homePackageName = "com.sec.android.app.launcher",
            nowMillis = now,
            lookbackMillis = window,
        )

        assertNull(result)
    }

    @Test
    fun returnsNullWhenOnlyLauncherPrecedesQuranFirst() {
        val result = selectPreviousExternalForeground(
            events = listOf(
                ForegroundEvent("com.sec.android.app.launcher", 9_000L),
                ForegroundEvent("com.quranfirst.app", 9_500L),
            ),
            ownPackageName = "com.quranfirst.app",
            homePackageName = "com.sec.android.app.launcher",
            nowMillis = now,
            lookbackMillis = window,
        )

        assertNull(result)
    }
}
