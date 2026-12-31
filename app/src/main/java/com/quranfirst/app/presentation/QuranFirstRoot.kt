package com.quranfirst.app.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quranfirst.app.data.quran.QuranChapter
import com.quranfirst.app.data.quran.QuranCorpusRepository
import com.quranfirst.app.data.quran.QuranVerse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    focusContent: @Composable (Modifier) -> Unit,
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
                modifier = Modifier.padding(innerPadding),
            )
            QuranFirstModule.FOCUS -> focusContent(
                Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun TilawaHomeScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val repository = remember(context) { QuranCorpusRepository(context.assets) }
    var selectedSurah by rememberSaveable { mutableIntStateOf(1) }
    var chapter by remember { mutableStateOf<QuranChapter?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedSurah, repository) {
        isLoading = true
        chapter = null
        loadError = null
        val result = withContext(Dispatchers.IO) {
            runCatching { repository.loadChapter(selectedSurah) }
        }
        result.onSuccess { chapter = it }
            .onFailure { loadError = it.message ?: "Data surah tidak dapat dibaca." }
        isLoading = false
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("tilawa-content"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    text = "Baca Al-Qur'an • Mushaf Standar Indonesia",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = when {
                            isLoading -> "Memuat data Al-Qur'an offline"
                            loadError != null -> "Data Al-Qur'an gagal dimuat"
                            else -> "Data Al-Qur'an offline siap"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Teks Arab: Mushaf Standar Indonesia, Kemenag/LPMQ (Hafs).",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Terjemahan: Kementerian Agama RI, edisi QuranEnc 1.0.1.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Data dibundel saat APK dibuat dan dibaca dari penyimpanan lokal. Aplikasi tidak perlu mengakses internet untuk menampilkan ayat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Pilih surah",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = selectedSurah > 1,
                            onClick = { selectedSurah -= 1 },
                        ) {
                            Text("Sebelumnya")
                        }
                        Text(
                            text = "Surah " + selectedSurah + " / 114",
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = selectedSurah < 114,
                            onClick = { selectedSurah += 1 },
                        ) {
                            Text("Berikutnya")
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Text(
                    text = "Memuat surah dari aset lokal…",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        if (loadError != null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Data surah gagal dimuat: " + loadError,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        chapter?.let { loadedChapter ->
            items(
                items = loadedChapter.verses,
                key = { verse -> verse.number },
            ) { verse ->
                TilawaVerseCard(verse)
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Pemeriksaan bacaan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Tampilan teks dan terjemahan sudah terhubung. Perekaman mikrofon dan penilaian bacaan belum diaktifkan; hasil pemeriksaan belum dapat diberikan.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Tidak ada audio yang direkam atau dikirim otomatis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TilawaVerseCard(
    verse: QuranVerse,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Ayat " + verse.number,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = verse.arabicText,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.End,
            )
            Text(
                text = verse.indonesianTranslation,
                style = MaterialTheme.typography.bodyLarge,
            )
            verse.footnotes?.let { footnotes ->
                Text(
                    text = footnotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}
