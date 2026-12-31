package com.quranfirst.app.platform.android.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.quranfirst.app.application.verification.MicrophoneAudioChunk
import com.quranfirst.app.application.verification.MicrophoneAudioSource
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * User-started, in-memory microphone capture.
 *
 * Audio is read as mono PCM16 at 16 kHz, converted to normalized Float32 and
 * emitted in ordered 100 ms chunks. No file, network, or long-lived audio
 * buffer is created. The consumer owns each emitted FloatArray and clears it
 * after the SDK push completes.
 */
internal class AndroidMicrophoneAudioSource(
    context: Context,
    private val onRecordingStarted: () -> Unit,
    private val onAudioDuration: (Long) -> Unit,
) : MicrophoneAudioSource {
    private val appContext = context.applicationContext
    private val stopRequested = AtomicBoolean(false)
    private val activeRecorder = AtomicReference<AudioRecord?>(null)

    override fun capture(): Flow<MicrophoneAudioChunk> = channelFlow {
        val captureJob = launch(Dispatchers.IO) {
            val pcmBuffer = ShortArray(CHUNK_SAMPLES)
            var recorder: AudioRecord? = null
            try {
                check(!stopRequested.get()) { "Microphone capture was stopped before it started." }
                check(
                    appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED,
                ) { "Microphone permission has not been granted." }

                val minimumBufferBytes = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                check(minimumBufferBytes > 0) { "This device does not support the required microphone format." }

                val createdRecorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minimumBufferBytes, CHUNK_SAMPLES * BYTES_PER_SAMPLE * 2),
                )
                recorder = createdRecorder
                check(createdRecorder.state == AudioRecord.STATE_INITIALIZED) {
                    "Android could not initialize the microphone."
                }
                check(createdRecorder.sampleRate == SAMPLE_RATE_HZ) {
                    "The microphone did not open at the required 16 kHz sample rate."
                }

                activeRecorder.set(createdRecorder)
                if (stopRequested.get()) return@launch
                createdRecorder.startRecording()
                check(createdRecorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    "Android did not start microphone recording."
                }
                onRecordingStarted()

                var sequenceNumber = 0L
                var totalSamples = 0L
                while (currentCoroutineContext().isActive && !stopRequested.get()) {
                    val count = createdRecorder.read(
                        pcmBuffer,
                        0,
                        pcmBuffer.size,
                        AudioRecord.READ_BLOCKING,
                    )
                    when {
                        count > 0 -> {
                            val samples = Pcm16FloatConverter.convert(pcmBuffer, count)
                            val offsetMs = totalSamples * 1_000L / SAMPLE_RATE_HZ
                            try {
                                send(
                                    MicrophoneAudioChunk(
                                        sequenceNumber = sequenceNumber,
                                        offsetMs = offsetMs,
                                        samples = samples,
                                    ),
                                )
                            } catch (failure: Throwable) {
                                samples.fill(0.0f)
                                throw failure
                            }
                            sequenceNumber += 1
                            totalSamples += count
                            onAudioDuration(totalSamples * 1_000L / SAMPLE_RATE_HZ)
                        }
                        stopRequested.get() -> break
                        count == AudioRecord.ERROR_DEAD_OBJECT ->
                            error("The microphone audio device was disconnected.")
                        count == AudioRecord.ERROR_INVALID_OPERATION ->
                            error("Android stopped the microphone unexpectedly.")
                        count < 0 -> error("Microphone read failed with code $count.")
                    }
                }
            } finally {
                pcmBuffer.fill(0)
                recorder?.let { active ->
                    if (active.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        runCatching { active.stop() }
                    }
                    active.release()
                }
                activeRecorder.compareAndSet(recorder, null)
            }
        }

        try {
            captureJob.join()
        } finally {
            // Also unblocks a blocking AudioRecord.read() when the downstream
            // verifier is cancelled or the screen is destroyed.
            stop()
            withContext(NonCancellable) {
                captureJob.cancelAndJoin()
            }
        }
    }

    /**
     * Stops a blocking AudioRecord read. The capture Flow then completes
     * normally, allowing the verifier to drain inference with session.end().
     */
    override fun stop() {
        stopRequested.set(true)
        activeRecorder.get()?.let { recorder ->
            if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                runCatching { recorder.stop() }
            }
        }
    }

    private companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val CHUNK_DURATION_MS = 100
        const val CHUNK_SAMPLES = SAMPLE_RATE_HZ * CHUNK_DURATION_MS / 1_000
        const val BYTES_PER_SAMPLE = 2
    }
}

/** Stateless PCM16-to-Float32 conversion, kept separate for deterministic tests. */
internal object Pcm16FloatConverter {
    fun convert(input: ShortArray, sampleCount: Int = input.size): FloatArray {
        require(sampleCount in 1..input.size)
        return FloatArray(sampleCount) { index ->
            (input[index].toInt() / 32_768f).coerceIn(-1.0f, 1.0f)
        }
    }
}
