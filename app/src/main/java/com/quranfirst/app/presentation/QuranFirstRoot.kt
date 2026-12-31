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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quranfirst.app.data.quran.QuranChapter
import com.quranfirst.app.data.quran.QuranCorpusRepository
import com.quranfirst.app.data.quran.QuranVerse
import com.quranfirst.app.application.verification.TilawaRecordingState
import com.quranfirst.app.domain.verification.AssessmentOutcome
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
internal fun QuranFirstRoot(
    tilawaState: TilawaRecordingState,
    onStartTilawaRecording: (Int, Int, Int) -> Unit,
    onStopTilawaRecording: () -> Unit,
    focusContent: @Composable (Modifier) -> Unit,
) {
    var selectedModule by rememberSaveable { mutableStateOf(QuranFirstModule.TILAWA.name) }
    val activeModule = runCatching { QuranFirstModule.valueOf(selectedModule) }
        .getOrDefault(QuranFirstModule.TILAWA)
    val recordingInProgress = tilawaState is TilawaRecordingState.Starting ||
        tilawaState is TilawaRecordingState.Recording ||
        tilawaState is TilawaRecordingState.Processing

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
                    enabled = !recordingInProgress,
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
                recordingState = tilawaState,
                onStartRecording = onStartTilawaRecording,
                onStopRecording = onStopTilawaRecording,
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
    recordingState: TilawaRecordingState,
    onStartRecording: (Int, Int, Int) -> Unit,
    onStopRecording: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { QuranCorpusRepository(context.assets) }
    var selectedSurah by rememberSaveable { mutableIntStateOf(1) }
    var surahMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedAyah by rememberSaveable { mutableIntStateOf(1) }
    val listState = rememberLazyListState()
    var chapter by remember { mutableStateOf<QuranChapter?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var canonicalOrderStart by remember { mutableIntStateOf(1) }
    val recordingInProgress = recordingState is TilawaRecordingState.Starting ||
        recordingState is TilawaRecordingState.Recording ||
        recordingState is TilawaRecordingState.Processing

    LaunchedEffect(selectedSurah) {
        selectedAyah = 1
    }

    LaunchedEffect(selectedAyah, chapter, isLoading) {
        if (chapter != null && !isLoading) {
            // Four fixed sections precede the ayah cards in the loaded reader.
            listState.animateScrollToItem(index = 4 + selectedAyah - 1)
        }
    }

    LaunchedEffect(selectedSurah, repository) {
        isLoading = true
        chapter = null
        loadError = null
        val result = withContext(Dispatchers.IO) {
            runCatching {
                repository.loadChapter(selectedSurah) to repository.canonicalOrderStart(selectedSurah)
            }
        }
        result.onSuccess { (loadedChapter, canonicalStart) ->
            chapter = loadedChapter
            canonicalOrderStart = canonicalStart
        }.onFailure { loadError = it.message ?: "Data surah tidak dapat dibaca." }
        isLoading = false
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("tilawa-content"),
        state = listState,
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
                            enabled = selectedSurah > 1 && !recordingInProgress,
                            onClick = { selectedSurah -= 1 },
                        ) {
                            Text("Sebelumnya")
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Surah " + selectedSurah + " / 114",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Button(
                                enabled = !recordingInProgress,
                                onClick = { surahMenuExpanded = true },
                            ) {
                                Text("Pilih surah")
                            }
                            DropdownMenu(
                                expanded = surahMenuExpanded,
                                onDismissRequest = { surahMenuExpanded = false },
                            ) {
                                (1..114).forEach { surahNumber ->
                                    DropdownMenuItem(
                                        text = { Text("Surah $surahNumber") },
                                        onClick = {
                                            selectedSurah = surahNumber
                                            surahMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = selectedSurah < 114 && !recordingInProgress,
                            onClick = { selectedSurah += 1 },
                        ) {
                            Text("Berikutnya")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = selectedAyah > 1 && !recordingInProgress && chapter != null,
                            onClick = { selectedAyah -= 1 },
                        ) {
                            Text("Ayat sebelumnya")
                        }
                        Text(
                            text = "Ayat $selectedAyah / ${chapter?.verses?.size ?: "—"}",
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = chapter != null &&
                                selectedAyah < (chapter?.verses?.size ?: 0) &&
                                !recordingInProgress,
                            onClick = { selectedAyah += 1 },
                        ) {
                            Text("Ayat berikutnya")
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

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Pemeriksaan bacaan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    when (val state = recordingState) {
                        TilawaRecordingState.Idle -> Text(
                            text = "Tekan Mulai untuk merekam bacaan surah yang sedang dipilih. Mikrofon hanya aktif setelah izin diberikan dan tindakan ini dilakukan.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        is TilawaRecordingState.Starting -> Text(
                            text = "Menyiapkan mesin Tilawa untuk Surah ${state.surah}…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        is TilawaRecordingState.Recording -> {
                            Text(
                                text = "Mikrofon aktif • Surah ${state.surah} • ${formatRecordingDuration(state.elapsedMs)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = state.currentAyah?.let { ayah ->
                                    "Posisi bacaan terdeteksi: ayat $ayah" +
                                        (state.currentWordIndex?.let { ", kata ke-$it" } ?: "")
                                } ?: "Mendengarkan bacaan dan mencari posisi ayat…",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = when {
                                    state.currentAyah != null && state.currentWordIndex != null ->
                                        "Penanda kata aktif: ayat ${state.currentAyah}, kata ${state.currentWordIndex}. Penanda bersifat sementara."
                                    state.currentAyah != null ->
                                        "Ayat terdeteksi; menunggu posisi kata yang terkunci."
                                    else -> "Belum ada posisi bacaan yang dapat dipastikan."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            if (state.provisionalFindingCount > 0) {
                                Text(
                                    text = "${state.provisionalFindingCount} indikasi sementara terdeteksi. Ini bukan keputusan akhir.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                        is TilawaRecordingState.Processing -> Text(
                            text = "Merekam selesai. Menyelesaikan analisis Surah ${state.surah}…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        is TilawaRecordingState.Completed -> {
                            val assessment = state.assessment
                            val resultText = when (assessment.outcome) {
                                AssessmentOutcome.MISMATCHED ->
                                    "Ada indikasi ketidaksesuaian bacaan. Periksa kembali ayat dan temuan yang ditampilkan."
                                AssessmentOutcome.UNCERTAIN ->
                                    "Bacaan belum dapat dipastikan oleh mesin. Hasil ini bukan penilaian lulus."
                                AssessmentOutcome.TECHNICAL_FAILURE ->
                                    if (assessment.model.modelId == "unavailable") {
                                        "Perekaman belum dimulai: aset model, verifier, dan reference Tilawa belum disertakan di APK karena masih menunggu penyelesaian izin distribusi."
                                    } else {
                                        "Pemeriksaan gagal secara teknis. Periksa kesiapan mesin Tilawa dan input audio."
                                    }
                                AssessmentOutcome.MATCHED ->
                                    "Sinyal bacaan selesai diproses, tetapi belum menjadi keputusan kelulusan."
                            }
                            Text(resultText, style = MaterialTheme.typography.bodyMedium)
                            if (assessment.findings.isNotEmpty()) {
                                Text(
                                    text = "Indikasi yang perlu ditinjau: ${assessment.findings.size}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                        is TilawaRecordingState.Failed -> Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    when (recordingState) {
                        is TilawaRecordingState.Recording -> Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onStopRecording,
                        ) {
                            Text("Hentikan & periksa bacaan")
                        }
                        is TilawaRecordingState.Starting,
                        is TilawaRecordingState.Processing -> Button(
                            modifier = Modifier.fillMaxWidth(),
                            enabled = false,
                            onClick = {},
                        ) {
                            Text("Menyiapkan pemeriksaan…")
                        }
                        else -> Button(
                            modifier = Modifier.fillMaxWidth(),
                            enabled = chapter != null && !isLoading && loadError == null,
                            onClick = {
                                val loadedChapter = chapter ?: return@Button
                                onStartRecording(
                                    selectedSurah,
                                    loadedChapter.verses.size,
                                    canonicalOrderStart,
                                )
                            },
                        ) {
                            Text("Mulai rekam bacaan")
                        }
                    }
                    Text(
                        text = "Audio diproses lokal di perangkat, tidak disimpan sebagai file rekaman, dan tidak diunggah. Hasil mesin bersifat bantuan dan bukan keputusan kelulusan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
        chapter?.let { loadedChapter ->
            val assessment = (recordingState as? TilawaRecordingState.Completed)?.assessment
            items(
                items = loadedChapter.verses,
                key = { verse -> verse.number },
            ) { verse ->
                val live = recordingState as? TilawaRecordingState.Recording
                val wordIndex = live?.takeIf { it.currentAyah == verse.number }?.currentWordIndex
                val findings = assessment?.findings.orEmpty().filter { finding ->
                    finding.location?.let { location ->
                        location.surahNumber == loadedChapter.number &&
                            location.ayahNumber == verse.number
                    } == true
                }
                val unclear = assessment?.coverage?.unclearAyahs.orEmpty().any {
                    it.surahNumber == loadedChapter.number && it.ayahNumber == verse.number
                }
                val ayahResult = assessment?.let {
                    when {
                        it.outcome == AssessmentOutcome.TECHNICAL_FAILURE ->
                            "Tidak dinilai: pemeriksaan gagal secara teknis."
                        findings.isNotEmpty() ->
                            "Perlu diperbaiki: ada indikasi ketidaksesuaian bacaan (${findings.size})."
                        unclear ->
                            "Belum dapat dinilai: posisi atau kecocokan bacaan ayat ini belum pasti."
                        it.outcome == AssessmentOutcome.MATCHED ->
                            "Sesuai dengan referensi pada cakupan yang berhasil diperiksa."
                        else ->
                            "Belum ada kesalahan terkonfirmasi. Ini belum cukup untuk menyatakan ayat benar."
                    }
                }
                TilawaVerseCard(verse, wordIndex, ayahResult)
            }
        }

    }
}

@Composable
private fun TilawaVerseCard(
    verse: QuranVerse,
    liveWordIndex: Int? = null,
    ayahResult: String? = null,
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
            val arabicDisplay = buildAnnotatedString {
                val words = verse.arabicText.trim().split(Regex("\\s+"))
                words.forEachIndexed { index, word ->
                    if (index > 0) append(" ")
                    if (liveWordIndex == index + 1) {
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                background = MaterialTheme.colorScheme.primaryContainer,
                                fontWeight = FontWeight.Bold,
                            ),
                        ) {
                            append(word)
                        }
                    } else {
                        append(word)
                    }
                }
            }
            Text(
                text = arabicDisplay,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.End,
            )
            if (liveWordIndex != null) {
                Text(
                    text = "Sedang dibaca • kata ke-$liveWordIndex (indikator sementara)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            ayahResult?.let { result ->
                Text(
                    text = result,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (result.startsWith("Perlu diperbaiki")) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                )
            }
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


private fun formatRecordingDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}
