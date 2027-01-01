package com.quranfirst.app.platform.tilawa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class AudioCaptureCoordinatorTest {
    @Test
    fun forwardsOnlyCompleteChunksAndReleasesSourceOnStop() {
        val source = FakePcmSource(listOf(shortArrayOf(1, 2, 3), shortArrayOf(4, 5, 6, 7, 8)))
        val received = mutableListOf<FloatArray>()
        val stopped = CountDownLatch(1)
        val coordinator = AudioCaptureCoordinator(
            source = source,
            sink = { synchronized(received) { received += it } },
            onStopped = { stopped.countDown() },
        )

        coordinator.start()
        assertTrue(stopped.await(2, TimeUnit.SECONDS))
        coordinator.stop()

        assertEquals(2, received.size)
        assertEquals(1_600, received.first().size)
        assertEquals(1, source.releaseCount.get())
        assertFalse(coordinator.isRunning)
    }

    @Test
    fun sinkFailureStopsCaptureAndReleasesSource() {
        val source = FakePcmSource(listOf(ShortArray(1_600)))
        val failed = CountDownLatch(1)
        val coordinator = AudioCaptureCoordinator(
            source = source,
            sink = { error("synthetic sink failure") },
            onFailure = { failed.countDown() },
        )

        coordinator.start()
        assertTrue(failed.await(2, TimeUnit.SECONDS))
        assertEquals(1, source.releaseCount.get())
        assertFalse(coordinator.isRunning)
    }

    private class FakePcmSource(reads: List<ShortArray>) : Pcm16AudioSource {
        private val queue = ArrayDeque(reads)
        val releaseCount = AtomicInteger(0)
        @Volatile private var stopped = false

        override fun start() = Unit

        override fun read(target: ShortArray): Int {
            if (stopped) return -1
            val next = synchronized(queue) {
                if (queue.isEmpty()) null else queue.removeFirst()
            } ?: run {
                stopped = true
                return -1
            }
            next.copyInto(target)
            return next.size
        }

        override fun stop() {
            stopped = true
        }

        override fun release() {
            releaseCount.incrementAndGet()
        }
    }
}
