package com.quranfirst.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.quranfirst.app.diagnostics.DiagnosticLogger
import com.quranfirst.app.diagnostics.DiagnosticLogger.Event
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
    private val diagnostics by lazy { DiagnosticLogger(filesDir) }

    @Volatile
    private var isForeground = false

    @Volatile
    private var activityDestroyed = false

    @Volatile
    private var adapter: TilawaSdkAdapter? = null

    @Volatile
    private var session: RecitationSessionAdapter? = null

    @Volatile
    private var capture: AudioCaptureCoordinator? = null

    private var permissionPermanentlyDenied = false

    private lateinit var status: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        diagnostics.record(Event.APP_CREATED)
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
            setOnClickListener {
                if (permissionPermanentlyDenied) openAppSettings() else requestMicrophoneAndStart()
            }
        }
        stopButton = Button(this).apply {
            text = "Berhenti"
            isEnabled = false
            setOnClickListener { stopCapture("Sesi dihentikan pengguna.", finishSession = true) }
        }
        val exportButton = Button(this).apply {
            text = "Ekspor Log Diagnostik"
            setOnClickListener { exportDiagnostics() }
        }
        content.addView(status)
        content.addView(startButton)
        content.addView(stopButton)
        content.addView(exportButton)
        setContentView(content)
    }

    override fun onResume() {
        super.onResume()
        isForeground = true
        diagnostics.record(Event.APP_RESUMED)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            permissionPermanentlyDenied = false
        }
    }

    override fun onPause() {
        isForeground = false
        diagnostics.record(Event.APP_PAUSED)
        stopCapture("Mikrofon dihentikan karena aplikasi tidak lagi berada di foreground.")
        super.onPause()
    }

    override fun onStop() {
        isForeground = false
        diagnostics.record(Event.APP_STOPPED)
        stopCapture("Mikrofon dihentikan karena aplikasi meninggalkan layar aktif.")
        super.onStop()
    }

    override fun onDestroy() {
        isForeground = false
        activityDestroyed = true
        diagnostics.record(Event.APP_DESTROYED)
        stopCapture("Sesi ditutup karena Activity dihancurkan.")
        setupExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun requestMicrophoneAndStart() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            beginCapture()
        } else {
            diagnostics.record(Event.MIC_PERMISSION_REQUESTED)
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
            diagnostics.record(Event.MIC_PERMISSION_GRANTED)
            permissionPermanentlyDenied = false
            beginCapture()
        } else {
            diagnostics.record(Event.MIC_PERMISSION_DENIED)
            permissionPermanentlyDenied = !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
            showStatus(
                if (permissionPermanentlyDenied) {
                    "Izin mikrofon ditolak permanen. Tekan Mulai Tilawah untuk membuka pengaturan aplikasi."
                } else {
                    "Izin mikrofon ditolak. Tidak ada audio yang direkam; Anda dapat mencoba lagi."
                },
            )
            startButton.isEnabled = true
            stopButton.isEnabled = false
        }
    }

    private fun openAppSettings() {
        diagnostics.record(Event.MIC_PERMISSION_SETTINGS_OPENED)
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null),
            ),
        )
    }

    private fun exportDiagnostics() {
        diagnostics.record(Event.DIAGNOSTIC_EXPORT_REQUESTED)
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, "quran-first-diagnostic-log.txt")
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQUEST_EXPORT_DIAGNOSTICS)
    }

    @Deprecated("Uses the platform document-picker result for the minSdk-supported Activity.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_EXPORT_DIAGNOSTICS || resultCode != RESULT_OK) return
        val destination = data?.data ?: return
        try {
            diagnostics.record(Event.DIAGNOSTIC_EXPORT_COMPLETED)
            contentResolver.openOutputStream(destination)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(diagnostics.exportText())
            } ?: error("Document destination unavailable")
            showStatus("Log diagnostik berhasil diekspor. Kirim file tersebut ke chat untuk dianalisis.")
        } catch (_: Exception) {
            diagnostics.record(Event.DIAGNOSTIC_EXPORT_FAILED)
            showStatus("Ekspor log gagal. Coba pilih lokasi penyimpanan lain.")
        }
    }

    private fun beginCapture() {
        if (!isForeground || capture != null) return
        diagnostics.record(Event.CAPTURE_START_REQUESTED)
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
                val microphone = LocalMicrophoneSource.create(applicationContext) {
                    diagnostics.record(Event.CAPTURE_INTERRUPTED)
                    mainHandler.post {
                        stopCapture("Sesi dihentikan karena gangguan input audio. Silakan mulai ulang.")
                    }
                }
                createdSource = microphone

                val coordinator = AudioCaptureCoordinator(
                    source = microphone,
                    sink = { chunk -> runBlocking { recitation.pushAudio(chunk) } },
                    onStopped = { incompleteSamples ->
                        showStatus(
                            if (incompleteSamples > 0) {
                                "Mikrofon berhenti. $incompleteSamples sampel terakhir tidak dikirim karena belum membentuk chunk 100 ms."
                            } else {
                                "Mikrofon berhenti."
                            },
                        )
                    },
                    onFailure = {
                        diagnostics.record(Event.CAPTURE_FAILED)
                        mainHandler.post {
                            stopCapture("Sesi dihentikan karena kesalahan audio. Silakan mulai ulang.")
                        }
                    },
                )

                synchronized(captureLock) {
                    if (!isForeground || activityDestroyed) {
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
                if (coordinator.isRunning) {
                    diagnostics.record(Event.CAPTURE_STARTED)
                    showStatus("Mikrofon aktif. Audio diproses secara lokal.")
                    mainHandler.post { if (!activityDestroyed) stopButton.isEnabled = true }
                }
            } catch (_: Throwable) {
                diagnostics.record(Event.CAPTURE_START_FAILED)
                runCatching { createdSource?.stop(); createdSource?.release() }
                runCatching { createdSession?.dispose() }
                runCatching { createdAdapter?.let { runBlocking { it.dispose() } } }
                adapter = null
                session = null
                capture = null
                showStatus("Tidak dapat memulai mikrofon. Periksa izin dan kompatibilitas audio perangkat.")
                mainHandler.post {
                    if (!activityDestroyed) {
                        startButton.isEnabled = isForeground
                        stopButton.isEnabled = false
                    }
                }
            }
        }
    }

    private fun stopCapture(message: String, finishSession: Boolean = false) {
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
                if (!activityDestroyed) {
                    startButton.isEnabled = isForeground
                    stopButton.isEnabled = false
                }
            }
            return
        }

        diagnostics.record(Event.CAPTURE_STOP_REQUESTED)
        Thread({
            runCatching { activeCapture?.stop() }
            diagnostics.record(if (finishSession) Event.CAPTURE_STOPPED_MANUAL else Event.CAPTURE_STOPPED_LIFECYCLE)
            if (finishSession) {
                runCatching { activeSession?.let { runBlocking { it.finish() } } }
            }
            runCatching { activeSession?.dispose() }
            runCatching { activeAdapter?.let { runBlocking { it.dispose() } } }
            showStatus(message)
            mainHandler.post {
                if (!activityDestroyed) {
                    startButton.isEnabled = isForeground
                    stopButton.isEnabled = false
                }
            }
        }, "quran-first-audio-stop").start()
    }

    private fun showStatus(message: String) {
        if (activityDestroyed) return
        mainHandler.post {
            if (!activityDestroyed && ::status.isInitialized) status.text = "Quran First\n$message"
        }
    }

    companion object {
        private const val REQUEST_RECORD_AUDIO = 3101
        private const val REQUEST_EXPORT_DIAGNOSTICS = 3102
    }
}
