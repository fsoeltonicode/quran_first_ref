package com.quranfirst.app.platform.tilawa

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcmAudioContractTest {
    @Test
    fun acceptsNormalizedNonEmptySixteenKilohertzPcm() {
        assertTrue(PcmAudioContract.validate(floatArrayOf(0f, -1f, 1f, 0.25f), 16_000))
    }

    @Test
    fun rejectsEmptyAudioAndUnexpectedSampleRates() {
        assertFalse(PcmAudioContract.validate(floatArrayOf(), 16_000))
        assertFalse(PcmAudioContract.validate(floatArrayOf(0f), 44_100))
        assertFalse(PcmAudioContract.validate(floatArrayOf(0f), 0))
    }

    @Test
    fun rejectsNonFiniteAndOutOfRangeSamples() {
        assertFalse(PcmAudioContract.validate(floatArrayOf(Float.NaN), 16_000))
        assertFalse(PcmAudioContract.validate(floatArrayOf(Float.POSITIVE_INFINITY), 16_000))
        assertFalse(PcmAudioContract.validate(floatArrayOf(Float.NEGATIVE_INFINITY), 16_000))
        assertFalse(PcmAudioContract.validate(floatArrayOf(1.001f), 16_000))
        assertFalse(PcmAudioContract.validate(floatArrayOf(-1.001f), 16_000))
    }
}
