package com.quranfirst.app.platform.tilawa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioTimelineTest {
    @Test
    fun acceptsAdjacentHundredMillisecondChunks() {
        val timeline = AudioChunkTimeline()

        assertEquals(100L, timeline.accept(chunkStartMs = 0, sampleCount = 1_600))
        assertEquals(200L, timeline.accept(chunkStartMs = 100, sampleCount = 1_600))
        assertEquals(300L, timeline.accept(chunkStartMs = 200, sampleCount = 1_600))
    }

    @Test
    fun rejectsNegativeRepeatedOverlappingAndOutOfOrderOffsets() {
        val timeline = AudioChunkTimeline()
        assertNull(timeline.accept(chunkStartMs = -1, sampleCount = 1_600))
        assertEquals(100L, timeline.accept(chunkStartMs = 0, sampleCount = 1_600))
        assertNull(timeline.accept(chunkStartMs = 0, sampleCount = 1_600))
        assertNull(timeline.accept(chunkStartMs = 99, sampleCount = 1_600))
        assertNull(timeline.accept(chunkStartMs = 50, sampleCount = 1_600))
    }

    @Test
    fun rejectsGapsInvalidLengthsRatesAndOverflow() {
        val timeline = AudioChunkTimeline()
        assertEquals(100L, timeline.accept(0, 1_600))
        assertNull(timeline.accept(201, 1_600))
        assertNull(SpeechSilenceBoundary.chunkEndMs(0, 0))
        assertNull(SpeechSilenceBoundary.chunkEndMs(0, -1))
        assertNull(SpeechSilenceBoundary.chunkEndMs(0, 1_600, sampleRate = 44_100))
        assertNull(SpeechSilenceBoundary.chunkEndMs(Long.MAX_VALUE, 1_600))
        assertNull(SpeechSilenceBoundary.chunkEndMs(0, 1))
    }

    @Test
    fun resetStartsANewAudioTimeline() {
        val timeline = AudioChunkTimeline()
        assertEquals(100L, timeline.accept(0, 1_600))
        timeline.reset()
        assertEquals(100L, timeline.accept(0, 1_600))
    }

    @Test
    fun silenceBoundaryUsesAdjacentChunkEndAndSpeechWatermark() {
        val timeline = AudioChunkTimeline()
        val firstEnd = timeline.accept(0, 1_600)!!
        val secondEnd = timeline.accept(firstEnd, 1_600)!!
        val thirdEnd = timeline.accept(secondEnd, 1_600)!!

        assertFalse(SpeechSilenceBoundary.reached(firstEnd, speechMs = 0, thresholdMs = 300))
        assertFalse(SpeechSilenceBoundary.reached(secondEnd, speechMs = 0, thresholdMs = 300))
        assertTrue(SpeechSilenceBoundary.reached(thirdEnd, speechMs = 0, thresholdMs = 300))
    }
}
