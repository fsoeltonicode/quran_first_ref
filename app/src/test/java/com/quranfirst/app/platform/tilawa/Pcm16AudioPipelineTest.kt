package com.quranfirst.app.platform.tilawa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Pcm16AudioPipelineTest {
    @Test
    fun convertsSignedPcm16ToNormalizedFloat() {
        val converted = Pcm16ToFloatConverter.convert(
            shortArrayOf(Short.MIN_VALUE, -16_384, 0, 16_384, Short.MAX_VALUE),
        )

        assertEquals(-1.0f, converted[0], 0.0f)
        assertEquals(-0.5f, converted[1], 0.0f)
        assertEquals(0.0f, converted[2], 0.0f)
        assertEquals(0.5f, converted[3], 0.0f)
        assertTrue(converted[4] < 1.0f)
        assertTrue(converted.all { it.isFinite() && it in -1.0f..1.0f })
    }

    @Test
    fun converterHonorsOffsetAndLength() {
        val converted = Pcm16ToFloatConverter.convert(shortArrayOf(100, 200, 300), offset = 1, length = 1)
        assertEquals(1, converted.size)
        assertEquals(200 / 32768.0f, converted.single(), 0.0f)
    }

    @Test
    fun chunkerCombinesPartialReadsIntoExactChunks() {
        val chunker = Pcm16AudioChunker(chunkSamples = 4)
        assertTrue(chunker.append(shortArrayOf(1, 2, 3)).isEmpty())
        val chunks = chunker.append(shortArrayOf(4, 5, 6, 7, 8))
        assertEquals(2, chunks.size)
        assertEquals(listOf(1, 2, 3, 4).map { it / 32768.0f }, chunks[0].toList())
        assertEquals(listOf(5, 6, 7, 8).map { it / 32768.0f }, chunks[1].toList())
    }

    @Test
    fun incompleteTailIsDiscardedAndChunkerCanBeReused() {
        val chunker = Pcm16AudioChunker(chunkSamples = 4)
        chunker.append(shortArrayOf(1, 2, 3))
        assertEquals(3, chunker.finishAndReset())
        assertEquals(0, chunker.finishAndReset())
        val reused = chunker.append(shortArrayOf(9, 8, 7, 6))
        assertEquals(1, reused.size)
        assertEquals(listOf(9, 8, 7, 6).map { it / 32768.0f }, reused.single().toList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidRangeIsRejected() {
        Pcm16ToFloatConverter.convert(shortArrayOf(1, 2), offset = 1, length = 2)
    }
}
