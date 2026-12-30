package com.quranfirst.app.domain.verification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AudioChunkTest {
    @Test
    fun acceptsFiniteNormalizedFloat32SamplesAtContractBoundaries() {
        val chunk = AudioChunk(
            sequenceNumber = 0L,
            offsetMs = 0L,
            samples = floatArrayOf(-1.0f, -0.25f, 0.0f, 0.75f, 1.0f),
        )

        assertEquals(0L, chunk.sequenceNumber)
        assertEquals(0L, chunk.offsetMs)
    }

    @Test
    fun rejectsSamplesOutsideNormalizedRange() {
        assertInvalidSamples(-1.0001f)
        assertInvalidSamples(1.0001f)
    }

    @Test
    fun rejectsNonFiniteSamples() {
        assertInvalidSamples(Float.NaN)
        assertInvalidSamples(Float.POSITIVE_INFINITY)
        assertInvalidSamples(Float.NEGATIVE_INFINITY)
    }

    @Test
    fun rejectsEmptyChunks() {
        assertThrows(IllegalArgumentException::class.java) {
            AudioChunk(sequenceNumber = 0L, offsetMs = 0L, samples = floatArrayOf())
        }
    }

    @Test
    fun rejectsNegativeSequenceAndOffset() {
        assertThrows(IllegalArgumentException::class.java) {
            AudioChunk(sequenceNumber = -1L, offsetMs = 0L, samples = floatArrayOf(0.0f))
        }
        assertThrows(IllegalArgumentException::class.java) {
            AudioChunk(sequenceNumber = 0L, offsetMs = -1L, samples = floatArrayOf(0.0f))
        }
    }

    private fun assertInvalidSamples(sample: Float) {
        assertThrows(IllegalArgumentException::class.java) {
            AudioChunk(sequenceNumber = 0L, offsetMs = 0L, samples = floatArrayOf(sample))
        }
    }
}
