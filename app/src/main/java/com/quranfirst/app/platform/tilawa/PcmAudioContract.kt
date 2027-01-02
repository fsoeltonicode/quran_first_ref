package com.quranfirst.app.platform.tilawa

/** Validates the app-to-SDK PCM boundary before audio reaches the native runtime. */
internal object PcmAudioContract {
    const val SAMPLE_RATE_HZ = 16_000

    fun validate(samples: FloatArray, sampleRate: Int): Boolean {
        if (sampleRate != SAMPLE_RATE_HZ || samples.isEmpty()) return false
        return samples.all { it.isFinite() && it in -1.0f..1.0f }
    }
}
