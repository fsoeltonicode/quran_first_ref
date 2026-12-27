package com.quranfirst.app

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quranfirst.app.diagnostics.DiagnosticCheck
import com.quranfirst.app.diagnostics.DiagnosticReport
import com.quranfirst.app.diagnostics.DiagnosticReportJson
import com.quranfirst.app.focus.FocusAccess
import com.quranfirst.app.focus.FocusSessionService
import com.quranfirst.app.ui.theme.QuranFirstTheme
import java.time.Instant

class MainActivity : ComponentActivity() {
    private var usageAccessGranted by mutableStateOf(false)
    private var overlayPermissionGranted by mutableStateOf(false)
    private var focusProbeMessage by mutableStateOf("Belum ada pengujian deteksi aplikasi.")
    private var overlayMessage by mutableStateOf("Overlay belum dijalankan.")
    private var focusSessionMessage by mutableStateOf("Sesi uji belum dijalankan.")

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startFocusSessionService()
        } else {
            focusSessionMessage = "Izin notifikasi diperlukan agar sesi selalu terlihat dan dapat dihentikan dari notifikasi."
        }
    }

    private var testOverlayView: View? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshSpecialAccess()
        setContent {
            QuranFirstTheme {
                QuranFirstHome(
                    usageAccessGranted = usageAccessGranted,
                    overlayPermissionGranted = overlayPermissionGranted,
                    focusProbeMessage = focusProbeMessage,
                    overlayMessage = overlayMessage,
                    focusSessionMessage = focusSessionMessage,
                    onOpenUsageSettings = {
                        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    onOpenOverlaySettings = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName"),
                        )
                        startActivity(intent)
                    },
                    onProbeForegroundEvent = ::probeForegroundEvent,
                    onStartOverlayTest = ::showTestOverlay,
                    onStopOverlayTest = ::removeTestOverlay,
                    onStartFocusSession = ::startFocusSession,
                    onStopFocusSession = ::stopFocusSession,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSpecialAccess()
    }

    override fun onDestroy() {
        removeTestOverlay()
        super.onDestroy()
    }

    private fun refreshSpecialAccess() {
        usageAccessGranted = FocusAccess.hasUsageAccess(this)
        overlayPermissionGranted = Settings.canDrawOverlays(this)
        focusSessionMessage = if (FocusSessionService.running) {
            "Sesi uji berjalan sebagai service dengan notifikasi aktif."
        } else {
            "Sesi uji tidak sedang berjalan."
        }
    }

    private fun startFocusSession() {
        if (!usageAccessGranted) {
            focusSessionMessage = "Aktifkan Usage Access sebelum memulai sesi uji."
            return
        }
        if (!overlayPermissionGranted) {
            focusSessionMessage = "Aktifkan izin overlay agar gerbang fokus otomatis dapat diuji."
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            focusSessionMessage = "Berikan izin notifikasi agar sesi fokus terlihat dan memiliki kontrol berhenti."
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        val notificationManager = getSystemService(NotificationManager::class.java)
        if (notificationManager?.areNotificationsEnabled() != true) {
            focusSessionMessage = "Notifikasi Quran First dinonaktifkan. Aktifkan notifikasi di Pengaturan Android."
            return
        }
        startFocusSessionService()
    }

    private fun startFocusSessionService() {
        runCatching { FocusSessionService.start(this) }
            .onSuccess {
                focusSessionMessage = "Permintaan memulai sesi dikirim. Pastikan notifikasi Quran First muncul."
            }
            .onFailure { failure ->
                focusSessionMessage = "Gagal memulai sesi uji (${failure.javaClass.simpleName})."
            }
    }

    private fun stopFocusSession() {
        if (!FocusSessionService.running) {
            focusSessionMessage = "Tidak ada sesi uji yang sedang berjalan."
            return
        }
        runCatching { FocusSessionService.stop(this) }
            .onSuccess { focusSessionMessage = "Perintah berhenti dikirim. Periksa notifikasi untuk memastikan sesi berakhir." }
            .onFailure { failure ->
                focusSessionMessage = "Gagal mengirim perintah berhenti (${failure.javaClass.simpleName})."
            }
    }

    private fun probeForegroundEvent() {
        if (!usageAccessGranted) {
            focusProbeMessage = "Aktifkan Usage Access terlebih dahulu."
            return
        }
        val observation = FocusAccess.latestForegroundApp(this)
        focusProbeMessage = if (observation == null) {
            "Belum ditemukan aplikasi yang dibuka sebelum Quran First dalam 5 menit terakhir. Buka aplikasi lain, kembali ke Quran First, lalu ulangi."
        } else {
            "Aplikasi terakhir sebelum Quran First dibuka: ${observation.packageName} (sekitar ${observation.ageSeconds} detik lalu). Launcher diabaikan. Hanya ditampilkan sementara di perangkat ini."
        }
    }

    private fun showTestOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            overlayMessage = "Izin overlay belum aktif. Aktifkan melalui Pengaturan Android."
            return
        }
        if (testOverlayView != null) {
            overlayMessage = "Overlay uji sudah aktif. Pindah ke aplikasi lain untuk memeriksanya."
            return
        }

        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(12))
            background = GradientDrawable().apply {
                setColor(AndroidColor.rgb(27, 83, 65))
                cornerRadius = dp(18).toFloat()
            }
            elevation = dp(10).toFloat()
        }
        panel.addView(
            TextView(this).apply {
                text = "Quran First — Uji Overlay"
                setTextColor(AndroidColor.WHITE)
                textSize = 17f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        panel.addView(
            TextView(this).apply {
                text = "Ini hanya pengujian tampilan sementara, bukan pemblokiran aplikasi."
                setTextColor(AndroidColor.WHITE)
                textSize = 14f
                setPadding(0, dp(6), 0, dp(8))
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        panel.addView(
            android.widget.Button(this).apply {
                text = "Tutup overlay uji"
                setOnClickListener { removeTestOverlay() }
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP
            y = dp(48)
        }

        try {
            (getSystemService(WINDOW_SERVICE) as WindowManager).addView(panel, params)
            testOverlayView = panel
            overlayMessage = "Overlay uji aktif. Pindah ke aplikasi lain untuk memeriksa apakah panel tetap terlihat."
        } catch (failure: Exception) {
            testOverlayView = null
            overlayMessage = "Gagal menampilkan overlay (${failure.javaClass.simpleName})."
        }
    }

    private fun removeTestOverlay() {
        val view = testOverlayView ?: return
        runCatching {
            (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(view)
        }
        testOverlayView = null
        overlayMessage = "Overlay uji sudah ditutup."
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranFirstHome(
    usageAccessGranted: Boolean,
    overlayPermissionGranted: Boolean,
    focusProbeMessage: String,
    overlayMessage: String,
    focusSessionMessage: String,
    onOpenUsageSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onProbeForegroundEvent: () -> Unit,
    onStartOverlayTest: () -> Unit,
    onStopOverlayTest: () -> Unit,
    onStartFocusSession: () -> Unit,
    onStopFocusSession: () -> Unit,
) {
    val context = LocalContext.current
    var exportMessage by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf("Laporan hanya dibuat saat Anda menekan tombol ekspor.")
    }

    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) {
            exportMessage = "Ekspor dibatalkan."
        } else {
            exportMessage = runCatching {
                val report = DiagnosticReport(
                    generatedAtUtc = Instant.now().toString(),
                    appVersion = BuildConfig.VERSION_NAME,
                    gitCommit = BuildConfig.GIT_COMMIT,
                    deviceManufacturer = Build.MANUFACTURER.orEmpty(),
                    deviceModel = Build.MODEL.orEmpty(),
                    androidRelease = Build.VERSION.RELEASE.orEmpty(),
                    sdkInt = Build.VERSION.SDK_INT,
                    prototypeStage = "ANDROID_AUTOMATIC_OVERLAY_PROBE",
                    checks = listOf(
                        DiagnosticCheck("APP_LAUNCH", "PASS", "Aplikasi berhasil dibuka untuk membuat laporan."),
                        DiagnosticCheck("USAGE_ACCESS", if (usageAccessGranted) "GRANTED" else "NOT_GRANTED", "Status izin khusus Usage Access."),
                        DiagnosticCheck("OVERLAY_PERMISSION", if (overlayPermissionGranted) "GRANTED" else "NOT_GRANTED", "Status izin khusus tampil di atas aplikasi lain."),
                        DiagnosticCheck("FOREGROUND_EVENT_PROBE", "MANUAL_PROBE_ONLY", "Uji tombol tetap manual; pemantauan foreground lokal hanya berjalan selama service uji aktif."),
                        DiagnosticCheck("FOREGROUND_MONITOR", if (FocusSessionService.running) "RUNNING" else "NOT_RUNNING", "Service uji memeriksa event foreground untuk dua target uji secara lokal selama sesi aktif."),
                        DiagnosticCheck("FOCUS_SESSION_RUNTIME", if (FocusSessionService.running) "RUNNING" else "NOT_RUNNING", "Status service uji yang dikelola terpisah dari MainActivity; bukan bukti pemulihan setelah proses dihentikan."),
                        DiagnosticCheck("BLOCKING_OVERLAY", FocusSessionService.blockingOverlayStatus, "Status lampiran overlay yang diamati aplikasi; bukan attestation penguncian oleh Android."),
                        DiagnosticCheck("QURAN_READING_FLOW", "NOT_IMPLEMENTED", "Konten tilawah, verifikasi bacaan, dan keputusan kelayakan belum tersedia."),
                        DiagnosticCheck("FOCUS_TIMER", "NOT_IMPLEMENTED", "Timer akses dan penyimpanan/pemulihan sesi belum dibuat."),
                    ),
                )
                val output = context.contentResolver.openOutputStream(uri)
                    ?: error("Penyimpanan dokumen tidak tersedia.")
                output.bufferedWriter(Charsets.UTF_8).use {
                    it.write(DiagnosticReportJson.encode(report))
                }
                "Laporan diagnostik berhasil disimpan. Lampirkan file JSON ini di chat."
            }.getOrElse { failure ->
                "Gagal mengekspor laporan (${failure.javaClass.simpleName})."
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quran First", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        QuranFirstContent(
            contentPadding = innerPadding,
            usageAccessGranted = usageAccessGranted,
            overlayPermissionGranted = overlayPermissionGranted,
            focusProbeMessage = focusProbeMessage,
            overlayMessage = overlayMessage,
            focusSessionMessage = focusSessionMessage,
            exportMessage = exportMessage,
            onOpenUsageSettings = onOpenUsageSettings,
            onOpenOverlaySettings = onOpenOverlaySettings,
            onProbeForegroundEvent = onProbeForegroundEvent,
            onStartOverlayTest = onStartOverlayTest,
            onStopOverlayTest = onStopOverlayTest,
            onStartFocusSession = onStartFocusSession,
            onStopFocusSession = onStopFocusSession,
            onExport = { createDocument.launch("quran-first-focus-diagnostic.json") },
        )
    }
}

@Composable
private fun QuranFirstContent(
    contentPadding: PaddingValues,
    usageAccessGranted: Boolean,
    overlayPermissionGranted: Boolean,
    focusProbeMessage: String,
    overlayMessage: String,
    focusSessionMessage: String,
    exportMessage: String,
    onOpenUsageSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onProbeForegroundEvent: () -> Unit,
    onStartOverlayTest: () -> Unit,
    onStopOverlayTest: () -> Unit,
    onStartFocusSession: () -> Unit,
    onStopFocusSession: () -> Unit,
    onExport: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Buktikan Focus bekerja di perangkat nyata.",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text("Android Focus capability prototype", style = MaterialTheme.typography.titleMedium)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("1. Deteksi aplikasi foreground", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Usage Access diperlukan untuk membaca event aplikasi yang berpindah ke foreground. Quran First tidak meminta daftar seluruh aplikasi.")
                Spacer(Modifier.height(10.dp))
                Text(if (usageAccessGranted) "Status izin: AKTIF" else "Status izin: BELUM AKTIF")
                Spacer(Modifier.height(8.dp))
                Button(onClick = onOpenUsageSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Buka pengaturan Usage Access")
                }
                Button(
                    onClick = onProbeForegroundEvent,
                    enabled = usageAccessGranted,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Uji event aplikasi terakhir")
                }
                Text(focusProbeMessage, style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("2. Uji overlay manual", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Izin ini memungkinkan panel uji tampil di atas aplikasi lain. Panel hanya muncul setelah Anda menekan tombol dan dapat ditutup kapan saja.")
                Spacer(Modifier.height(8.dp))
                Text(if (overlayPermissionGranted) "Status izin: AKTIF" else "Status izin: BELUM AKTIF")
                Spacer(Modifier.height(8.dp))
                Button(onClick = onOpenOverlaySettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Buka pengaturan izin overlay")
                }
                Button(
                    onClick = onStartOverlayTest,
                    enabled = overlayPermissionGranted,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Mulai uji overlay")
                }
                Button(onClick = onStopOverlayTest, modifier = Modifier.fillMaxWidth()) {
                    Text("Tutup overlay uji")
                }
                Text(overlayMessage, style = MaterialTheme.typography.bodySmall)
            }
        }


        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("3. Uji sesi fokus latar belakang", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Service berjalan terpisah dari layar Quran First. Ketika WhatsApp atau Shopee terdeteksi di depan, service mencoba memasang overlay layar penuh yang menyerap sentuhan pada area aplikasi target.")
                Spacer(Modifier.height(8.dp))
                Text("Ini masih uji overlay otomatis: belum ada konten tilawah, verifikasi bacaan, pemberian waktu akses, atau penguncian oleh sistem Android. Navigasi Android dan tombol Hentikan sesi tetap tersedia.")
                Spacer(Modifier.height(8.dp))
                Button(onClick = onStartFocusSession, enabled = usageAccessGranted, modifier = Modifier.fillMaxWidth()) {
                    Text("Mulai sesi fokus uji")
                }
                Button(onClick = onStopFocusSession, modifier = Modifier.fillMaxWidth()) {
                    Text("Hentikan sesi fokus uji")
                }
                Text(focusSessionMessage, style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Batas pengujian", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Pemantauan lokal dan overlay otomatis hanya diuji selama service aktif. Overlay adalah penghalang layar tingkat aplikasi, bukan penangguhan aplikasi oleh Android. Konten membaca Al-Quran, verifikasi, pembukaan akses dan timer, serta penyimpanan/pemulihan sesi belum dibuat.")
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Laporan pengujian", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                    Text("Ekspor laporan diagnostik")
                }
                Spacer(Modifier.height(8.dp))
                Text(exportMessage, style = MaterialTheme.typography.bodySmall)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(
                text = "Privasi: selama sesi uji aktif, Quran First memeriksa event foreground untuk dua aplikasi uji yang ditentukan di build ini. Identifier paket hanya digunakan sementara di perangkat; tidak disimpan atau dikirim ke server. Nama tampilan WhatsApp/Shopee dapat muncul pada notifikasi dan overlay. Tidak ada inventaris aplikasi atau riwayat penggunaan yang dikirim.",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
