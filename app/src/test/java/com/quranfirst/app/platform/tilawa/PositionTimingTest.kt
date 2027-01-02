package com.quranfirst.app.platform.tilawa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PositionTimingTest {
    @Test
    fun parsesSessionAudioTimeAndOptionalWatermarksSeparately() {
        val timing = parsePositionTiming(
            """{"type":"position","timeMs":1210,"audioMs":1600,"speechMs":1200}""",
            typedTimeMs = 1210L,
        )

        assertEquals(1210L, timing.timeMs)
        assertEquals(1600L, timing.audioMs)
        assertEquals(1200L, timing.speechMs)
    }

    @Test
    fun missingOrNullWatermarksDisableAutomaticSilenceBoundary() {
        val missing = parsePositionTiming(
            """{"type":"position","timeMs":100}""",
            typedTimeMs = 100L,
        )
        val nulls = parsePositionTiming(
            """{"type":"position","timeMs":100,"audioMs":null,"speechMs":null}""",
            typedTimeMs = 100L,
        )

        assertNull(missing.audioMs)
        assertNull(missing.speechMs)
        assertNull(nulls.audioMs)
        assertNull(nulls.speechMs)
    }

    @Test
    fun negativeOrRegressingValuesAreNotAcceptedAsWatermarks() {
        val timing = parsePositionTiming(
            """{"type":"position","timeMs":-5,"audioMs":-1,"speechMs":-2}""",
            typedTimeMs = -5L,
        )

        assertEquals(0L, timing.timeMs)
        assertNull(timing.audioMs)
        assertNull(timing.speechMs)
    }

    @Test
    fun nonIntegralAndStringWatermarksAreRejected() {
        val timing = parsePositionTiming(
            """{"type":"position","timeMs":10,"audioMs":100.5,"speechMs":"90"}""",
            typedTimeMs = 10L,
        )

        assertNull(timing.audioMs)
        assertNull(timing.speechMs)
    }

    @Test
    fun malformedEventJsonFailsClosedForOptionalTiming() {
        val timing = parsePositionTiming("{not-json", typedTimeMs = 77L)

        assertEquals(77L, timing.timeMs)
        assertNull(timing.audioMs)
        assertNull(timing.speechMs)
    }

    @Test
    fun timingSequenceAcceptsEqualAndAdvancingIndependentClocks() {
        val sequence = PositionTimingSequence()
        assertTrue(sequence.accept(PositionTiming(100, 120, 90)))
        assertTrue(sequence.accept(PositionTiming(100, 140, 90)))
        assertTrue(sequence.accept(PositionTiming(130, 160, 110)))
    }

    @Test
    fun timingSequenceRejectsRegressionOnEachClock() {
        val timeRegression = PositionTimingSequence()
        assertTrue(timeRegression.accept(PositionTiming(100, 120, 90)))
        assertFalse(timeRegression.accept(PositionTiming(99, 130, 95)))

        val audioRegression = PositionTimingSequence()
        assertTrue(audioRegression.accept(PositionTiming(100, 120, 90)))
        assertFalse(audioRegression.accept(PositionTiming(110, 119, 95)))

        val speechRegression = PositionTimingSequence()
        assertTrue(speechRegression.accept(PositionTiming(100, 120, 90)))
        assertFalse(speechRegression.accept(PositionTiming(110, 130, 89)))
    }

    @Test
    fun timingSequenceChecksSpeechAgainstLastKnownAudioWatermark() {
        val sequence = PositionTimingSequence()
        assertTrue(sequence.accept(PositionTiming(100, 120, 90)))
        assertFalse(sequence.accept(PositionTiming(110, null, 121)))
        assertTrue(sequence.accept(PositionTiming(110, 140, 121)))
        sequence.reset()
        assertTrue(sequence.accept(PositionTiming(0, 0, 0)))
    }
}
