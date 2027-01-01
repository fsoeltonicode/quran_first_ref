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
        val source = FakePcmSource(listOf(shortArrayOf(1, 2, 3), ShortArray(1_597)))
        val received = mutableListOf<FloatArray>()
        val chunkReceived = CountDownLatch(1)
        val stopped = CountDownLatch(1)
        val coordinator = AudioCaptureCoordinator(
            source = source,
            sink = {
                synchronized(received) { received += it }
                chunkReceived.countDown()
            },
            onStopped = { stopped.countDown() },
        )

        coordinator.start()
        assertTrue(chunkReceived.await(2, TimeUnit.SECONDS))
        coordinator.stop()
        assertTrue(stopped.await(2, TimeUnit.SECONDS))

        assertEquals(1, received.size)
        assertEquals(1_600, received.first().size)
        assertEquals(1, source.releaseCount.get())
        assertEquals(1, source.stopCount.get())
        assertFalse(coordinator.isRunning)
    }

    @Test
    fun repeatedStopAndRequestStopReleaseTheSourceExactlyOnce() {
        val source = FakePcmSource(emptyList())
        val coordinator = AudioCaptureCoordinator(source = source, sink = {})
        coordinator.start()

        coordinator.requestStop()
        coordinator.stop()
        coordinator.stop()

        assertEquals(1, source.stopCount.get())
        assertEquals(1, source.releaseCount.get())
        assertFalse(coordinator.isRunning)
    }


    @Test
    fun clearsFloatChunkAfterSynchronousSinkReturnsAndReportsIncompleteTail() {
        val tailRead = CountDownLatch(1)
        val source = FakePcmSource(
            reads = listOf(ShortArray(1_600), shortArrayOf(7, 8, 9)),
            onRead = { readIndex -> if (readIndex == 1) tailRead.countDown() },
        )
        val received = java.util.concurrent.atomic.AtomicReference<FloatArray?>()
        val chunkReceived = CountDownLatch(1)
        val stopped = CountDownLatch(1)
        val incompleteTail = AtomicInteger(-1)
        val coordinator = AudioCaptureCoordinator(
            source = source,
            sink = { chunk ->
                received.set(chunk)
                chunkReceived.countDown()
            },
            onStopped = { tail ->
                incompleteTail.set(tail)
                stopped.countDown()
            },
        )

        coordinator.start()
        assertTrue(chunkReceived.await(2, TimeUnit.SECONDS))
        // Ensure the worker has consumed the trailing samples before requesting stop;
        // otherwise the test races the next read and cannot assert the discarded tail.
        assertTrue(tailRead.await(2, TimeUnit.SECONDS))
        coordinator.stop()
        assertTrue(stopped.await(2, TimeUnit.SECONDS))

        assertTrue(received.get()!!.all { it == 0.0f })
        assertEquals(3, incompleteTail.get())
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
        assertEquals(1, source.stopCount.get())
        assertEquals(1, source.releaseCount.get())
        assertFalse(coordinator.isRunning)
    }

    private class FakePcmSource(
        reads: List<ShortArray>,
        private val onRead: (readIndex: Int) -> Unit = {},
    ) : Pcm16AudioSource {
        private val queue = ArrayDeque(reads)
        private var readCount = 0
        private val stopSignal = CountDownLatch(1)
        val releaseCount = AtomicInteger(0)
        val stopCount = AtomicInteger(0)
        private val released = java.util.concurrent.atomic.AtomicBoolean(false)

        override fun start() = Unit

        override fun read(target: ShortArray): Int {
            val nextWithIndex = synchronized(queue) {
                if (queue.isEmpty()) null else queue.removeFirst() to readCount++
            }
            if (nextWithIndex == null) {
                stopSignal.await(2, TimeUnit.SECONDS)
                return -1
            }
            val (next, readIndex) = nextWithIndex
            onRead(readIndex)
            next.copyInto(target)
            return next.size
        }

        override fun stop() {
            stopCount.incrementAndGet()
            stopSignal.countDown()
        }

        override fun release() {
            if (released.compareAndSet(false, true)) releaseCount.incrementAndGet()
            stopSignal.countDown()
        }
    }
}
