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
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        assertTrue(
            "RECORD_AUDIO must be declared for explicit runtime permission flow",
            packageInfo.requestedPermissions?.contains(android.Manifest.permission.RECORD_AUDIO) == true,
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

    @Test
    fun audioIngressHandlesSilenceToneAndSilenceWithStrictPcmValidation() = runBlocking {
        val adapter = TilawaSdkAdapter.create(
            InstrumentationRegistry.getInstrumentation().targetContext,
        )
        try {
            val session = adapter.startFreeRecitation()
            try {
                val timeline = AudioChunkTimeline()
                val allEvents = mutableListOf<RecitationEvent>()
                val silence = FloatArray(1_600)
                val lowAmplitudeTone = FloatArray(1_600) { index ->
                    (sin(2.0 * PI * 440.0 * index / 16_000.0) * 0.1).toFloat()
                }
                val chunks = listOf(silence, lowAmplitudeTone, silence)
                var offsetSamples = 0L
                for (chunk in chunks) {
                    val endMs = timeline.accept(offsetSamples, chunk.size)
                    assertTrue("Test chunks must form a contiguous 16 kHz timeline", endMs != null)
                    allEvents += session.pushAudio(chunk, sampleRate = 16_000)
                    offsetSamples += chunk.size.toLong()
                }

                var wrongRateRejected = false
                try {
                    session.pushAudio(silence, sampleRate = 44_100)
                } catch (_: IllegalArgumentException) {
                    wrongRateRejected = true
                }
                assertTrue("Non-16 kHz audio must be rejected before SDK ingress", wrongRateRejected)

                var nonFiniteRejected = false
                try {
                    session.pushAudio(floatArrayOf(Float.NaN), sampleRate = 16_000)
                } catch (_: IllegalArgumentException) {
                    nonFiniteRejected = true
                }
                assertTrue("Non-finite PCM samples must be rejected", nonFiniteRejected)

                var outOfRangeRejected = false
                try {
                    session.pushAudio(floatArrayOf(1.5f), sampleRate = 16_000)
                } catch (_: IllegalArgumentException) {
                    outOfRangeRejected = true
                }
                assertTrue("Out-of-range PCM samples must be rejected", outOfRangeRejected)

                allEvents += session.finish()
                val timingSequence = PositionTimingSequence()
                allEvents.filterIsInstance<RecitationEvent.Position>().forEach { event ->
                    assertTrue(
                        "Position event clocks must be monotonic and internally consistent: $event",
                        timingSequence.accept(
                            PositionTiming(event.timeMs, event.audioMs, event.speechMs),
                        ),
                    )
                }
            } finally {
                session.dispose()
            }
        } finally {
            adapter.dispose()
        }
    }
}
