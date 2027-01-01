package com.quranfirst.app.platform.tilawa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioTimelineTest {
    @Test
    fun acceptsAdjacentChunksUsingExactSampleOffsets() {
        val timeline = AudioChunkTimeline()

        assertEquals(62L, timeline.accept(chunkStartSample = 0, sampleCount = 1_000))
        assertEquals(125L, timeline.accept(chunkStartSample = 1_000, sampleCount = 1_000))
        assertEquals(225L, timeline.accept(chunkStartSample = 2_000, sampleCount = 1_600))
    }

    @Test
    fun rejectsNegativeRepeatedOverlappingAndOutOfOrderOffsets() {
        val timeline = AudioChunkTimeline()
        assertNull(timeline.accept(chunkStartSample = -1, sampleCount = 1_600))
        assertEquals(100L, timeline.accept(chunkStartSample = 0, sampleCount = 1_600))
        assertNull(timeline.accept(chunkStartSample = 0, sampleCount = 1_600))
        assertNull(timeline.accept(chunkStartSample = 1_599, sampleCount = 1_600))
        assertNull(timeline.accept(chunkStartSample = 800, sampleCount = 1_600))
    }

    @Test
    fun rejectsGapsInvalidLengthsRatesAndOverflow() {
        val timeline = AudioChunkTimeline()
        assertEquals(100L, timeline.accept(0, 1_600))
        assertNull(timeline.accept(3_201, 1_600))
        assertNull(timeline.accept(1, 0))
        assertNull(timeline.accept(1, -1))
        assertNull(timeline.accept(1, 1_600, sampleRate = 44_100))
        assertNull(timeline.accept(Long.MAX_VALUE, 1_600))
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
        val secondEnd = timeline.accept(1_600, 1_600)!!
        val thirdEnd = timeline.accept(3_200, 1_600)!!

        assertFalse(SpeechSilenceBoundary.reached(firstEnd, speechMs = 0, thresholdMs = 300))
        assertFalse(SpeechSilenceBoundary.reached(secondEnd, speechMs = 0, thresholdMs = 300))
        assertTrue(SpeechSilenceBoundary.reached(thirdEnd, speechMs = 0, thresholdMs = 300))
    }
}
