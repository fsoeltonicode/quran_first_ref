package com.quranfirst.app.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private enum class QuranFirstModule {
    TILAWA,
    FOCUS,
}

/**
 * Single-app module shell. Tilawa is the default landing destination;
 * Focus remains independently reachable as a secondary module.
 */
@Composable
fun QuranFirstRoot(
    focusContent: @Composable (androidx.compose.ui.Modifier) -> Unit,
) {
    var selectedModule by rememberSaveable { mutableStateOf(QuranFirstModule.TILAWA.name) }
    val activeModule = runCatching { QuranFirstModule.valueOf(selectedModule) }
        .getOrDefault(QuranFirstModule.TILAWA)

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = activeModule == QuranFirstModule.TILAWA,
                    onClick = { selectedModule = QuranFirstModule.TILAWA.name },
                    icon = { Text("📖") },
                    label = { Text("Tilawa") },
                )
                NavigationBarItem(
                    selected = activeModule == QuranFirstModule.FOCUS,
                    onClick = { selectedModule = QuranFirstModule.FOCUS.name },
                    icon = { Text("🎯") },
                    label = { Text("Android Focus") },
                )
            }
        },
    ) { innerPadding ->
        when (activeModule) {
            QuranFirstModule.TILAWA -> TilawaHomeScreen(
                modifier = androidx.compose.ui.Modifier.padding(innerPadding),
            )
            QuranFirstModule.FOCUS -> focusContent(
                androidx.compose.ui.Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun TilawaHomeScreen(
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Quran First",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "Tilawa",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Uji baca Al-Qur'an",
            style = MaterialTheme.typography.titleMedium,
        )

        Card {
            Column(
                modifier = androidx.compose.ui.Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Modul utama",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Quran First dirancang agar Anda dapat memilih surah dan ayat, membaca sambil merekam suara, lalu menerima hasil pemeriksaan bacaan secara lokal di perangkat.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Card {
            Column(
                modifier = androidx.compose.ui.Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Kesiapan uji baca",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Belum siap untuk merekam dan menilai bacaan.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Antarmuka Tilawa sekarang menjadi halaman awal. Namun, perekaman mikrofon, sumber teks Al-Qur'an kanonis yang berizin, dan paket aset model serta referensi belum lengkap. Tombol uji baca tidak akan diaktifkan sebelum seluruh komponen tersebut terhubung dan lolos pemeriksaan.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Card {
            Column(
                modifier = androidx.compose.ui.Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Tahapan berikutnya",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text("1. Integrasi sumber teks dan pemilihan surah/ayat.")
                Text("2. Perekaman mikrofon dengan izin dan indikator yang jelas.")
                Text("3. Pengiriman audio lokal ke mesin pemeriksa Tilawa.")
                Text("4. Tampilan hasil, status tidak pasti, dan umpan balik pengguna.")
                Text(
                    text = "Tidak ada rekaman yang dimulai otomatis. Audio tidak dikirim ke server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        Text(
            text = "Modul Android Focus tersedia terpisah melalui tab bawah.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}
