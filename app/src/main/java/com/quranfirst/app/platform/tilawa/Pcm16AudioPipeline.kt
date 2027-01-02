package com.quranfirst.app.platform.tilawa

/**
 * Converts signed PCM16 samples into the normalized Float32 format required by Tilawa.
 * Conversion is deliberately stateless and performs no gain control or filtering.
 */
internal object Pcm16ToFloatConverter {
    fun convert(samples: ShortArray, offset: Int = 0, length: Int = samples.size - offset): FloatArray {
        require(offset >= 0 && length >= 0 && offset <= samples.size - length)
        return FloatArray(length) { index -> samples[offset + index] / 32768.0f }
    }
}

/**
 * Accumulates arbitrary AudioRecord read sizes into exact 100 ms chunks at 16 kHz.
 * Incomplete tail samples are discarded on finish; they are never padded or fabricated.
 */
internal class Pcm16AudioChunker(
    private val chunkSamples: Int = PcmAudioContract.SAMPLE_RATE_HZ / 10,
) {
    init {
        require(chunkSamples > 0)
    }

    private val pending = ShortArray(chunkSamples)
    private var pendingCount = 0

    fun append(input: ShortArray, offset: Int = 0, length: Int = input.size - offset): List<FloatArray> {
        require(offset >= 0 && length >= 0 && offset <= input.size - length)
        if (length == 0) return emptyList()

        val chunks = mutableListOf<FloatArray>()
        var cursor = offset
        var remaining = length
        while (remaining > 0) {
            val copied = minOf(remaining, chunkSamples - pendingCount)
            input.copyInto(pending, pendingCount, cursor, cursor + copied)
            pendingCount += copied
            cursor += copied
            remaining -= copied

            if (pendingCount == chunkSamples) {
                chunks += Pcm16ToFloatConverter.convert(pending)
                pending.fill(0)
                pendingCount = 0
            }
        }
        return chunks
    }

    /** Discards any incomplete tail and resets the chunker for a new capture session. */
    fun finishAndReset(): Int {
        val discardedSamples = pendingCount
        pending.fill(0)
        pendingCount = 0
        return discardedSamples
    }
}
