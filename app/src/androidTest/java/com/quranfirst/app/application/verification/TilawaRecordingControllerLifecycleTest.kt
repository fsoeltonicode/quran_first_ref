package com.quranfirst.app.application.verification

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.quranfirst.app.data.verification.TilawaLocalAssetBundle
import com.quranfirst.app.domain.verification.AudioChunk
import com.quranfirst.app.domain.verification.LocalRecitationVerifier
import com.quranfirst.app.domain.verification.VerificationEvent
import com.quranfirst.app.domain.verification.VerificationRequest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TilawaRecordingControllerLifecycleTest {

    @Test
    fun foregroundInterruptionCancelsCaptureWithoutTerminalAssessment() = runBlocking {
        val captureStarted = CompletableDeferred<Unit>()
        val captureFinished = CompletableDeferred<Unit>()
        val disposed = CompletableDeferred<Unit>()
        val terminalProduced = AtomicBoolean(false)
        val sourceReference = AtomicReference<BlockingAudioSource?>()
        val states = CopyOnWriteArrayList<TilawaRecordingState>()

        val verifier = object : LocalRecitationVerifier {
            override fun evaluate(
                request: VerificationRequest,
                audio: Flow<AudioChunk>,
            ): Flow<VerificationEvent> = flow {
                audio.collect { }
                terminalProduced.set(true)
            }
        }
        val controller = TilawaRecordingController(
            verifier = verifier,
            audioSourceFactory = { onRecordingStarted, _ ->
                BlockingAudioSource(onRecordingStarted, captureStarted, captureFinished)
                    .also(sourceReference::set)
            },
            referenceChecksumSha256 = TilawaLocalAssetBundle.REFERENCE_SHA256,
            disposeVerifier = { disposed.complete(Unit) },
            onStateChanged = { states.add(it) },
        )

        try {
            withContext(Dispatchers.Main) {
                controller.start(
                    surah = 1,
                    ayahNumber = 1,
                    canonicalAyahOrder = 1,
                    expectedWordCount = 4,
                )
            }
            withTimeout(5_000) { captureStarted.await() }

            withContext(Dispatchers.Main) { controller.interrupt() }
            withTimeout(5_000) { captureFinished.await() }

            assertTrue(states.any { it is TilawaRecordingState.Cancelled })
            assertFalse(terminalProduced.get())
            assertTrue(sourceReference.get()?.stopped?.get() == true)
        } finally {
            withContext(Dispatchers.Main) { controller.close() }
            withTimeout(5_000) { disposed.await() }
        }
    }

    private class BlockingAudioSource(
        private val onRecordingStarted: () -> Unit,
        private val captureStarted: CompletableDeferred<Unit>,
        private val captureFinished: CompletableDeferred<Unit>,
    ) : MicrophoneAudioSource {
        val stopped = AtomicBoolean(false)

        override fun capture(): Flow<MicrophoneAudioChunk> = flow {
            try {
                onRecordingStarted()
                captureStarted.complete(Unit)
                emit(
                    MicrophoneAudioChunk(
                        sequenceNumber = 0,
                        offsetMs = 0,
                        samples = FloatArray(1_600),
                    ),
                )
                awaitCancellation()
            } finally {
                captureFinished.complete(Unit)
            }
        }

        override fun stop() {
            stopped.set(true)
        }
    }
}
