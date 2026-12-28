package com.quranfirst.app.presentation.focus

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.FocusSessionRuntimeStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranFirstHome(
    state: FocusPrototypeUiState,
    onOpenUsageSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onProbeForegroundEvent: () -> Unit,
    onStartOverlayTest: () -> Unit,
    onStopOverlayTest: () -> Unit,
    onStartFocusSession: () -> Unit,
    onStopFocusSession: () -> Unit,
    onRefreshTargetApps: () -> Unit,
    onTargetAppSelectionChanged: (String, Boolean) -> Unit,
    onExport: (String?) -> Unit,
) {
    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        onExport(uri?.toString())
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
            state = state,
            onOpenUsageSettings = onOpenUsageSettings,
            onOpenOverlaySettings = onOpenOverlaySettings,
            onProbeForegroundEvent = onProbeForegroundEvent,
            onStartOverlayTest = onStartOverlayTest,
            onStopOverlayTest = onStopOverlayTest,
            onStartFocusSession = onStartFocusSession,
            onStopFocusSession = onStopFocusSession,
            onRefreshTargetApps = onRefreshTargetApps,
            onTargetAppSelectionChanged = onTargetAppSelectionChanged,
            onExport = { createDocument.launch("quran-first-focus-diagnostic.json") },
        )
    }
}

@Composable
private fun QuranFirstContent(
    contentPadding: PaddingValues,
    state: FocusPrototypeUiState,
    onOpenUsageSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onProbeForegroundEvent: () -> Unit,
    onStartOverlayTest: () -> Unit,
    onStopOverlayTest: () -> Unit,
    onStartFocusSession: () -> Unit,
    onStopFocusSession: () -> Unit,
    onRefreshTargetApps: () -> Unit,
    onTargetAppSelectionChanged: (String, Boolean) -> Unit,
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

        TargetAppPickerCard(
            state = state,
            onRefresh = onRefreshTargetApps,
            onSelectionChanged = onTargetAppSelectionChanged,
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("1. Deteksi aplikasi foreground", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Usage Access diperlukan untuk membaca event aplikasi yang berpindah ke foreground. Quran First tidak meminta daftar seluruh aplikasi.")
                Spacer(Modifier.height(10.dp))
                Text(if (state.usageAccessGranted) "Status izin: AKTIF" else "Status izin: BELUM AKTIF")
                Spacer(Modifier.height(8.dp))
                Button(onClick = onOpenUsageSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Buka pengaturan Usage Access")
                }
                Button(
                    onClick = onProbeForegroundEvent,
                    enabled = state.usageAccessGranted,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Uji event aplikasi terakhir")
                }
                Text(state.focusProbeMessage, style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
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

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("3. Uji sesi fokus latar belakang", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Service berjalan terpisah dari layar Quran First. Ketika WhatsApp atau Shopee terdeteksi di depan, service mencoba memasang overlay layar penuh yang menyerap sentuhan pada area aplikasi target.")
                Spacer(Modifier.height(8.dp))
                Text("Ini masih uji overlay otomatis: belum ada konten tilawah, verifikasi bacaan, pemberian waktu akses, atau penguncian oleh sistem Android. Navigasi Android dan tombol Hentikan sesi tetap tersedia.")
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onStartFocusSession,
                    enabled = state.usageAccessGranted &&
                        state.overlayPermissionGranted &&
                        state.selectedTargetPackages.isNotEmpty() &&
                        !state.targetAppsLoading &&
                        state.focusSessionRuntimeStatus != FocusSessionRuntimeStatus.RUNNING &&
                        state.focusSessionRuntimeStatus != FocusSessionRuntimeStatus.STARTING,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Mulai sesi fokus uji")
                }
                Button(onClick = onStopFocusSession, modifier = Modifier.fillMaxWidth()) {
                    Text("Hentikan sesi fokus uji")
                }
                Text(state.focusSessionMessage, style = MaterialTheme.typography.bodySmall)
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
                Text(state.exportMessage, style = MaterialTheme.typography.bodySmall)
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
