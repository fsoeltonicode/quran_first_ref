package com.quranfirst.app.platform.android.diagnostics

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.quranfirst.app.BuildConfig
import com.quranfirst.app.application.focus.FocusDiagnosticEvent
import com.quranfirst.app.platform.android.QuranFirstApplication

class DeviceTestReportActivity : ComponentActivity() {
    private var events by mutableStateOf<List<FocusDiagnosticEvent>>(emptyList())
    private var storageStatus by mutableStateOf("MEMUAT")
    private var droppedEventCount by mutableStateOf(0)

    private val createDocument = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        (application as QuranFirstApplication).focusPrototypeCoordinator.exportDiagnostic(uri?.toString())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshJournal()
        setContent {
            MaterialTheme {
                DeviceTestReportScreen(
                    events = events,
                    storageStatus = storageStatus,
                    droppedEventCount = droppedEventCount,
                    onRefresh = ::refreshJournal,
                    onExport = { createDocument.launch("quran-first-device-test-report.json") },
                    onBack = ::finish,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshJournal()
    }

    private fun refreshJournal() {
        val snapshot = (application as QuranFirstApplication).focusDeviceTestJournal.snapshot()
        events = snapshot.events.reversed()
        storageStatus = snapshot.storageStatus
        droppedEventCount = snapshot.droppedEventCount
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DeviceTestReportScreen(
    events: List<FocusDiagnosticEvent>,
    storageStatus: String,
    droppedEventCount: Int,
    onRefresh: () -> Unit,
    onExport: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(topBar = { TopAppBar(title = { Text("Laporan Pengujian Perangkat") }) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Identitas build dan perangkat", style = MaterialTheme.typography.titleMedium)
                        Text("Quran First ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                        Text("Commit: ${BuildConfig.GIT_COMMIT}")
                        Text("Perangkat: ${Build.MANUFACTURER} ${Build.MODEL}")
                        Text("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                        Text("Security patch: ${Build.VERSION.SECURITY_PATCH}")
                        Text("Penyimpanan log: $storageStatus")
                        Text("Kejadian tersimpan: ${events.size}")
                        Text("Kejadian lama tergeser: $droppedEventCount")
                        Text("Maksimum 300 kejadian terbaru; kejadian yang tergeser dihitung dalam laporan ekspor.")
                    }
                }
            }
            item {
                Button(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("Perbarui laporan") }
                Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) { Text("Ekspor laporan JSON lengkap") }
                Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Kembali") }
            }
            item { Text("Riwayat aktivitas otomatis", style = MaterialTheme.typography.titleLarge) }
            if (events.isEmpty()) {
                item { Text("Belum ada kejadian yang tercatat.") }
            } else {
                items(events) { event ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${event.code} — ${event.status}", style = MaterialTheme.typography.titleSmall)
                            Text(event.occurredAtUtc, style = MaterialTheme.typography.labelSmall)
                            Text(event.detail, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            item {
                Text(
                    "Tidak adanya event bukan bukti bahwa kejadian tidak terjadi. Android tidak selalu memberi callback saat proses dimatikan. Penyebab yang tidak dapat dibuktikan tetap ditandai tidak teramati.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
