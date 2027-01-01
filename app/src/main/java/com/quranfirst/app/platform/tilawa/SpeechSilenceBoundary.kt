package com.quranfirst.app.platform.tilawa

/**
 * Evaluates silence on the session audio clock.
 *
 * Position.timeMs is intentionally not used here: Tilawa v6 defines speechMs as
 * the end of the latest decoded speech and audioMs as the advancing audio watermark.
 */
internal object SpeechSilenceBoundary {
    fun reached(
        chunkEndMs: Long,
        speechMs: Long?,
        thresholdMs: Long,
    ): Boolean {
        if (chunkEndMs < 0L || thresholdMs <= 0L) return false
        if (speechMs == null || speechMs < 0L || speechMs > chunkEndMs) return false
        return chunkEndMs - speechMs >= thresholdMs
    }

    fun chunkEndMs(chunkStartMs: Long, sampleCount: Int, sampleRate: Int = 16_000): Long? {
        if (chunkStartMs < 0L || sampleCount <= 0 || sampleRate != 16_000) return null
        val durationMs = sampleCount.toLong() * 1_000L / sampleRate
        return chunkStartMs + durationMs
    }
}
