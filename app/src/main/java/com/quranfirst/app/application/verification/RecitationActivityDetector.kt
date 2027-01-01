package com.quranfirst.app.application.verification

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Conservative, chunk-based activity detector for one explicitly selected ayah.
 *
 * Speech start is a UI signal only. Ayah end additionally requires the final
 * expected Tilawa word to be locked and a sustained low-energy interval.
 * It never evaluates recitation correctness.
 */
internal class RecitationActivityDetector(
    private val speechRmsThreshold: Float = 0.018f,
    private val speechPeakThreshold: Float = 0.05f,
    private val requiredSpeechChunks: Int = 2,
    private val endSilenceMs: Long = 1_200L,
) {
    enum class Signal { NONE, SPEECH_STARTED, AYAH_END_DETECTED }

    private var consecutiveSpeechChunks = 0
    private var speechStarted = false
    private var lastSpeechEndMs: Long? = null
    private var ayahEndDetected = false

    init {
        require(speechRmsThreshold > 0f)
        require(speechPeakThreshold > 0f)
        require(requiredSpeechChunks > 0)
        require(endSilenceMs > 0L)
    }

    /** A locked SDK word position is positive evidence that speech has begun. */
    fun markSpeechStarted(atOffsetMs: Long) {
        speechStarted = true
        lastSpeechEndMs = maxOf(lastSpeechEndMs ?: 0L, atOffsetMs)
    }

    fun accept(
        samples: FloatArray,
        offsetMs: Long,
        currentWordIndex: Int?,
        expectedWordCount: Int,
    ): Signal {
        if (samples.isEmpty() || ayahEndDetected) return Signal.NONE
        require(offsetMs >= 0L)
        require(expectedWordCount > 0)

        var sumSquares = 0.0
        var peak = 0f
        samples.forEach { sample ->
            val magnitude = abs(sample)
            if (magnitude > peak) peak = magnitude
            sumSquares += sample.toDouble() * sample.toDouble()
        }
        val rms = sqrt(sumSquares / samples.size).toFloat()
        val isSpeech = rms >= speechRmsThreshold && peak >= speechPeakThreshold
        val chunkEndMs = offsetMs + samples.size * 1_000L / SAMPLE_RATE_HZ

        if (isSpeech) {
            consecutiveSpeechChunks += 1
            lastSpeechEndMs = chunkEndMs
            if (!speechStarted && consecutiveSpeechChunks >= requiredSpeechChunks) {
                speechStarted = true
                return Signal.SPEECH_STARTED
            }
            return Signal.NONE
        }

        consecutiveSpeechChunks = 0
        val finalWordLocked = currentWordIndex == expectedWordCount
        val lastSpeech = lastSpeechEndMs
        if (
            speechStarted &&
            finalWordLocked &&
            lastSpeech != null &&
            chunkEndMs - lastSpeech >= endSilenceMs
        ) {
            ayahEndDetected = true
            return Signal.AYAH_END_DETECTED
        }
        return Signal.NONE
    }

    private companion object {
        const val SAMPLE_RATE_HZ = 16_000L
    }
}
