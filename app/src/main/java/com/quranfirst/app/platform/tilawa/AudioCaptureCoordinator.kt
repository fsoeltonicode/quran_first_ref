package com.quranfirst.app.platform.tilawa

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Runs one blocking source reader and forwards complete PCM chunks synchronously.
 * There is no intermediate queue: the next source read cannot occur until the sink
 * accepts the current chunk, so backpressure is strictly bounded.
 */
internal class AudioCaptureCoordinator(
    private val source: Pcm16AudioSource,
    private val sink: (FloatArray) -> Unit,
    private val onStopped: (incompleteTailSamples: Int) -> Unit = {},
    private val onFailure: (Throwable) -> Unit = {},
) {
    @Volatile
    private var running = false

    private var worker: Thread? = null
    private val lifecycleLock = Any()
    private val sourceStopSent = AtomicBoolean(false)
    private val sourceReleaseSent = AtomicBoolean(false)
    private val requestedFailure = AtomicReference<Throwable?>(null)

    val isRunning: Boolean
        get() = running

    fun start() = synchronized(lifecycleLock) {
        check(worker == null) { "Capture coordinator can only be started once" }
        try {
            source.start()
            running = true
            val captureThread = Thread(::captureLoop, "quran-first-audio-capture").apply {
                isDaemon = true
            }
            // Publish the worker before starting it; a very short read/error must not
            // race the assignment and leave a stale, already-terminated worker reference.
            worker = captureThread
            captureThread.start()
        } catch (error: Throwable) {
            running = false
            stopSourceOnce()
            releaseSourceOnce()
            throw error
        }
    }

    /** Non-blocking; the caller must follow with stop() on a background thread. */
    fun requestStop(reason: Throwable? = null) {
        if (reason != null) requestedFailure.compareAndSet(null, reason)
        running = false
    }

    /**
     * Coordinates the blocking AudioRecord stop away from the UI thread, joins the
     * producer, and uses one atomic release gate shared with the worker's finally block.
     */
    fun stop() {
        requestStop()
        val activeWorker = synchronized(lifecycleLock) { worker }
        stopSourceOnce()

        if (activeWorker != null && activeWorker !== Thread.currentThread()) {
            activeWorker.join(STOP_JOIN_TIMEOUT_MS)
            if (activeWorker.isAlive) {
                // Last-resort unblock after the bounded join; release remains exactly-once.
                releaseSourceOnce()
                activeWorker.join(STOP_JOIN_TIMEOUT_MS)
            }
        }
        releaseSourceOnce()
    }

    private fun stopSourceOnce() {
        if (sourceStopSent.compareAndSet(false, true)) {
            runCatching { source.stop() }
        }
    }

    private fun releaseSourceOnce() {
        if (sourceReleaseSent.compareAndSet(false, true)) {
            runCatching { source.release() }
        }
    }

    private fun captureLoop() {
        val chunker = Pcm16AudioChunker()
        val timeline = AudioChunkTimeline()
        val readBuffer = ShortArray(READ_BUFFER_SAMPLES)
        var nextStartSample = 0L
        var consecutiveEmptyReads = 0
        var failure: Throwable? = null

        try {
            while (running) {
                val count = source.read(readBuffer)
                if (!running) break
                when {
                    count > 0 -> {
                        consecutiveEmptyReads = 0
                        val chunks = chunker.append(readBuffer, 0, count)
                        for (chunk in chunks) {
                            try {
                                if (!running) break
                                check(timeline.accept(nextStartSample, chunk.size) != null) {
                                    "Audio capture timeline became discontinuous"
                                }
                                sink(chunk)
                                nextStartSample += chunk.size.toLong()
                            } finally {
                                // Clear even if cancellation happens before this chunk is pushed.
                                chunk.fill(0f)
                            }
                        }
                    }
                    count == 0 -> {
                        consecutiveEmptyReads += 1
                        check(consecutiveEmptyReads <= MAX_EMPTY_READS) {
                            "Microphone returned too many empty reads"
                        }
                    }
                    else -> error("Microphone read failed (AudioRecord code $count)")
                }
            }
        } catch (error: Throwable) {
            failure = error
        } finally {
            running = false
            val incompleteTailSamples = chunker.finishAndReset()
            readBuffer.fill(0)
            stopSourceOnce()
            releaseSourceOnce()
            synchronized(lifecycleLock) { worker = null }

            val terminalFailure = failure ?: requestedFailure.get()
            if (terminalFailure != null) {
                val surfacedFailure = if (incompleteTailSamples > 0) {
                    IllegalStateException(
                        "${terminalFailure.message ?: "Audio capture interrupted"}; " +
                            "$incompleteTailSamples trailing samples were not submitted as an incomplete chunk",
                        terminalFailure,
                    )
                } else {
                    terminalFailure
                }
                onFailure(surfacedFailure)
            } else {
                onStopped(incompleteTailSamples)
            }
        }
    }

    companion object {
        private const val READ_BUFFER_SAMPLES = 3_200
        private const val MAX_EMPTY_READS = 50
        private const val STOP_JOIN_TIMEOUT_MS = 1_500L
    }
}
