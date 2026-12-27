package com.quranfirst.app

import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quranfirst.app.diagnostics.DiagnosticCheck
import com.quranfirst.app.diagnostics.DiagnosticReport
import com.quranfirst.app.diagnostics.DiagnosticReportJson
import com.quranfirst.app.ui.theme.QuranFirstTheme
import java.time.Instant

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { QuranFirstTheme { QuranFirstHome() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranFirstHome() {
    val context = LocalContext.current
    var exportMessage by remember { mutableStateOf("Laporan hanya dibuat saat Anda menekan tombol ekspor.") }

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
                    prototypeStage = "ANDROID_UI_AND_DIAGNOSTIC_EXPORT",
                    checks = listOf(
                        DiagnosticCheck("APP_LAUNCH", "PASS", "Aplikasi berhasil dibuka untuk membuat laporan."),
                        DiagnosticCheck("FOREGROUND_MONITOR", "NOT_IMPLEMENTED", "Belum termasuk build prototype ini."),
                        DiagnosticCheck("BLOCKING_OVERLAY", "NOT_IMPLEMENTED", "Belum termasuk build prototype ini."),
                        DiagnosticCheck("QURAN_VERIFICATION", "NOT_IMPLEMENTED", "Belum termasuk build prototype ini."),
                        DiagnosticCheck("PROGRESS_STORAGE", "NOT_IMPLEMENTED", "Belum termasuk build prototype ini."),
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
            exportMessage = exportMessage,
            onExport = { createDocument.launch("quran-first-diagnostic.json") },
        )
    }
}

@Composable
private fun QuranFirstContent(
    contentPadding: PaddingValues,
    exportMessage: String,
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
            text = "Mulai dengan langkah kecil, istiqamah setiap hari.",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text("Prototype Android Quran First", style = MaterialTheme.typography.titleMedium)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Status prototype", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Tahap 1 — kerangka aplikasi dan ekspor laporan diagnostik.")
                Spacer(Modifier.height(8.dp))
                Text(
                    "Fitur pemantauan aplikasi, overlay, verifikasi bacaan, dan penyimpanan progres belum aktif.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Pengujian perangkat", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Build ini menyiapkan identitas build dan laporan lokal agar hasil pengujian Samsung/vivo dapat ditelusuri.")
                Spacer(Modifier.height(12.dp))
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
                text = "Privasi: laporan hanya dibuat atas permintaan Anda. Build ini tidak merekam audio, membaca daftar aplikasi, mengumpulkan riwayat penggunaan, atau mengirim data ke server.",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
