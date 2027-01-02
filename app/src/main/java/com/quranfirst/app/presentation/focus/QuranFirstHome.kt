package com.quranfirst.app.presentation.focus

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.FocusTimerRuntimeStatus
import com.quranfirst.app.ui.theme.AppCanvas
import com.quranfirst.app.ui.theme.AppSurface
import com.quranfirst.app.ui.theme.AppInk
import com.quranfirst.app.ui.theme.AppMuted
import com.quranfirst.app.ui.theme.AppIndigo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranFirstHome(
    modifier: Modifier = Modifier,
    state: FocusPrototypeUiState,
    onOpenUsageSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onProbeForegroundEvent: () -> Unit,
    onStartOverlayTest: () -> Unit,
    onStopOverlayTest: () -> Unit,
    onStartFocusSession: () -> Unit,
    onStopFocusSession: () -> Unit,
    onAccessDurationChanged: (Int) -> Unit,
    onTimerTest: () -> Unit,
    showTimerTestControls: Boolean,
    onAddTargetApp: () -> Unit,
    onTargetAppSelectionChanged: (String, Boolean) -> Unit,
    onCatalogTargetAppSelectionChanged: (String, Boolean) -> Unit,
    onDismissTargetAppPicker: () -> Unit,
    onExport: (String?) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        onExport(uri?.toString())
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (onBack != null) {
                        androidx.compose.material3.TextButton(onClick = onBack) {
                            Text("Kembali")
                        }
                    }
                },
                title = { Text("Quran First", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppSurface, titleContentColor = AppInk),
            )
        },
        containerColor = Color.Transparent,
    ) { innerPadding ->
        QuranFirstContent(
            contentPadding = innerPadding,
            state = state,
            onOpenUsageSettings = onOpenUsageSettings,
            onOpenOverlaySettings = onOpenOverlaySettings,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onProbeForegroundEvent = onProbeForegroundEvent,
            onStartOverlayTest = onStartOverlayTest,
            onStopOverlayTest = onStopOverlayTest,
            onStartFocusSession = onStartFocusSession,
            onStopFocusSession = onStopFocusSession,
            onAccessDurationChanged = onAccessDurationChanged,
            onTimerTest = onTimerTest,
            showTimerTestControls = showTimerTestControls,
            onAddTargetApp = onAddTargetApp,
            onTargetAppSelectionChanged = onTargetAppSelectionChanged,
            onCatalogTargetAppSelectionChanged = onCatalogTargetAppSelectionChanged,
            onDismissTargetAppPicker = onDismissTargetAppPicker,
            onExport = { createDocument.launch("quran-first-diagnostic-report.json") },
        )
    }
}

@Composable
private fun QuranFirstContent(
    contentPadding: PaddingValues,
    state: FocusPrototypeUiState,
    onOpenUsageSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onProbeForegroundEvent: () -> Unit,
    onStartOverlayTest: () -> Unit,
    onStopOverlayTest: () -> Unit,
    onStartFocusSession: () -> Unit,
    onStopFocusSession: () -> Unit,
    onAccessDurationChanged: (Int) -> Unit,
    onTimerTest: () -> Unit,
    showTimerTestControls: Boolean,
    onAddTargetApp: () -> Unit,
    onTargetAppSelectionChanged: (String, Boolean) -> Unit,
    onCatalogTargetAppSelectionChanged: (String, Boolean) -> Unit,
    onDismissTargetAppPicker: () -> Unit,
    onExport: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AppCanvas, Color(0xFFF0F2FA), Color(0xFFF8F7FC))))
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Buktikan Focus bekerja di perangkat nyata.",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = AppIndigo,
        )
        Text("PENGATURAN FOCUS", style = MaterialTheme.typography.labelLarge, color = AppMuted, fontWeight = FontWeight.SemiBold)

        TargetAppPickerCard(
            state = state,
            onAddApp = onAddTargetApp,
            onSelectionChanged = onTargetAppSelectionChanged,
            onCatalogSelectionChanged = onCatalogTargetAppSelectionChanged,
            onDismissPicker = onDismissTargetAppPicker,
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = AppSurface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("1. Deteksi aplikasi target terakhir", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Usage Access digunakan untuk mencari aplikasi pilihan terakhir yang dibuka sebelum Anda kembali ke Quran First. Identitas aplikasi yang tidak dipilih tidak ditampilkan.")
                Spacer(Modifier.height(10.dp))
                Text(if (state.usageAccessGranted) "Status izin: AKTIF" else "Status izin: BELUM AKTIF")
                Spacer(Modifier.height(8.dp))
                Button(onClick = onOpenUsageSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Buka pengaturan Usage Access")
                }
                Button(
                    onClick = onProbeForegroundEvent,
                    enabled = state.canProbeForegroundEvent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Uji aplikasi target terakhir")
                }
                Text(state.probeEligibilityMessage, style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = AppSurface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("2. Uji overlay manual", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Izin ini memungkinkan panel uji tampil di atas aplikasi lain. Panel hanya muncul setelah Anda menekan tombol dan dapat ditutup kapan saja.")
                Spacer(Modifier.height(8.dp))
                Text(if (state.overlayPermissionGranted) "Status izin: AKTIF" else "Status izin: BELUM AKTIF")
                Spacer(Modifier.height(8.dp))
                Button(onClick = onOpenOverlaySettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Buka pengaturan izin overlay")
                }
                Button(
                    onClick = onStartOverlayTest,
                    enabled = state.overlayPermissionGranted,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Mulai uji overlay")
                }
                Button(onClick = onStopOverlayTest, modifier = Modifier.fillMaxWidth()) {
                    Text("Tutup overlay uji")
                }
                Text(state.overlayMessage, style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = AppSurface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("3. Sesi fokus dan timer akses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Service berjalan terpisah dari layar Quran First. Ketika salah satu aplikasi pilihan terdeteksi di depan dan Focus sedang membatasi akses, service mencoba memasang overlay.")
                Spacer(Modifier.height(12.dp))
                Text("Durasi akses setelah aktivitas lolos", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.accessDurationOptions.forEach { minutes ->
                        Button(
                            onClick = { onAccessDurationChanged(minutes) },
                            enabled = state.canChangeAccessDuration && !state.accessDurationSaving,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.accessDurationMinutes == minutes) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                            ),
                        ) {
                            Text("${minutes}m", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Text(
                    text = if (state.accessDurationSaving) {
                        "Menyimpan pilihan durasi..."
                    } else if (state.canChangeAccessDuration) {
                        "Default 15 menit. Durasi hanya dapat diubah saat sesi berhenti; timer tidak dapat dijeda atau diperpanjang."
                    } else {
                        "Durasi tidak dapat diubah selama sesi fokus berlangsung."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(state.accessDurationMessage, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                val timerStatusText = when (state.accessTimerSnapshot.status) {
                    FocusTimerRuntimeStatus.IDLE -> state.accessTimerMessage
                    FocusTimerRuntimeStatus.ACTIVE ->
                        "Sisa waktu akses: ${formatTimer(state.accessTimerSnapshot.remainingSeconds ?: 0L)}"
                    FocusTimerRuntimeStatus.EXPIRED ->
                        "Waktu akses habis. Focus kembali ke kondisi pembatasan."
                    FocusTimerRuntimeStatus.INTERRUPTED ->
                        "Timer terputus. Jalankan sesi baru secara manual; timer lama tidak dipulihkan."
                }
                Text(timerStatusText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onStartFocusSession,
                    enabled = state.canStartFocusSession,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Mulai sesi fokus uji")
                }
                Button(onClick = onStopFocusSession, modifier = Modifier.fillMaxWidth()) {
                    Text("Hentikan sesi fokus uji")
                }
                Text(state.focusSessionEligibilityMessage, style = MaterialTheme.typography.bodySmall)
                if (!state.notificationPermissionGranted || !state.notificationsEnabled) {
                    Button(
                        onClick = onOpenNotificationSettings,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Buka pengaturan notifikasi")
                    }
                }
                if (showTimerTestControls) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onTimerTest,
                        enabled = state.canSimulateTemporaryAccess,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Simulasikan aktivitas lolos (uji timer)")
                    }
                    Text(
                        "Khusus build debug. Ini hanya menguji alur timer, bukan verifikasi bacaan Al-Qur'an dan tidak mencatat progres.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = AppSurface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Batas pengujian", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Pemantauan lokal dan overlay otomatis berjalan selama service aktif. Overlay adalah penghalang layar tingkat aplikasi, bukan penangguhan aplikasi oleh Android. Alur tilawah dan verifikasi bacaan belum dibuat. Timer prototipe berjalan selama proses/service aktif dan tidak dipulihkan setelah proses berhenti atau perangkat restart.")
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = AppSurface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Laporan pengujian", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Pencatatan diagnostik aktif otomatis sejak aplikasi dibuka. Catatan disimpan lokal dan mencakup siklus aplikasi, event pengujian, error, serta waktu startup. Audio, transkrip, isi layar, dan identitas aplikasi target tidak direkam.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppMuted,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                    Text("Ekspor laporan diagnostik")
                }
                Spacer(Modifier.height(8.dp))
                Text(state.exportMessage, style = MaterialTheme.typography.bodySmall)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(
                text = "Privasi: daftar aplikasi peluncur dibaca secara lokal hanya saat pemilih dibuka. Daftar sementara tidak disimpan, dikirim, atau diekspor. Hanya aplikasi yang Anda pilih yang digunakan dalam sesi uji.",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}


private fun formatTimer(totalSeconds: Long): String {
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}
