package com.quranfirst.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.quranfirst.app.platform.tilawa.AudioCaptureCoordinator
import com.quranfirst.app.platform.tilawa.LocalMicrophoneSource
import com.quranfirst.app.platform.tilawa.RecitationSessionAdapter
import com.quranfirst.app.platform.tilawa.TilawaSdkAdapter
import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executors

/** Minimal foreground-only microphone integration surface for Stage 3. */
class MainActivity : Activity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val setupExecutor = Executors.newSingleThreadExecutor()
    private val captureLock = Any()

    @Volatile
    private var isForeground = false

    @Volatile
    private var adapter: TilawaSdkAdapter? = null

    @Volatile
    private var session: RecitationSessionAdapter? = null

    @Volatile
    private var capture: AudioCaptureCoordinator? = null

    private lateinit var status: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }
        status = TextView(this).apply {
            text = "Quran First\nMikrofon belum diaktifkan."
            textSize = 18f
            gravity = Gravity.CENTER
        }
        startButton = Button(this).apply {
            text = "Mulai Tilawah"
            setOnClickListener { requestMicrophoneAndStart() }
        }
        stopButton = Button(this).apply {
            text = "Berhenti"
            isEnabled = false
            setOnClickListener { stopCapture("Sesi dihentikan pengguna.") }
        }
        content.addView(status)
        content.addView(startButton)
        content.addView(stopButton)
        setContentView(content)
    }

    override fun onResume() {
        super.onResume()
        isForeground = true
    }

    override fun onPause() {
        isForeground = false
        stopCapture("Mikrofon dihentikan karena aplikasi tidak lagi berada di foreground.")
        super.onPause()
    }

    override fun onStop() {
        isForeground = false
        stopCapture("Mikrofon dihentikan karena aplikasi meninggalkan layar aktif.")
        super.onStop()
    }

    override fun onDestroy() {
        isForeground = false
        capture?.requestStop()
        setupExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun requestMicrophoneAndStart() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            beginCapture()
        } else {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_RECORD_AUDIO)
        }
    }

    @Deprecated("Uses the platform runtime permission callback for the minSdk-supported Activity.")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_RECORD_AUDIO) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            beginCapture()
        } else {
            showStatus("Izin mikrofon tidak diberikan. Tidak ada audio yang direkam.")
            startButton.isEnabled = true
        }
    }

    private fun beginCapture() {
        if (!isForeground || capture != null) return
        startButton.isEnabled = false
        stopButton.isEnabled = false
        showStatus("Menyiapkan sesi Tilawa lokal…")

        setupExecutor.execute {
            var createdAdapter: TilawaSdkAdapter? = null
            var createdSession: RecitationSessionAdapter? = null
            var createdSource: LocalMicrophoneSource? = null
            try {
                val runtime = runBlocking { TilawaSdkAdapter.create(applicationContext) }
                createdAdapter = runtime
                val recitation = runBlocking { runtime.startFreeRecitation() }
                createdSession = recitation
                val microphone = LocalMicrophoneSource.create()
                createdSource = microphone

                val coordinator = AudioCaptureCoordinator(
                    source = microphone,
                    sink = { chunk -> runBlocking { recitation.pushAudio(chunk) } },
                    onStopped = {
                        showStatus("Mikrofon berhenti.")
                    },
                    onFailure = { error ->
                        showStatus("Sesi dihentikan karena kesalahan audio: ${error.message ?: "unknown"}")
                        stopCapture("Sesi audio ditutup.")
                    },
                )

                synchronized(captureLock) {
                    if (!isForeground) {
                        microphone.stop()
                        microphone.release()
                        recitation.dispose()
                        runBlocking { runtime.dispose() }
                        return@execute
                    }
                    adapter = runtime
                    session = recitation
                    capture = coordinator
                    coordinator.start()
                }
                showStatus("Mikrofon aktif. Audio diproses secara lokal.")
                mainHandler.post { stopButton.isEnabled = true }
            } catch (error: Throwable) {
                runCatching { createdSource?.stop(); createdSource?.release() }
                runCatching { createdSession?.dispose() }
                runCatching { createdAdapter?.let { runBlocking { it.dispose() } } }
                adapter = null
                session = null
                capture = null
                showStatus("Tidak dapat memulai mikrofon: ${error.message ?: "kesalahan perangkat"}")
            }
        }
    }

    private fun stopCapture(message: String) {
        val (activeCapture, activeSession, activeAdapter) = synchronized(captureLock) {
            val current = Triple(capture, session, adapter)
            capture = null
            session = null
            adapter = null
            current
        }
        activeCapture?.requestStop()

        if (activeCapture == null && activeSession == null && activeAdapter == null) {
            showStatus(message)
            mainHandler.post {
                startButton.isEnabled = true
                stopButton.isEnabled = false
            }
            return
        }

        Thread({
            runCatching { activeCapture?.stop() }
            runCatching { activeSession?.let { runBlocking { it.finish() } } }
            runCatching { activeSession?.dispose() }
            runCatching { activeAdapter?.let { runBlocking { it.dispose() } } }
            showStatus(message)
            mainHandler.post {
                startButton.isEnabled = isForeground
                stopButton.isEnabled = false
            }
        }, "quran-first-audio-stop").start()
    }

    private fun showStatus(message: String) {
        mainHandler.post { status.text = "Quran First\n$message" }
    }

    companion object {
        private const val REQUEST_RECORD_AUDIO = 3101
    }
}
