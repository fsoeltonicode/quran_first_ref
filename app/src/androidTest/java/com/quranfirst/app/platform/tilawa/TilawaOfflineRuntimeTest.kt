package com.quranfirst.app.platform.tilawa

import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlinx.coroutines.flow.collect
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TilawaOfflineRuntimeTest {
    @Test
    fun initializesPinnedRuntimeFromBundledAssetsWithoutInternetPermission() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        assertFalse(
            "The installed app must not hold INTERNET permission",
            context.packageManager.checkPermission(
                android.Manifest.permission.INTERNET,
                context.packageName,
            ) == PackageManager.PERMISSION_GRANTED,
        )

        val adapter = TilawaSdkAdapter.create(context)
        try {
            assertTrue(
                "Unexpected Tilawa model identity: ${adapter.modelId}",
                adapter.modelId.contains("tilawa-v6-lite-int8", ignoreCase = true),
            )
            assertTrue(
                "Unexpected Tilawa model version: ${adapter.modelVersion}",
                !adapter.modelVersion.isNullOrBlank(),
            )
            assertTrue(
                "Unexpected Tilawa reference identity: ${adapter.capabilities.referenceVersion}",
                adapter.capabilities.referenceVersion.contains("v6-45", ignoreCase = true),
            )
            assertTrue(
                "Runtime should report the lite tier",
                adapter.tier.equals("lite", ignoreCase = true),
            )
        } finally {
            adapter.dispose()
        }
    }

    @Test
    fun freeRecitationAcceptsAudioAndFinishesIdempotently() = runBlocking {
        val adapter = TilawaSdkAdapter.create(
            InstrumentationRegistry.getInstrumentation().targetContext,
        )
        try {
            val session = adapter.startFreeRecitation()
            val observedEvents = mutableListOf<RecitationEvent>()
            val collector = launch {
                session.events.collect { event -> observedEvents += event }
            }

            try {
                yield() // Ensure the event collector is subscribed before the first audio push.
                // Deterministic local silence exercises the PCM push boundary without
                // microphone capture, permissions, network access, or user audio.
                session.pushAudio(FloatArray(4_800), sampleRate = 16_000)

                yield()
                val firstFinish = session.finish()
                val secondFinish = session.finish()
                assertTrue("Repeated finish must return the same drained events", firstFinish == secondFinish)

                var pushRejectedAfterFinish = false
                try {
                    session.pushAudio(FloatArray(160), sampleRate = 16_000)
                } catch (_: Exception) {
                    pushRejectedAfterFinish = true
                }
                assertTrue("Audio must be rejected after finish()", pushRejectedAfterFinish)

                yield()
                assertTrue(
                    "The session event stream should expose the initial capabilities event",
                    observedEvents.any { it is RecitationEvent.Capabilities },
                )
            } finally {
                collector.cancel()
                session.dispose()
            }
        } finally {
            adapter.dispose()
        }
    }

    @Test
    fun memorizationSessionValidatesPassageAndRejectsWorkAfterDispose() = runBlocking {
        val adapter = TilawaSdkAdapter.create(
            InstrumentationRegistry.getInstrumentation().targetContext,
        )
        try {
            var invalidPassageRejected = false
            try {
                adapter.startMemorization(surah = 115, fromAyah = 1, toAyah = 1)
            } catch (_: IllegalArgumentException) {
                invalidPassageRejected = true
            }
            assertTrue("Out-of-range surah must be rejected before reaching the SDK", invalidPassageRejected)

            val session = adapter.startMemorization(surah = 1, fromAyah = 1, toAyah = 7)
            session.pushAudio(FloatArray(4_800), sampleRate = 16_000)
            session.dispose()

            var pushRejectedAfterDispose = false
            try {
                session.pushAudio(FloatArray(160), sampleRate = 16_000)
            } catch (_: Exception) {
                pushRejectedAfterDispose = true
            }
            assertTrue("Audio must be rejected after dispose()", pushRejectedAfterDispose)

            var finishRejectedAfterDispose = false
            try {
                session.finish()
            } catch (_: Exception) {
                finishRejectedAfterDispose = true
            }
            assertTrue("finish() must be rejected after dispose()", finishRejectedAfterDispose)
        } finally {
            adapter.dispose()
        }
    }
}
