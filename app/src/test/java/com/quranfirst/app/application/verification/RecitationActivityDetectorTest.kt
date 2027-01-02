package com.quranfirst.app.application.verification

import org.junit.Assert.assertEquals
import org.junit.Test

class RecitationActivityDetectorTest {
    @Test
    fun speechStartsOnlyAfterConsecutiveSpeechChunks() {
        val detector = RecitationActivityDetector()
        val speech = FloatArray(1_600) { 0.12f }
        assertEquals(
            RecitationActivityDetector.Signal.NONE,
            detector.accept(speech, 0L, null, 4),
        )
        assertEquals(
            RecitationActivityDetector.Signal.SPEECH_STARTED,
            detector.accept(speech, 100L, null, 4),
        )
    }

    @Test
    fun silenceBeforeFinalLockedWordDoesNotFinishAyah() {
        val detector = RecitationActivityDetector(endSilenceMs = 300L)
        val speech = FloatArray(1_600) { 0.12f }
        val silence = FloatArray(1_600)
        detector.accept(speech, 0L, null, 4)
        detector.accept(speech, 100L, null, 4)
        assertEquals(
            RecitationActivityDetector.Signal.NONE,
            detector.accept(silence, 200L, 3, 4),
        )
        assertEquals(
            RecitationActivityDetector.Signal.NONE,
            detector.accept(silence, 300L, 3, 4),
        )
    }

    @Test
    fun finalLockedWordPlusSustainedSilenceFinishesAyahOnce() {
        val detector = RecitationActivityDetector(endSilenceMs = 300L)
        val speech = FloatArray(1_600) { 0.12f }
        val silence = FloatArray(1_600)
        detector.accept(speech, 0L, null, 4)
        detector.accept(speech, 100L, null, 4)
        assertEquals(
            RecitationActivityDetector.Signal.NONE,
            detector.accept(silence, 200L, 4, 4),
        )
        assertEquals(
            RecitationActivityDetector.Signal.NONE,
            detector.accept(silence, 300L, 4, 4),
        )
        assertEquals(
            RecitationActivityDetector.Signal.AYAH_END_DETECTED,
            detector.accept(silence, 400L, 4, 4),
        )
        assertEquals(
            RecitationActivityDetector.Signal.NONE,
            detector.accept(silence, 500L, 4, 4),
        )
    }

    @Test
    fun lockedSdkPositionCanStartSessionWhenEnergyGateIsConservative() {
        val detector = RecitationActivityDetector(endSilenceMs = 300L)
        val silence = FloatArray(1_600)
        detector.markSpeechStarted(100L)
        assertEquals(
            RecitationActivityDetector.Signal.NONE,
            detector.accept(silence, 200L, 4, 4),
        )
        // Each chunk is 100 ms. The chunk starting at 300 ms ends at 400 ms,
        // exactly 300 ms after the locked SDK position observed at 100 ms.
        assertEquals(
            RecitationActivityDetector.Signal.AYAH_END_DETECTED,
            detector.accept(silence, 300L, 4, 4),
        )
        assertEquals(
            RecitationActivityDetector.Signal.NONE,
            detector.accept(silence, 400L, 4, 4),
        )
    }

    @Test
    fun quietBackgroundNoiseDoesNotStartSpeech() {
        val detector = RecitationActivityDetector()
        val noise = FloatArray(1_600) { 0.004f }
        repeat(5) { index ->
            assertEquals(
                RecitationActivityDetector.Signal.NONE,
                detector.accept(noise, index * 100L, null, 4),
            )
        }
    }
}
