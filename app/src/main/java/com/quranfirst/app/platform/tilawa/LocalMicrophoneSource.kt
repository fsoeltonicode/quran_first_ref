package com.quranfirst.app.platform.tilawa

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder

/** Blocking PCM16 source contract; one coordinator owns its full lifecycle. */
internal interface Pcm16AudioSource {
    fun start()
    fun read(target: ShortArray): Int
    fun stop()
    fun release()
}

/** Android microphone source configured for mono signed PCM16 at 16 kHz. */
internal class LocalMicrophoneSource private constructor(
    private val recorder: AudioRecord,
) : Pcm16AudioSource {
    @Volatile
    private var released = false

    override fun start() {
        check(!released) { "Microphone source has been released" }
        check(recorder.state == AudioRecord.STATE_INITIALIZED) { "AudioRecord is not initialized" }
        recorder.startRecording()
        check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
            "AudioRecord did not enter recording state"
        }
    }

    override fun read(target: ShortArray): Int {
        check(!released) { "Microphone source has been released" }
        return recorder.read(target, 0, target.size, AudioRecord.READ_BLOCKING)
    }

    override fun stop() {
        if (released) return
        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
            runCatching { recorder.stop() }
        }
    }

    override fun release() {
        if (released) return
        released = true
        runCatching { recorder.release() }
    }

    companion object {
        fun create(): LocalMicrophoneSource {
            val sampleRate = PcmAudioContract.SAMPLE_RATE_HZ
            val minBufferBytes = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            check(minBufferBytes > 0) { "This device does not support 16 kHz mono PCM16 capture" }

            val chunkBytes = sampleRate / 10 * Short.SIZE_BYTES
            val bufferBytes = maxOf(minBufferBytes, chunkBytes * 2)
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                error("Unable to initialize the microphone")
            }
            return LocalMicrophoneSource(recorder)
        }
    }
}
