package com.quranfirst.app.platform.tilawa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechSilenceBoundaryTest {
    @Test
    fun silenceThresholdIsMeasuredFromSpeechEndToExclusiveChunkEnd() {
        assertFalse(SpeechSilenceBoundary.reached(chunkEndMs = 1_499, speechMs = 1_200, thresholdMs = 300))
        assertTrue(SpeechSilenceBoundary.reached(chunkEndMs = 1_500, speechMs = 1_200, thresholdMs = 300))
        assertTrue(SpeechSilenceBoundary.reached(chunkEndMs = 1_501, speechMs = 1_200, thresholdMs = 300))
    }

    @Test
    fun missingOrInvalidSpeechTimeNeverTriggersAutomaticEnd() {
        assertFalse(SpeechSilenceBoundary.reached(1_500, null, 300))
        assertFalse(SpeechSilenceBoundary.reached(1_500, -1, 300))
        assertFalse(SpeechSilenceBoundary.reached(1_199, 1_200, 300))
        assertFalse(SpeechSilenceBoundary.reached(1_500, 1_200, 0))
    }

    @Test
    fun chunkEndUsesTheSixteenKilohertzSessionClock() {
        assertEquals(1_500L, SpeechSilenceBoundary.chunkEndMs(1_400, 1_600))
        assertEquals(1_500L, SpeechSilenceBoundary.chunkEndMs(1_400, 1_601))
        assertNull(SpeechSilenceBoundary.chunkEndMs(0, 0))
        assertNull(SpeechSilenceBoundary.chunkEndMs(0, 1_600, sampleRate = 44_100))
    }
}
