package com.quranfirst.app.platform.tilawa

/**
 * Runs a blocking microphone source and forwards complete PCM chunks synchronously.
 * A single producer thread and no intermediate queue provide strict bounded backpressure:
 * the source is not read again until the current chunk has been accepted by the sink.
 */
internal class AudioCaptureCoordinator(
    private val source: Pcm16AudioSource,
    private val sink: (FloatArray) -> Unit,
    private val onStopped: () -> Unit = {},
    private val onFailure: (Throwable) -> Unit = {},
) {
    @Volatile
    private var running = false
    private var worker: Thread? = null
    private val lifecycleLock = Any()

    val isRunning: Boolean
        get() = running

    fun start() = synchronized(lifecycleLock) {
        check(worker == null) { "Capture coordinator can only be started once" }
        source.start()
        running = true
        worker = Thread(::captureLoop, "quran-first-audio-capture").apply {
            isDaemon = true
            start()
        }
    }

    fun requestStop() {
        synchronized(lifecycleLock) {
            running = false
            source.stop()
        }
    }

    fun stop() {
        requestStop()
        val activeWorker = synchronized(lifecycleLock) { worker }
        if (activeWorker != null && activeWorker !== Thread.currentThread()) {
            activeWorker.join(STOP_JOIN_TIMEOUT_MS)
            if (activeWorker.isAlive) {
                source.release()
                activeWorker.join(STOP_JOIN_TIMEOUT_MS)
            }
        } else if (activeWorker == null) {
            source.release()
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
                            if (!running) break
                            check(timeline.accept(nextStartSample, chunk.size) != null) {
                                "Audio capture timeline became discontinuous"
                            }
                            sink(chunk)
                            nextStartSample += chunk.size.toLong()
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
            chunker.finishAndReset()
            runCatching { source.stop() }
            source.release()
            synchronized(lifecycleLock) { worker = null }
            if (failure != null) onFailure(failure) else onStopped()
        }
    }

    companion object {
        private const val READ_BUFFER_SAMPLES = 3_200
        private const val MAX_EMPTY_READS = 50
        private const val STOP_JOIN_TIMEOUT_MS = 1_500L
    }
}
