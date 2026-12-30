package com.quranfirst.app.platform.android.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundRecoveryReconcilerTest {
    private val targets = setOf("com.example.target")
    private val sessionStarted = 1_000L
    private val now = 20_000L

    private fun event(
        timestamp: Long,
        packageName: String?,
        transition: ForegroundEventTransition = ForegroundEventTransition.FOREGROUND,
    ) = ForegroundRecoveryEvent(timestamp, packageName, transition)

    @Test
    fun targetAppAlreadyForegroundBeforeNextPollIsDetectedFromSessionStart() {
        val observation = ForegroundRecoveryReconciler.reconcile(
            targetPackages = targets,
            sessionStartedAtWallClockMillis = sessionStarted,
            nowWallClockMillis = 100_000_000L,
        ) {
            // Older than the former 24-hour recovery lookback, but still in this session.
            sequenceOf(event(1_500L, "com.example.target"))
        }

        assertEquals(ForegroundRecoveryResult.TARGET_FOREGROUND, observation.result)
        assertEquals("com.example.target", observation.targetPackage)
        assertTrue(observation.canResumeMonitoring)
    }

    @Test
    fun nonTargetAppForegroundIsExplicitlyRecognized() {
        val observation = ForegroundRecoveryReconciler.reconcile(
            targets, sessionStarted, now,
        ) { sequenceOf(event(2_000L, "com.android.launcher")) }

        assertEquals(ForegroundRecoveryResult.NON_TARGET_FOREGROUND, observation.result)
        assertEquals(null, observation.targetPackage)
        assertTrue(observation.canResumeMonitoring)
    }

    @Test
    fun emptyEventStreamIsUnknown() {
        val observation = ForegroundRecoveryReconciler.reconcile(
            targets, sessionStarted, now,
        ) { emptySequence() }

        assertEquals(ForegroundRecoveryResult.UNKNOWN, observation.result)
        assertFalse(observation.canResumeMonitoring)
    }

    @Test
    fun nullEventQueryIsUnknown() {
        val observation = ForegroundRecoveryReconciler.reconcile(
            targets, sessionStarted, now,
        ) { null }

        assertEquals(ForegroundRecoveryResult.UNKNOWN, observation.result)
        assertFalse(observation.canResumeMonitoring)
    }

    @Test
    fun exceptionWhileQueryingEventsIsUnknown() {
        val observation = ForegroundRecoveryReconciler.reconcile(
            targets, sessionStarted, now,
        ) { throw IllegalStateException("UsageStats unavailable") }

        assertEquals(ForegroundRecoveryResult.UNKNOWN, observation.result)
        assertFalse(observation.canResumeMonitoring)
    }

    @Test
    fun exceptionWhileReadingEventsIsUnknown() {
        val observation = ForegroundRecoveryReconciler.reconcile(
            targets, sessionStarted, now,
        ) {
            sequence {
                yield(event(2_000L, "com.example.target"))
                throw IllegalStateException("UsageEvents stream failed")
            }
        }

        assertEquals(ForegroundRecoveryResult.UNKNOWN, observation.result)
        assertFalse(observation.canResumeMonitoring)
    }

    @Test
    fun backgroundTransitionWithoutCurrentForegroundIsUnknown() {
        val observation = ForegroundRecoveryReconciler.reconcile(
            targets, sessionStarted, now,
        ) {
            sequenceOf(
                event(2_000L, "com.example.target"),
                event(3_000L, "com.example.target", ForegroundEventTransition.BACKGROUND),
            )
        }

        assertEquals(ForegroundRecoveryResult.UNKNOWN, observation.result)
        assertFalse(observation.canResumeMonitoring)
    }

    @Test
    fun unknownForegroundMustNeverPermitRunningRecovery() {
        val observation = ForegroundRecoveryObservation.unknown()

        assertEquals(ForegroundRecoveryResult.UNKNOWN, observation.result)
        assertFalse(observation.canResumeMonitoring)
    }

    @Test
    fun blankForegroundPackageAfterTargetEventIsUnknown() {
        val observation = ForegroundRecoveryReconciler.reconcile(
            targets, sessionStarted, now,
        ) {
            sequenceOf(
                event(2_000L, "com.example.target"),
                event(3_000L, "  "),
            )
        }

        assertEquals(ForegroundRecoveryResult.UNKNOWN, observation.result)
        assertFalse(observation.canResumeMonitoring)
    }

    @Test
    fun eventStreamWithoutUsableForegroundTransitionIsUnknown() {
        val observation = ForegroundRecoveryReconciler.reconcile(
            targets, sessionStarted, now,
        ) {
            sequenceOf(event(2_000L, "com.example.target", ForegroundEventTransition.OTHER))
        }

        assertEquals(ForegroundRecoveryResult.UNKNOWN, observation.result)
        assertFalse(observation.canResumeMonitoring)
    }
}
