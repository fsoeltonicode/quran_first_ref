package com.quranfirst.app.platform.android.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class Pcm16FloatConverterTest {
    @Test
    fun convertsSignedPcm16ToNormalizedFloat32() {
        val converted = Pcm16FloatConverter.convert(
            shortArrayOf(Short.MIN_VALUE, -16_384, 0, 16_384, Short.MAX_VALUE),
        )

        assertArrayEquals(
            floatArrayOf(-1.0f, -0.5f, 0.0f, 0.5f, 32_767f / 32_768f),
            converted,
            0.000001f,
        )
    }

    @Test
    fun convertsOnlyTheSamplesActuallyRead() {
        val converted = Pcm16FloatConverter.convert(
            shortArrayOf(1_000, 2_000, 3_000, 4_000),
            sampleCount = 2,
        )

        assertEquals(2, converted.size)
        assertArrayEquals(floatArrayOf(1_000f / 32_768f, 2_000f / 32_768f), converted, 0.000001f)
    }

    @Test
    fun rejectsEmptyOrOutOfRangeReadCount() {
        assertThrows(IllegalArgumentException::class.java) {
            Pcm16FloatConverter.convert(shortArrayOf(1), sampleCount = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Pcm16FloatConverter.convert(shortArrayOf(1), sampleCount = 2)
        }
    }
}
