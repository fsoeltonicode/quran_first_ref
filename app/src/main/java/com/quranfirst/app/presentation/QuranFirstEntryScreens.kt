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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quranfirst.app.application.focus.FocusPrototypeUiState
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
            Text("Your Journey. Your Progress.", color = AppMuted,
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(42.dp))
            Box(Modifier.size(width = 34.dp, height = 4.dp).clip(CircleShape).background(PrimaryGradient))
        }
        Text(
            "A calmer way to build consistency",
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
    focusSetupVisited: Boolean,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onOpenFocusSetup: () -> Unit,
    onAccessDurationChanged: (Int) -> Unit,
    onComplete: suspend () -> Unit,
) {
    var isCompleting by rememberSaveable { mutableStateOf(false) }
    var completionError by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusReady = focusState.focusSetupReady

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
                    Text("SETUP", color = AppMuted, style = MaterialTheme.typography.labelSmall)
                }
                HorizontalStepper(activeStep = step)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("STEP 0${step + 1} / 04", color = AppIndigo,
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    val heading = when (step) {
                        0 -> "Make every moment count."
                        1 -> "Set up your Focus."
                        2 -> "Choose your rhythm."
                        else -> "You're ready to begin."
                    }
                    Text(heading, color = AppInk, style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold)
                    Text(
                        when (step) {
                            0 -> "Build a more intentional routine for tilawah and memorization, one session at a time."
                            1 -> "Connect the Android capabilities and choose which apps Focus should cover. You stay in control of every permission."
                            2 -> "Choose the temporary access duration used after a qualifying activity. You can change it later."
                            else -> "Review your setup. Anything unavailable can be configured later from Focus settings."
                        },
                        color = AppMuted,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }

                when (step) {
                    0 -> WelcomeStep()
                    1 -> FocusSetupStep(
                        focusState = focusState,
                        focusSetupVisited = focusSetupVisited,
                        focusReady = focusReady,
                        onOpenFocusSetup = onOpenFocusSetup,
                    )
                    2 -> DurationStep(
                        focusState = focusState,
                        onAccessDurationChanged = onAccessDurationChanged,
                    )
                    else -> ReviewStep(
                        focusState = focusState,
                        focusSetupVisited = focusSetupVisited,
                        focusReady = focusReady,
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
                        ) { Text("Back") }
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
                                        onComplete()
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
                        enabled = !isCompleting && !focusState.accessDurationSaving &&
                            (step != 1 || focusSetupVisited),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppIndigo),
                    ) {
                        Text(
                            when {
                                isCompleting -> "Saving…"
                                step == 3 -> "Mulai sekarang"
                                step == 1 && !focusSetupVisited -> "Buka Focus terlebih dahulu"
                                else -> "Continue"
                            },
                        )
                    }
                }
                Text(
                    "You can change your settings later.",
                    modifier = Modifier.fillMaxWidth(),
                    color = AppMuted,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun HorizontalStepper(activeStep: Int) {
    val labels = listOf("Welcome", "Focus", "Duration", "Ready")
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
private fun WelcomeStep() {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            FeatureRow("01", "Tilawah", "Read and follow your Quran sessions.")
            FeatureRow("02", "Hafalan", "A dedicated memorization experience.")
            FeatureRow("03", "Focus", "Manage distractions with transparent controls.")
        }
    }
}

@Composable
private fun FocusSetupStep(
    focusState: FocusPrototypeUiState,
    focusSetupVisited: Boolean,
    focusReady: Boolean,
    onOpenFocusSetup: () -> Unit,
) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("KESIAPAN FOCUS", color = AppMuted, style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                StatusLabel(if (focusReady) "SIAP DIMULAI" else "PERLU SETUP", focusReady)
            }
            CapabilityRow("Usage Access", focusState.usageAccessGranted)
            CapabilityRow("Izin tampil di atas aplikasi", focusState.overlayPermissionGranted)
            CapabilityRow("Aplikasi target dipilih", focusState.selectedTargetPackages.isNotEmpty(),
                detail = "${focusState.selectedTargetPackages.size} dipilih")
            CapabilityRow("Izin notifikasi", focusState.notificationPermissionGranted)
            CapabilityRow("Notifikasi perangkat aktif", focusState.notificationsEnabled)
            CapabilityRow("Penyimpanan lokal terenkripsi", focusState.encryptedStorageReady)
            Button(
                onClick = onOpenFocusSetup,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppIndigo),
            ) {
                Text(if (focusSetupVisited) "Review Focus settings" else "Open Focus settings")
            }
            Text(
                if (focusSetupVisited) {
                    focusState.focusSetupReadinessMessage
                } else {
                    "Buka halaman Focus untuk memeriksa izin Android, notifikasi, penyimpanan lokal, dan memilih aplikasi target."
                },
                color = AppMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun DurationStep(
    focusState: FocusPrototypeUiState,
    onAccessDurationChanged: (Int) -> Unit,
) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("DURASI AKSES", color = AppMuted, style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold)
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
private fun ReviewStep(
    focusState: FocusPrototypeUiState,
    focusSetupVisited: Boolean,
    focusReady: Boolean,
) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("SETUP SUMMARY", color = AppMuted, style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                StatusLabel(if (focusReady) "SIAP DIMULAI" else "TERBATAS", focusReady)
            }
            SummaryRow("Guided setup", if (focusSetupVisited) "Reviewed" else "Not reviewed")
            SummaryRow("Usage Access", if (focusState.usageAccessGranted) "Aktif" else "Belum aktif")
            SummaryRow("Izin overlay", if (focusState.overlayPermissionGranted) "Aktif" else "Belum aktif")
            SummaryRow("Aplikasi target", "${focusState.selectedTargetPackages.size} dipilih")
            SummaryRow("Izin notifikasi", if (focusState.notificationPermissionGranted) "Aktif" else "Belum aktif")
            SummaryRow("Notifikasi perangkat", if (focusState.notificationsEnabled) "Aktif" else "Nonaktif")
            SummaryRow("Penyimpanan terenkripsi", if (focusState.encryptedStorageReady) "Siap" else "Belum siap")
            SummaryRow("Durasi akses", "${focusState.accessDurationMinutes} menit")
            Text(
                focusState.focusSetupReadinessMessage,
                color = AppMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
internal fun QuranFirstDashboardScreen(
    onOpenTilawah: () -> Unit,
    onOpenFocus: () -> Unit,
) {
    Scaffold(containerColor = Color.Transparent) { insets ->
        Box(Modifier.fillMaxSize().background(EntryGradient).padding(insets)) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 24.dp).testTag("dashboard-screen"),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("QURAN FIRST", color = AppMuted, style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold)
                        Text("Welcome back.", color = AppInk, style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier.size(46.dp).clip(CircleShape).background(PrimaryGradient),
                        contentAlignment = Alignment.Center,
                    ) { Text("QF", color = Color.White, fontWeight = FontWeight.Bold) }
                }
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(PrimaryGradient).padding(22.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("YOUR DAILY JOURNEY", color = Color.White.copy(alpha = 0.82f),
                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text("One step at a time.", color = Color.White,
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("Make today meaningful.", color = Color.White.copy(alpha = 0.9f))
                    }
                }
                Text("Your activities", color = AppInk, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("TILAWAH", color = AppIndigo, style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold)
                        Text("Read Quran", color = AppInk, style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold)
                        Text("Baca Al-Qur'an dan gunakan bantuan pemeriksaan bacaan di perangkat.",
                            color = AppMuted, style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = onOpenTilawah, modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppIndigo)) {
                            Text("Mulai Tilawah")
                        }
                    }
                }
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("HAFALAN", color = AppViolet, style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold)
                        Text("Memorization", color = AppInk, style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold)
                        Text("Mode Hafalan belum tersedia pada build ini.", color = AppMuted)
                        StatusLabel("COMING SOON", false)
                    }
                }
                OutlinedButton(
                    onClick = onOpenFocus,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("Focus settings") }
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
        shadowElevation = 8.dp,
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
