package com.quranfirst.app.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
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
import com.quranfirst.app.data.verification.TilawaLocalAssetBundle
import com.quranfirst.app.application.verification.TilawaRecordingState
import com.quranfirst.app.domain.verification.AssessmentFinding
import com.quranfirst.app.domain.verification.AssessmentOutcome
import com.quranfirst.app.domain.verification.FindingCertainty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    quranCorpusRepository: QuranCorpusRepository,
    tilawaAssetBundle: TilawaLocalAssetBundle,
    tilawaState: TilawaRecordingState,
    onStartTilawaRecording: (Int, Int, Int, Int) -> Unit,
    onStopTilawaRecording: () -> Unit,
    startOnFocus: Boolean = false,
    onExitFocusSetup: () -> Unit = {},
    focusContent: @Composable (Modifier, (() -> Unit)?) -> Unit,
) {
    var selectedModule by rememberSaveable(startOnFocus) {
        mutableStateOf(if (startOnFocus) QuranFirstModule.FOCUS.name else QuranFirstModule.TILAWA.name)
    }
    val activeModule = runCatching { QuranFirstModule.valueOf(selectedModule) }
        .getOrDefault(QuranFirstModule.TILAWA)
    val recordingInProgress = tilawaState is TilawaRecordingState.Starting ||
        tilawaState is TilawaRecordingState.Listening ||
        tilawaState is TilawaRecordingState.Recording ||
        tilawaState is TilawaRecordingState.Processing

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (!startOnFocus) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 8.dp) {
                    NavigationBarItem(
                        modifier = Modifier.testTag("navigation-tilawa"),
                        selected = activeModule == QuranFirstModule.TILAWA,
                        onClick = { selectedModule = QuranFirstModule.TILAWA.name },
                        icon = { Text("◉", color = MaterialTheme.colorScheme.primary) },
                        label = { Text("Tilawah") },
                    )
                    NavigationBarItem(
                        selected = activeModule == QuranFirstModule.FOCUS,
                        enabled = !recordingInProgress,
                        onClick = { selectedModule = QuranFirstModule.FOCUS.name },
                        icon = { Text("◎", color = MaterialTheme.colorScheme.secondary) },
                        label = { Text("Android Focus") },
                    )
                }
            }
        },
    ) { innerPadding ->
        when (activeModule) {
            QuranFirstModule.TILAWA -> TilawaHomeScreen(
                modifier = Modifier.padding(innerPadding),
                quranCorpusRepository = quranCorpusRepository,
                tilawaAssetBundle = tilawaAssetBundle,
                recordingState = tilawaState,
                onStartRecording = onStartTilawaRecording,
                onStopRecording = onStopTilawaRecording,
            )
            QuranFirstModule.FOCUS -> focusContent(
                Modifier.padding(innerPadding),
                if (startOnFocus) onExitFocusSetup else null,
            )
        }
    }
}

@Composable
private fun TilawaHomeScreen(
    modifier: Modifier = Modifier,
    quranCorpusRepository: QuranCorpusRepository,
    tilawaAssetBundle: TilawaLocalAssetBundle,
    recordingState: TilawaRecordingState,
    onStartRecording: (Int, Int, Int, Int) -> Unit,
    onStopRecording: () -> Unit,
) {
    val repository = quranCorpusRepository
    val tilawaAssets = tilawaAssetBundle
    var selectedSurah by rememberSaveable { mutableIntStateOf(1) }
    var surahMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedAyah by rememberSaveable { mutableIntStateOf(1) }
    var autoAdvanceEnabled by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var chapter by remember { mutableStateOf<QuranChapter?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var canonicalOrderStart by remember { mutableIntStateOf(1) }
    var tilawaReferenceWords by remember { mutableStateOf<List<String>>(emptyList()) }
    var referenceWordsCoordinate by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var referenceWordsLoadError by remember { mutableStateOf<String?>(null) }
    val referenceWordsReady = referenceWordsCoordinate == (selectedSurah to selectedAyah) &&
        tilawaReferenceWords.isNotEmpty()
    val recordingInProgress = recordingState is TilawaRecordingState.Starting ||
        recordingState is TilawaRecordingState.Listening ||
        recordingState is TilawaRecordingState.Recording ||
        recordingState is TilawaRecordingState.Processing

    LaunchedEffect(selectedSurah) {
        selectedAyah = 1
    }

    LaunchedEffect(recordingState, autoAdvanceEnabled, selectedSurah, selectedAyah, chapter) {
        val completed = recordingState as? TilawaRecordingState.Completed
        if (
            autoAdvanceEnabled &&
            completed?.autoDetected == true &&
            completed.assessment.outcome != AssessmentOutcome.TECHNICAL_FAILURE &&
            completed.surah == selectedSurah &&
            completed.ayah == selectedAyah &&
            selectedAyah < (chapter?.verses?.size ?: 0)
        ) {
            // Leave time for the result card to be read before moving on.
            delay(1_000L)
            selectedAyah += 1
        }
    }

    LaunchedEffect(selectedSurah, selectedAyah) {
        tilawaReferenceWords = emptyList()
        referenceWordsCoordinate = null
        referenceWordsLoadError = null
        val requestedCoordinate = selectedSurah to selectedAyah
        val result = withContext(Dispatchers.IO) {
            runCatching { tilawaAssets.referenceWords(requestedCoordinate.first, requestedCoordinate.second) }
        }
        result.onSuccess { words ->
            tilawaReferenceWords = words
            referenceWordsCoordinate = requestedCoordinate
        }.onFailure {
            referenceWordsLoadError = "Referensi kata ayat tidak dapat dimuat. Pemeriksaan bacaan dinonaktifkan."
        }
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
        modifier = modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, Color(0xFFF0F2FA), Color(0xFFF8F7FC))))
            .testTag("tilawa-content"),
        state = listState,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary),
                            ),
                            MaterialTheme.shapes.medium,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("QF", color = Color.White, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "QURAN FIRST",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = "Tilawah",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Mushaf Standar Indonesia",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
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
                Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                    Text(
                        text = "Data surah gagal dimuat: " + loadError,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Pemeriksaan bacaan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Lanjut otomatis", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Pindah ke ayat berikutnya setelah akhir ayat terdeteksi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Switch(
                            checked = autoAdvanceEnabled,
                            onCheckedChange = { autoAdvanceEnabled = it },
                            enabled = !recordingInProgress,
                        )
                    }
                    when (val state = recordingState) {
                        TilawaRecordingState.Idle -> Text(
                            text = "Pilih satu ayat lalu tekan Mulai. Aplikasi mendeteksi awal bacaan dan dapat mendeteksi akhir ayat setelah kata terakhir terkunci. Tombol hentikan manual tetap tersedia.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        is TilawaRecordingState.Starting -> Text(
                            text = "Menyiapkan pemeriksaan Surah ${state.surah}, Ayat ${state.ayah}…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        is TilawaRecordingState.Listening -> Text(
                            text = "● MIKROFON AKTIF • Menunggu suara bacaan • Surah ${state.surah} : Ayat ${state.ayah} • ${formatRecordingDuration(state.elapsedMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        is TilawaRecordingState.Recording -> {
                            Text(
                                text = "● SEDANG MEMBACA • Surah ${state.surah} : Ayat ${state.ayah} • ${formatRecordingDuration(state.elapsedMs)}",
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
                            text = if (state.autoDetected) {
                                "Akhir bacaan Surah ${state.surah}, Ayat ${state.ayah} terdeteksi. Sedang menyelesaikan pemeriksaan…"
                            } else {
                                "Perekaman dihentikan. Sedang memeriksa Surah ${state.surah}, Ayat ${state.ayah}…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        is TilawaRecordingState.Cancelled -> Text(
                            text = "Sesi bacaan Surah ${state.surah}, Ayat ${state.ayah} dibatalkan karena aplikasi berpindah ke latar belakang. Mulai ulang untuk melanjutkan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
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
                                        "Pemeriksaan belum berjalan: aset model Tilawa dan referensi resminya belum tersedia di APK. Hasil benar/salah belum dapat diberikan."
                                    } else {
                                        "Pemeriksaan gagal secara teknis. Periksa kesiapan mesin Tilawa dan input audio."
                                    }
                                AssessmentOutcome.MATCHED ->
                                    "Sinyal bacaan selesai diproses, tetapi belum menjadi keputusan kelulusan."
                            }
                            Text(resultText, style = MaterialTheme.typography.bodyMedium)
                            if (state.autoDetected) {
                                Text(
                                    text = "Akhir ayat terdeteksi otomatis berdasarkan posisi kata terakhir dan jeda hening. Ini bukan penilaian benar/salah.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            Text(
                                text = "Hasil hanya berlaku untuk Ayat ${state.ayah}. Ayat lain harus diperiksa pada sesi masing-masing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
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

                    referenceWordsLoadError?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    when (recordingState) {
                        is TilawaRecordingState.Listening,
                        is TilawaRecordingState.Recording -> Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onStopRecording,
                        ) {
                            Text("Hentikan & periksa manual")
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
                            enabled = chapter != null && !isLoading && loadError == null && referenceWordsReady,
                            onClick = {
                                if (chapter == null || !referenceWordsReady) return@Button
                                onStartRecording(
                                    selectedSurah,
                                    selectedAyah,
                                    canonicalOrderStart + selectedAyah - 1,
                                    tilawaReferenceWords.size,
                                )
                            },
                        ) {
                            Text(if (referenceWordsReady) "Mulai rekam bacaan" else "Menyiapkan referensi ayat…")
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
                val ayahResult = assessment
                    ?.takeIf { it.passage.start.ayahNumber == verse.number }
                    ?.let {
                        when {
                            it.outcome == AssessmentOutcome.TECHNICAL_FAILURE ->
                                "TIDAK DINILAI • Pemeriksaan gagal secara teknis."
                            findings.any { it.certainty == FindingCertainty.CONFIRMED } ->
                                "PERLU DIPERBAIKI • AI mengonfirmasi ketidaksesuaian pada kata yang ditandai."
                            findings.isNotEmpty() ->
                                "ADA INDIKASI • Periksa kata yang ditandai; sebagian temuan belum terkonfirmasi."
                            unclear || it.outcome == AssessmentOutcome.UNCERTAIN ->
                                "BELUM DAPAT DIPASTIKAN • AI belum memiliki bukti cukup untuk menyatakan ayat benar."
                            it.outcome == AssessmentOutcome.MISMATCHED ->
                                "PERLU DITINJAU • AI mendeteksi ketidaksesuaian pada ayat ini."
                            it.outcome == AssessmentOutcome.MATCHED ->
                                "SESUAI • Hasil cocok dengan referensi pada cakupan yang diperiksa."
                            else -> "BELUM DINILAI"
                        }
                    }
                TilawaVerseCard(
                    verse = verse,
                    liveWordIndex = wordIndex,
                    ayahResult = ayahResult,
                    referenceWords = if (verse.number == selectedAyah) tilawaReferenceWords else emptyList(),
                    wordFindings = findings,
                )
            }
        }

    }
}

@Composable
private fun TilawaVerseCard(
    verse: QuranVerse,
    liveWordIndex: Int? = null,
    ayahResult: String? = null,
    referenceWords: List<String> = emptyList(),
    wordFindings: List<AssessmentFinding> = emptyList(),
) {
    val colors = MaterialTheme.colorScheme
    val alignment = remember(verse.arabicText, referenceWords) {
        if (referenceWords.isEmpty()) null else {
            QuranWordAligner.align(
                msiDisplayText = verse.arabicText,
                tilawaReferenceWords = referenceWords,
            )
        }
    }
    val findingsByWord = wordFindings
        .filter { it.wordIndex != null }
        .associateBy { it.wordIndex }
    val annotatedArabic = remember(
        verse.arabicText,
        alignment,
        liveWordIndex,
        wordFindings,
        colors,
    ) {
        buildAnnotatedString {
            var cursor = 0
            alignment?.wordRanges?.forEachIndexed { index, range ->
                if (range == null || range.start < cursor || range.endExclusive > verse.arabicText.length) {
                    return@forEachIndexed
                }
                append(verse.arabicText.substring(cursor, range.start))
                val finding = findingsByWord[index + 1]
                val highlightStyle = when {
                    finding?.certainty == FindingCertainty.CONFIRMED -> SpanStyle(
                        color = colors.onErrorContainer,
                        background = colors.errorContainer,
                        fontWeight = FontWeight.Bold,
                    )
                    finding != null -> SpanStyle(
                        color = colors.onTertiaryContainer,
                        background = colors.tertiaryContainer,
                        fontWeight = FontWeight.Bold,
                    )
                    liveWordIndex == index + 1 -> SpanStyle(
                        color = colors.onPrimaryContainer,
                        background = colors.primaryContainer,
                        fontWeight = FontWeight.Bold,
                    )
                    else -> null
                }
                val wordText = verse.arabicText.substring(range.start, range.endExclusive)
                if (highlightStyle == null) {
                    append(wordText)
                } else {
                    withStyle(highlightStyle) { append(wordText) }
                }
                cursor = range.endExclusive
            }
            append(verse.arabicText.substring(cursor))
        }
    }

    Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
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
            // Render only the verbatim MSI source string. Tilawa's 1-based
            // word index is mapped to this text; the SDK reference text is
            // never rendered as a second Arabic line.
            Text(
                text = annotatedArabic,
                modifier = Modifier.fillMaxWidth().testTag("msi-arabic-text-${verse.number}"),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.End,
            )
            liveWordIndex?.let { wordIndex ->
                val mapped = alignment?.rangeForWord(wordIndex) != null
                Text(
                    text = if (mapped) {
                        "Posisi bacaan sementara • kata ke-$wordIndex"
                    } else {
                        "Posisi bacaan terdeteksi; penanda kata belum dapat dipetakan dengan aman ke teks MSI."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            wordFindings.forEach { finding ->
                val mapped = finding.wordIndex?.let { alignment?.rangeForWord(it) != null } == true
                val wordLabel = finding.wordIndex?.let {
                    if (mapped) "Kata ke-$it" else "Kata ke-$it (tidak ditandai pada teks MSI)"
                } ?: "Lokasi kata belum tersedia"
                val categoryLabel = when (finding.category) {
                    com.quranfirst.app.domain.verification.StageAFindingCategory.POSSIBLE_SUBSTITUTION -> "kemungkinan kata tertukar"
                    com.quranfirst.app.domain.verification.StageAFindingCategory.POSSIBLE_OMISSION -> "kemungkinan kata terlewat"
                    com.quranfirst.app.domain.verification.StageAFindingCategory.POSSIBLE_INSERTION -> "kemungkinan ada kata tambahan"
                    com.quranfirst.app.domain.verification.StageAFindingCategory.POSSIBLE_REPETITION -> "kemungkinan pengulangan"
                    com.quranfirst.app.domain.verification.StageAFindingCategory.UNCLEAR_ALIGNMENT -> "posisi bacaan belum jelas"
                }
                val certaintyLabel = when (finding.certainty) {
                    FindingCertainty.CONFIRMED -> "terkonfirmasi oleh mesin"
                    FindingCertainty.SUSPECTED -> "indikasi, perlu konfirmasi"
                    FindingCertainty.UNCERTAIN -> "belum cukup yakin"
                }
                Text(
                    text = "$wordLabel • $categoryLabel • $certaintyLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (finding.certainty == FindingCertainty.CONFIRMED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    },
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
