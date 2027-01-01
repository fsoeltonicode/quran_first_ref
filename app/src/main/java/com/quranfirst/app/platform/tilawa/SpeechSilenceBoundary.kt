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
        if (durationMs <= 0L || chunkStartMs > Long.MAX_VALUE - durationMs) return null
        return chunkStartMs + durationMs
    }
}

/**
 * Validates the app-owned audio timeline before chunks are sent to Tilawa.
 *
 * The capture contract is contiguous mono 16 kHz PCM. Millisecond offsets are
 * intentionally compared using the same floor-to-millisecond rule as the SDK
 * integration contract. Any gap, overlap, repeated start, or invalid chunk fails closed.
 */
internal class AudioChunkTimeline {
    private var previousEndSample: Long? = null

    /** Accepts a chunk start in samples and returns its exclusive end in session milliseconds. */
    fun accept(chunkStartSample: Long, sampleCount: Int, sampleRate: Int = 16_000): Long? {
        if (chunkStartSample < 0L || sampleCount <= 0 || sampleRate != 16_000) return null
        if (chunkStartSample > Long.MAX_VALUE - sampleCount.toLong()) return null
        val expectedStart = previousEndSample
        if (expectedStart != null && chunkStartSample != expectedStart) return null
        val endSample = chunkStartSample + sampleCount.toLong()
        if (endSample > Long.MAX_VALUE / 1_000L) return null
        previousEndSample = endSample
        return endSample * 1_000L / sampleRate
    }

    fun reset() {
        previousEndSample = null
    }
}

/**
 * Guards the independent clocks carried by Position events. Equal timestamps are valid:
 * multiple events may describe the same audio instant. A missing optional watermark
 * does not advance that watermark's accepted value.
 */
internal class PositionTimingSequence {
    private var lastTimeMs: Long? = null
    private var lastAudioMs: Long? = null
    private var lastSpeechMs: Long? = null

    fun accept(timing: PositionTiming): Boolean {
        if (timing.timeMs < 0L) return false
        if (regresses(timing.timeMs, lastTimeMs)) return false
        if (timing.audioMs?.let { it < 0L || regresses(it, lastAudioMs) } == true) return false
        if (timing.speechMs?.let { it < 0L || regresses(it, lastSpeechMs) } == true) return false

        val audio = timing.audioMs ?: lastAudioMs
        val speech = timing.speechMs ?: lastSpeechMs
        if (audio != null && speech != null && speech > audio) return false

        lastTimeMs = timing.timeMs
        if (audio != null) lastAudioMs = audio
        if (speech != null) lastSpeechMs = speech
        return true
    }

    fun reset() {
        lastTimeMs = null
        lastAudioMs = null
        lastSpeechMs = null
    }

    private fun regresses(current: Long, previous: Long?): Boolean =
        previous != null && current < previous
}
