package com.quranfirst.app.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.entry.OnboardingActivityPlan
import com.quranfirst.app.presentation.focus.TargetAppPickerCard
import com.quranfirst.app.ui.theme.AppBorder
import com.quranfirst.app.ui.theme.AppIndigo
import com.quranfirst.app.ui.theme.AppInk
import com.quranfirst.app.ui.theme.AppLavender
import com.quranfirst.app.ui.theme.AppMuted
import com.quranfirst.app.ui.theme.AppSuccess
import com.quranfirst.app.ui.theme.AppWarning
import com.quranfirst.app.ui.theme.AppViolet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val EntryGradient = Brush.linearGradient(
    colors = listOf(Color(0xFFF9FAFF), Color(0xFFEAF0FF), Color(0xFFF7F4FF)),
)
private val PrimaryGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF4F60C8), Color(0xFF6553B8), Color(0xFF3C7E9D)),
)

@Composable
internal fun QuranFirstSplashScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(EntryGradient).testTag("splash-screen"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 70.dp, end = 20.dp)
                .size(210.dp).background(
                    Brush.radialGradient(listOf(Color(0x667F8DF2), Color.Transparent)),
                    CircleShape,
                ),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(92.dp).clip(RoundedCornerShape(28.dp))
                    .background(PrimaryGradient),
                contentAlignment = Alignment.Center,
            ) {
                Text("QF", color = Color.White, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineLarge)
            }
            Spacer(Modifier.height(22.dp))
            Text("QURAN FIRST", color = AppInk, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text("Perjalanan tilawah yang lebih terarah.", color = AppMuted,
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(42.dp))
            Box(Modifier.size(width = 34.dp, height = 4.dp).clip(CircleShape).background(PrimaryGradient))
        }
        Text(
            "Mulai kebiasaan baik, satu ayat setiap hari.",
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp),
            color = AppMuted,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
internal fun QuranFirstOnboardingScreen(
    step: Int,
    focusState: FocusPrototypeUiState,
    activityPlan: OnboardingActivityPlan,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onAddTargetApp: () -> Unit,
    onTargetAppSelectionChanged: (String, Boolean) -> Unit,
    onCatalogTargetAppSelectionChanged: (String, Boolean) -> Unit,
    onDismissTargetAppPicker: () -> Unit,
    loadVerseCount: suspend (Int) -> Int,
    onAccessDurationChanged: (Int) -> Unit,
    onComplete: suspend (OnboardingActivityPlan) -> Unit,
) {
    var isCompleting by rememberSaveable { mutableStateOf(false) }
    var completionError by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var activityType by rememberSaveable { mutableStateOf(activityPlan.activityType) }
    var selectedSurah by rememberSaveable { mutableIntStateOf(activityPlan.surahNumber) }
    var startingAyahText by rememberSaveable { mutableStateOf(activityPlan.startingAyah.toString()) }
    var ayahCountText by rememberSaveable { mutableStateOf(activityPlan.ayahCount.toString()) }
    var surahVerseCount by remember { mutableIntStateOf(0) }
    var verseCountError by rememberSaveable { mutableStateOf(false) }
    var surahMenuExpanded by rememberSaveable { mutableStateOf(false) }
    val startingAyah = startingAyahText.toIntOrNull() ?: 0
    val ayahCount = ayahCountText.toIntOrNull() ?: 0

    LaunchedEffect(selectedSurah) {
        verseCountError = false
        try {
            surahVerseCount = loadVerseCount(selectedSurah)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            surahVerseCount = 0
            verseCountError = true
        }
    }

    val validActivityRange = surahVerseCount > 0 &&
        startingAyah in 1..surahVerseCount &&
        ayahCount >= 1 &&
        startingAyah + ayahCount - 1 <= surahVerseCount
    val selectedActivityPlan = OnboardingActivityPlan(
        activityType = activityType,
        surahNumber = selectedSurah,
        startingAyah = startingAyah,
        ayahCount = ayahCount,
    )
    val canContinue = when (step) {
        1 -> focusState.selectedTargetPackages.isNotEmpty() &&
            !focusState.targetAppsLoading && !focusState.targetAppPickerOpen
        2 -> validActivityRange
        else -> true
    }

    Scaffold(containerColor = Color.Transparent) { insets ->
        Box(
            modifier = Modifier.fillMaxSize().background(EntryGradient)
                .padding(insets).testTag("onboarding-screen"),
        ) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 20.dp, end = 8.dp)
                    .size(170.dp).background(
                        Brush.radialGradient(listOf(Color(0x557F8DF2), Color.Transparent)),
                        CircleShape,
                    ),
            )
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 22.dp).testTag("onboarding-step-$step"),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("QURAN FIRST", color = AppInk, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    Text("PENGATURAN", color = AppMuted, style = MaterialTheme.typography.labelSmall)
                }
                HorizontalStepper(activeStep = step)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("LANGKAH 0${step + 1} / 04", color = AppIndigo,
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(
                        when (step) {
                            0 -> "Izin aplikasi"
                            1 -> "Pilih aplikasi target"
                            2 -> "Atur aktivitas Quran"
                            else -> "Atur durasi akses"
                        },
                        color = AppInk, style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        when (step) {
                            0 -> "Aktifkan izin Android yang diperlukan agar Focus dapat bekerja. Status akan diperiksa kembali saat Anda kembali ke aplikasi."
                            1 -> "Pilih satu atau beberapa aplikasi yang akan menjadi target pembatasan Focus."
                            2 -> "Tentukan apakah Anda ingin Tilawah atau Hafalan, lalu pilih surah dan rentang ayat."
                            else -> "Tentukan berapa lama aplikasi target dapat dibuka setelah aktivitas Quran selesai."
                        },
                        color = AppMuted, style = MaterialTheme.typography.bodyLarge,
                    )
                }

                when (step) {
                    0 -> PermissionStep(
                        focusState = focusState,
                        onOpenUsageSettings = onOpenUsageSettings,
                        onOpenOverlaySettings = onOpenOverlaySettings,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                    )
                    1 -> TargetAppsStep(
                        focusState = focusState,
                        onAddTargetApp = onAddTargetApp,
                        onTargetAppSelectionChanged = onTargetAppSelectionChanged,
                        onCatalogTargetAppSelectionChanged = onCatalogTargetAppSelectionChanged,
                        onDismissTargetAppPicker = onDismissTargetAppPicker,
                    )
                    2 -> ActivityPlanStep(
                        activityType = activityType,
                        onActivityTypeChanged = { activityType = it },
                        selectedSurah = selectedSurah,
                        onSurahChanged = {
                            selectedSurah = it
                            startingAyahText = "1"
                        },
                        surahMenuExpanded = surahMenuExpanded,
                        onSurahMenuExpandedChange = { surahMenuExpanded = it },
                        startingAyahText = startingAyahText,
                        onStartingAyahChanged = { startingAyahText = it.filter(Char::isDigit).take(4) },
                        ayahCountText = ayahCountText,
                        onAyahCountChanged = { ayahCountText = it.filter(Char::isDigit).take(4) },
                        surahVerseCount = surahVerseCount,
                        verseCountError = verseCountError,
                        validActivityRange = validActivityRange,
                    )
                    else -> DurationStep(
                        focusState = focusState,
                        onAccessDurationChanged = onAccessDurationChanged,
                        activityPlan = selectedActivityPlan,
                    )
                }

                if (step == 1 && focusState.selectedTargetPackages.isEmpty()) {
                    Text("Pilih minimal satu aplikasi target sebelum melanjutkan.",
                        color = AppWarning, style = MaterialTheme.typography.bodySmall)
                }
                if (step == 2 && !validActivityRange) {
                    Text(
                        when {
                            verseCountError -> "Data jumlah ayat surah belum dapat dimuat. Periksa aset Al-Qur'an."
                            surahVerseCount == 0 -> "Memuat jumlah ayat surah…"
                            else -> "Rentang ayat harus berada dalam surah yang dipilih (1–$surahVerseCount)."
                        },
                        color = AppWarning, style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (completionError) {
                    Text("Pengaturan belum dapat disimpan. Periksa kembali lalu coba lagi.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = onBack,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                        ) { Text("Kembali") }
                    }
                    Button(
                        onClick = {
                            if (step < 3) {
                                onContinue()
                            } else if (!isCompleting) {
                                isCompleting = true
                                completionError = false
                                scope.launch {
                                    try {
                                        onComplete(selectedActivityPlan)
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        completionError = true
                                    } finally {
                                        isCompleting = false
                                    }
                                }
                            }
                        },
                        enabled = !isCompleting && !focusState.accessDurationSaving && canContinue,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppIndigo),
                    ) {
                        Text(
                            when {
                                isCompleting -> "Menyimpan…"
                                step == 3 -> "Selesaikan setup"
                                else -> "Lanjut"
                            },
                        )
                    }
                }
                Text(
                    "Pengaturan dapat diubah kembali melalui menu Focus.",
                    modifier = Modifier.fillMaxWidth(),
                    color = AppMuted, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun HorizontalStepper(activeStep: Int) {
    val labels = listOf("Izin", "Aplikasi", "Aktivitas", "Durasi")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, label ->
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                        .background(
                            if (index <= activeStep) PrimaryGradient
                            else Brush.linearGradient(listOf(AppBorder, AppBorder)),
                        ),
                )
                Text(
                    label,
                    color = if (index == activeStep) AppIndigo else AppMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (index == activeStep) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PermissionStep(
    focusState: FocusPrototypeUiState,
    onOpenUsageSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("IZIN YANG DIPERLUKAN", color = AppMuted,
                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            CapabilityRow("Usage Access", focusState.usageAccessGranted)
            Button(onClick = onOpenUsageSettings, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)) { Text("Aktifkan Usage Access") }
            CapabilityRow("Tampil di atas aplikasi (overlay)", focusState.overlayPermissionGranted)
            Button(onClick = onOpenOverlaySettings, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)) { Text("Aktifkan izin overlay") }
            CapabilityRow("Izin notifikasi", focusState.notificationPermissionGranted)
            CapabilityRow("Notifikasi perangkat", focusState.notificationsEnabled)
            Button(onClick = onOpenNotificationSettings, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)) { Text("Buka pengaturan notifikasi") }
            CapabilityRow("Penyimpanan lokal terenkripsi", focusState.encryptedStorageReady)
            Text(
                "Android akan membuka halaman pengaturan sistem. Setelah kembali, status izin diperiksa ulang. Izin yang belum aktif tetap ditampilkan apa adanya; Anda dapat melanjutkan dan mengaturnya lagi nanti.",
                color = AppMuted, style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun TargetAppsStep(
    focusState: FocusPrototypeUiState,
    onAddTargetApp: () -> Unit,
    onTargetAppSelectionChanged: (String, Boolean) -> Unit,
    onCatalogTargetAppSelectionChanged: (String, Boolean) -> Unit,
    onDismissTargetAppPicker: () -> Unit,
) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("APLIKASI YANG AKAN DIBATASI", color = AppMuted,
                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(
                "Pilih aplikasi yang ingin Anda jadikan target Focus. Daftar aplikasi dibaca dari perangkat dan pilihan tetap berada di perangkat Anda.",
                color = AppMuted, style = MaterialTheme.typography.bodySmall,
            )
            TargetAppPickerCard(
                state = focusState,
                onAddApp = onAddTargetApp,
                onSelectionChanged = onTargetAppSelectionChanged,
                onCatalogSelectionChanged = onCatalogTargetAppSelectionChanged,
                onDismissPicker = onDismissTargetAppPicker,
            )
        }
    }
}

@Composable
private fun ActivityPlanStep(
    activityType: String,
    onActivityTypeChanged: (String) -> Unit,
    selectedSurah: Int,
    onSurahChanged: (Int) -> Unit,
    surahMenuExpanded: Boolean,
    onSurahMenuExpandedChange: (Boolean) -> Unit,
    startingAyahText: String,
    onStartingAyahChanged: (String) -> Unit,
    ayahCountText: String,
    onAyahCountChanged: (String) -> Unit,
    surahVerseCount: Int,
    verseCountError: Boolean,
    validActivityRange: Boolean,
) {
    val startingAyah = startingAyahText.toIntOrNull() ?: 0
    val ayahCount = ayahCountText.toIntOrNull() ?: 0
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("PILIH AKTIVITAS", color = AppMuted,
                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(OnboardingActivityPlan.TILAWAH to "Tilawah",
                    OnboardingActivityPlan.HAFALAN to "Hafalan").forEach { (value, label) ->
                    val selected = activityType == value
                    Surface(
                        onClick = { onActivityTypeChanged(value) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) AppIndigo else Color.White,
                        contentColor = if (selected) Color.White else AppInk,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, if (selected) AppIndigo else AppBorder,
                        ),
                    ) {
                        Text(label, modifier = Modifier.padding(16.dp),
                            textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (activityType == OnboardingActivityPlan.HAFALAN) {
                Text(
                    "Pilihan Hafalan akan disimpan sebagai preferensi. Mode latihan Hafalan belum tersedia pada versi uji ini.",
                    color = AppWarning, style = MaterialTheme.typography.bodySmall,
                )
            }
            Text("PILIH SURAH", color = AppMuted,
                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Button(onClick = { onSurahMenuExpandedChange(true) },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text("Surah $selectedSurah dari 114")
            }
            DropdownMenu(
                expanded = surahMenuExpanded,
                onDismissRequest = { onSurahMenuExpandedChange(false) },
            ) {
                (1..114).forEach { surah ->
                    DropdownMenuItem(
                        text = { Text("Surah $surah") },
                        onClick = {
                            onSurahChanged(surah)
                            onSurahMenuExpandedChange(false)
                        },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = startingAyahText,
                    onValueChange = onStartingAyahChanged,
                    modifier = Modifier.weight(1f),
                    label = { Text("Ayat mulai") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = ayahCountText,
                    onValueChange = onAyahCountChanged,
                    modifier = Modifier.weight(1f),
                    label = { Text("Jumlah ayat") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            Text(
                when {
                    verseCountError -> "Data jumlah ayat tidak berhasil dibaca."
                    surahVerseCount == 0 -> "Memeriksa jumlah ayat surah…"
                    validActivityRange -> "Rentang pilihan: ayat $startingAyahText–${startingAyah + ayahCount - 1} dari $surahVerseCount ayat."
                    else -> "Surah ini memiliki $surahVerseCount ayat. Periksa kembali ayat mulai dan jumlah ayat."
                },
                color = if (validActivityRange) AppSuccess else AppMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun DurationStep(
    focusState: FocusPrototypeUiState,
    onAccessDurationChanged: (Int) -> Unit,
    activityPlan: OnboardingActivityPlan,
) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("DURASI AKSES", color = AppMuted, style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold)
            Text(
                "${if (activityPlan.activityType == OnboardingActivityPlan.TILAWAH) "Tilawah" else "Hafalan"} • Surah ${activityPlan.surahNumber} • Ayat ${activityPlan.startingAyah}–${activityPlan.startingAyah + activityPlan.ayahCount - 1}",
                color = AppMuted, style = MaterialTheme.typography.bodySmall,
            )
            Text("${focusState.accessDurationMinutes} min", color = AppInk,
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                focusState.accessDurationOptions.forEach { minutes ->
                    val selected = focusState.accessDurationMinutes == minutes
                    Surface(
                        onClick = { onAccessDurationChanged(minutes) },
                        enabled = focusState.canChangeAccessDuration && !focusState.accessDurationSaving,
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) AppIndigo else Color.White,
                        contentColor = if (selected) Color.White else AppInk,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, if (selected) AppIndigo else AppBorder,
                        ),
                    ) {
                        Text(
                            "${minutes}m",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Text(
                if (focusState.accessDurationSaving) {
                    "Menyimpan pilihan durasi..."
                } else if (focusState.canChangeAccessDuration) {
                    "Default 15 menit. Durasi hanya dapat diubah saat sesi Focus berhenti."
                } else {
                    "Durasi tidak dapat diubah selama sesi Focus aktif."
                },
                color = AppMuted,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                focusState.accessDurationMessage,
                color = AppMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
internal fun QuranFirstDashboardScreen(
    activityPlan: OnboardingActivityPlan,
    onOpenTilawah: () -> Unit,
    onOpenFocus: () -> Unit,
) {
    Scaffold(containerColor = Color.Transparent) { insets ->
        Box(
            modifier = Modifier.fillMaxSize().background(EntryGradient).padding(insets),
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 22.dp)
                    .testTag("dashboard-screen"),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                            .background(PrimaryGradient),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("QF", color = Color.White, fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.size(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("QURAN FIRST", color = AppMuted,
                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text("Selamat datang kembali", color = AppInk,
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(PrimaryGradient).padding(22.dp),
                ) {
                    Box(
                        modifier = Modifier.align(Alignment.TopEnd).size(116.dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                                ),
                                CircleShape,
                            ),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("PERJALANAN HARI INI", color = Color.White.copy(alpha = 0.82f),
                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text("Mulai dari satu ayat.", color = Color.White,
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("Bangun kebiasaan membaca dengan langkah kecil yang konsisten.",
                            color = Color.White.copy(alpha = 0.92f),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Rencana Anda", color = AppInk,
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    GlassCard {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("AKTIVITAS TERPILIH", color = AppIndigo,
                                    style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                StatusLabel("TERSIMPAN", true)
                            }
                            Text(
                                if (activityPlan.activityType == OnboardingActivityPlan.TILAWAH) "Tilawah" else "Hafalan",
                                color = AppInk, style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Surah ${activityPlan.surahNumber}  ·  Ayat ${activityPlan.startingAyah}–${activityPlan.startingAyah + activityPlan.ayahCount - 1}",
                                color = AppMuted, style = MaterialTheme.typography.bodyMedium,
                            )
                            if (activityPlan.activityType == OnboardingActivityPlan.HAFALAN) {
                                Text("Mode Hafalan belum tersedia pada build ini.",
                                    color = AppWarning, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                Text("Pilih aktivitas", color = AppInk,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                                    .background(AppLavender),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("۞", color = AppIndigo, style = MaterialTheme.typography.headlineSmall)
                            }
                            Spacer(Modifier.size(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("TILAWAH", color = AppIndigo,
                                    style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text("Baca Al-Qur'an", color = AppInk,
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("Lanjutkan membaca dan gunakan pemeriksaan bacaan lokal di perangkat.",
                            color = AppMuted, style = MaterialTheme.typography.bodyMedium)
                        Button(
                            onClick = onOpenTilawah,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppIndigo),
                        ) {
                            Text("Mulai Tilawah", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                                    .background(Color(0xFFF0ECFF)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("ح", color = AppViolet, style = MaterialTheme.typography.headlineSmall)
                            }
                            Spacer(Modifier.size(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("HAFALAN", color = AppViolet,
                                    style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text("Latihan menghafal", color = AppInk,
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                            StatusLabel("SEGERA", false)
                        }
                        Text("Fitur latihan Hafalan sedang disiapkan dan belum dapat digunakan pada versi ini.",
                            color = AppMuted, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                OutlinedButton(
                    onClick = onOpenFocus,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Pengaturan Focus", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun GlassCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().border(
            androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.92f)),
            RoundedCornerShape(24.dp),
        ),
        shape = RoundedCornerShape(24.dp),
        color = Color.White.copy(alpha = 0.82f),
        shadowElevation = 2.dp,
    ) {
        Column(Modifier.padding(20.dp), content = { content() })
    }
}

@Composable
private fun FeatureRow(number: String, title: String, description: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                .background(AppLavender),
            contentAlignment = Alignment.Center,
        ) { Text(number, color = AppIndigo, fontWeight = FontWeight.Bold) }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = AppInk, fontWeight = FontWeight.SemiBold)
            Text(description, color = AppMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CapabilityRow(label: String, ready: Boolean, detail: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (ready) AppSuccess else AppWarning))
        Spacer(Modifier.size(10.dp))
        Text(label, color = AppInk, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.weight(1f))
        Text(detail ?: if (ready) "Aktif" else "Belum aktif", color = AppMuted,
            style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = AppMuted, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.weight(1f))
        Text(value, color = AppInk, style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StatusLabel(label: String, ready: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (ready) Color(0xFFE4F5EE) else Color(0xFFFFF2DE),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            color = if (ready) AppSuccess else AppWarning,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}
