package com.quranfirst.app.platform.tilawa

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioRecordingConfiguration
import android.media.AudioRouting
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean

/** Blocking PCM16 source contract; the coordinator owns its complete lifecycle. */
internal interface Pcm16AudioSource {
    fun start()
    fun read(target: ShortArray): Int
    fun stop()
    fun release()
}

/**
 * Foreground-only microphone source. Any focus loss, route change, capture silencing,
 * or input-format change interrupts the session; it never silently resumes on a new route.
 */
internal class LocalMicrophoneSource private constructor(
    private val recorder: AudioRecord,
    context: Context,
    private val onInterruption: (String) -> Unit,
) : Pcm16AudioSource {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val callbackHandler = Handler(Looper.getMainLooper())
    private val released = AtomicBoolean(false)
    private val recordingCallbackRegistered = AtomicBoolean(false)
    private val routingListenerRegistered = AtomicBoolean(false)
    private val focusHeld = AtomicBoolean(false)

    @Volatile
    private var routeBaselineSet = false

    @Volatile
    private var activeDeviceId: Int? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change != AudioManager.AUDIOFOCUS_GAIN) {
            onInterruption("audio focus berubah (kode $change)")
        }
    }

    private val focusRequest = AudioFocusRequest.Builder(
        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE,
    )
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .setAcceptsDelayedFocusGain(false)
        .setOnAudioFocusChangeListener(focusListener, callbackHandler)
        .build()

    private val routingListener = AudioRouting.OnRoutingChangedListener { _ ->
        if (routeBaselineSet) {
            val currentId = runCatching { recorder.routedDevice?.id }.getOrNull()
            val previousId = activeDeviceId
            if (currentId != previousId) {
                onInterruption("rute mikrofon berubah")
            }
        }
    }

    private val recordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>) {
            val config = configs.firstOrNull {
                it.clientAudioSessionId == recorder.audioSessionId
            } ?: return

            configurationProblem(config)?.let {
                onInterruption(it)
                return
            }

            val deviceId = config.audioDevice?.id
            val previousId = activeDeviceId
            if (routeBaselineSet && deviceId != null && previousId != null && deviceId != previousId) {
                onInterruption("perangkat input mikrofon berubah")
            } else if (deviceId != null && previousId == null) {
                activeDeviceId = deviceId
                routeBaselineSet = true
            }
        }
    }

    private fun configurationProblem(config: AudioRecordingConfiguration): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && config.isClientSilenced) {
            return "input mikrofon dibisukan oleh kebijakan audio Android"
        }
        val clientFormat = config.clientFormat
        val deviceFormat = config.format
        val clientMatches =
            clientFormat.sampleRate == PcmAudioContract.SAMPLE_RATE_HZ &&
                clientFormat.channelCount == 1 &&
                clientFormat.encoding == AudioFormat.ENCODING_PCM_16BIT
        val deviceMatches =
            deviceFormat.sampleRate == PcmAudioContract.SAMPLE_RATE_HZ &&
                deviceFormat.channelCount == 1 &&
                deviceFormat.encoding == AudioFormat.ENCODING_PCM_16BIT
        if (!clientMatches || !deviceMatches) {
            return "format input perangkat tidak mendukung mono PCM16 16 kHz tanpa konversi"
        }
        return null
    }

    override fun start() {
        check(!released.get()) { "Microphone source has been released" }
        try {
            val focusResult = audioManager.requestAudioFocus(focusRequest)
            check(focusResult == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                "Audio focus is unavailable; restart the recitation after the interruption"
            }
            focusHeld.set(true)

            audioManager.registerAudioRecordingCallback(recordingCallback, callbackHandler)
            recordingCallbackRegistered.set(true)
            recorder.addOnRoutingChangedListener(routingListener, callbackHandler)
            routingListenerRegistered.set(true)

            check(recorder.state == AudioRecord.STATE_INITIALIZED) { "AudioRecord is not initialized" }
            recorder.startRecording()
            check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                "AudioRecord did not enter recording state"
            }
            val activeConfig = audioManager.activeRecordingConfigurations.firstOrNull {
                it.clientAudioSessionId == recorder.audioSessionId
            } ?: error("Android did not expose the active microphone configuration")
            configurationProblem(activeConfig)?.let { error(it) }
            activeDeviceId = activeConfig.audioDevice?.id ?: recorder.routedDevice?.id
            routeBaselineSet = true
        } catch (error: Throwable) {
            stop()
            release()
            throw error
        }
    }

    override fun read(target: ShortArray): Int {
        check(!released.get()) { "Microphone source has been released" }
        return recorder.read(target, 0, target.size, AudioRecord.READ_BLOCKING)
    }

    override fun stop() {
        if (released.get()) return
        runCatching {
            if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                recorder.stop()
            }
        }
    }

    override fun release() {
        if (!released.compareAndSet(false, true)) return
        if (routingListenerRegistered.compareAndSet(true, false)) {
            runCatching { recorder.removeOnRoutingChangedListener(routingListener) }
        }
        if (recordingCallbackRegistered.compareAndSet(true, false)) {
            runCatching { audioManager.unregisterAudioRecordingCallback(recordingCallback) }
        }
        if (focusHeld.compareAndSet(true, false)) {
            runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
        }
        runCatching { recorder.release() }
    }

    companion object {
        fun create(
            context: Context,
            onInterruption: (String) -> Unit,
        ): LocalMicrophoneSource {
            val sampleRate = PcmAudioContract.SAMPLE_RATE_HZ
            val minBufferBytes = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            check(minBufferBytes > 0) {
                "This device does not support 16 kHz mono PCM16 capture (AudioRecord code $minBufferBytes)"
            }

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
            return LocalMicrophoneSource(recorder, context.applicationContext, onInterruption)
        }
    }
}
