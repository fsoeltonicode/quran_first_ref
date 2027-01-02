package com.quranfirst.app.presentation

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.quranfirst.app.ui.theme.AppCanvas
import com.quranfirst.app.ui.theme.AppCyan
import com.quranfirst.app.ui.theme.AppIndigo
import com.quranfirst.app.ui.theme.AppInk
import com.quranfirst.app.ui.theme.AppLavender
import com.quranfirst.app.ui.theme.AppMuted
import com.quranfirst.app.ui.theme.AppSuccess
import com.quranfirst.app.ui.theme.AppViolet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class EntryDestination {
    SPLASH,
    ONBOARDING,
    DASHBOARD,
    ACTIVITY,
    FOCUS_SETUP,
}

private val EntryGradient = Brush.linearGradient(
    colors = listOf(Color(0xFFF9FAFF), Color(0xFFEAF0FF), Color(0xFFF7F4FF)),
)
private val PrimaryGradient = Brush.linearGradient(
    colors = listOf(AppIndigo, AppViolet, AppCyan),
)

/**
 * Owns only the app-entry navigation state. Focus capability and duration
 * remain owned by the existing application coordinator and persistence layer.
 */
@Composable
internal fun QuranFirstEntryFlow(
    onboardingComplete: Boolean,
    focusState: FocusPrototypeUiState,
    onAccessDurationChanged: (Int) -> Unit,
    onCompleteOnboarding: suspend () -> Unit,
    activityContent: @Composable (
        startOnFocus: Boolean,
        onExitFocusSetup: () -> Unit,
    ) -> Unit,
) {
    var destinationName by rememberSaveable { mutableStateOf(EntryDestination.SPLASH.name) }
    var onboardingStep by rememberSaveable { mutableIntStateOf(0) }
    var focusSetupVisited by rememberSaveable { mutableStateOf(false) }
    var focusSetupReturnToDashboard by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val destination = runCatching { EntryDestination.valueOf(destinationName) }
        .getOrDefault(EntryDestination.SPLASH)

    LaunchedEffect(onboardingComplete) {
        if (destination == EntryDestination.SPLASH) {
            delay(550L)
            destinationName = if (onboardingComplete) {
                EntryDestination.DASHBOARD.name
            } else {
                EntryDestination.ONBOARDING.name
            }
        }
    }

    fun exitFocusSetup() {
        if (!focusSetupReturnToDashboard) focusSetupVisited = true
        destinationName = if (focusSetupReturnToDashboard) {
            EntryDestination.DASHBOARD.name
        } else {
            EntryDestination.ONBOARDING.name
        }
    }

    BackHandler(
        enabled = destination == EntryDestination.ACTIVITY ||
            destination == EntryDestination.FOCUS_SETUP ||
            (destination == EntryDestination.ONBOARDING && onboardingStep > 0),
    ) {
        when (destination) {
            EntryDestination.FOCUS_SETUP -> exitFocusSetup()
            EntryDestination.ACTIVITY -> destinationName = EntryDestination.DASHBOARD.name
            EntryDestination.ONBOARDING -> onboardingStep = (onboardingStep - 1).coerceAtLeast(0)
            else -> Unit
        }
    }

    when (destination) {
        EntryDestination.SPLASH -> SplashScreen()
        EntryDestination.ONBOARDING -> OnboardingScreen(
            step = onboardingStep,
            focusState = focusState,
            focusSetupVisited = focusSetupVisited,
            onBack = { onboardingStep = (onboardingStep - 1).coerceAtLeast(0) },
            onContinue = { onboardingStep = (onboardingStep + 1).coerceAtMost(3) },
            onOpenFocusSetup = {
                focusSetupReturnToDashboard = false
                destinationName = EntryDestination.FOCUS_SETUP.name
            },
            onAccessDurationChanged = onAccessDurationChanged,
            onComplete = {
                scope.launch {
                    runCatching { onCompleteOnboarding() }
                        .onSuccess { destinationName = EntryDestination.DASHBOARD.name }
                        .onFailure { /* Keep the user on the final step; retry remains available. */ }
                }
            },
        )
        EntryDestination.DASHBOARD -> DashboardScreen(
            onOpenTilawah = { destinationName = EntryDestination.ACTIVITY.name },
            onOpenFocus = {
                focusSetupReturnToDashboard = true
                destinationName = EntryDestination.FOCUS_SETUP.name
            },
        )
        EntryDestination.ACTIVITY -> activityContent(false) {
            destinationName = EntryDestination.DASHBOARD.name
        }
        EntryDestination.FOCUS_SETUP -> activityContent(true, ::exitFocusSetup)
    }
}

@Composable
private fun SplashScreen() {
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
private fun OnboardingScreen(
    step: Int,
    focusState: FocusPrototypeUiState,
    focusSetupVisited: Boolean,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onOpenFocusSetup: () -> Unit,
    onAccessDurationChanged: (Int) -> Unit,
    onComplete: () -> Unit,
) {
    var isCompleting by rememberSaveable { mutableStateOf(false) }
    var completionError by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusReady = focusState.usageAccessGranted &&
        focusState.overlayPermissionGranted &&
        focusState.selectedTargetPackages.isNotEmpty()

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
                    .padding(horizontal = 24.dp, vertical = 22.dp),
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
                                    runCatching { onComplete() }
                                        .onFailure { completionError = true }
                                    isCompleting = false
                                }
                            }
                        },
                        enabled = !isCompleting && (step != 1 || focusSetupVisited),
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
                        .background(if (index <= activeStep) PrimaryGradient else AppBorder),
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
                Text("FOCUS READINESS", color = AppMuted, style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                StatusLabel(if (focusReady) "READY" else "NEEDS SETUP", focusReady)
            }
            CapabilityRow("Usage Access", focusState.usageAccessGranted)
            CapabilityRow("Display over other apps", focusState.overlayPermissionGranted)
            CapabilityRow("Target apps selected", focusState.selectedTargetPackages.isNotEmpty(),
                detail = "${focusState.selectedTargetPackages.size} selected")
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
                    "Status di atas diperiksa dari kemampuan Android yang terdeteksi. Izin yang belum aktif tidak dianggap berhasil."
                } else {
                    "Buka halaman Focus untuk meninjau izin Android dan memilih aplikasi target."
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
            Text("ACCESS DURATION", color = AppMuted, style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold)
            Text("${focusState.accessDurationMinutes} min", color = AppInk,
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                focusState.accessDurationOptions.forEach { minutes ->
                    val selected = focusState.accessDurationMinutes == minutes
                    Surface(
                        onClick = { onAccessDurationChanged(minutes) },
                        enabled = focusState.canChangeAccessDuration,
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
                if (focusState.canChangeAccessDuration) {
                    "Default 15 minutes. Duration can be changed while a Focus session is stopped."
                } else {
                    "Duration cannot be changed while a Focus session is active."
                },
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
                StatusLabel(if (focusReady) "READY" else "LIMITED", focusReady)
            }
            SummaryRow("Guided setup", if (focusSetupVisited) "Reviewed" else "Not reviewed")
            SummaryRow("Usage Access", if (focusState.usageAccessGranted) "Enabled" else "Not enabled")
            SummaryRow("Overlay access", if (focusState.overlayPermissionGranted) "Enabled" else "Not enabled")
            SummaryRow("Target apps", "${focusState.selectedTargetPackages.size} selected")
            SummaryRow("Access duration", "${focusState.accessDurationMinutes} minutes")
            if (!focusReady) {
                Text(
                    "Quran First tetap dapat dibuka. Focus akan berstatus terbatas sampai izin dan pilihan aplikasi disiapkan.",
                    color = AppMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Text("Focus capabilities terdeteksi siap. Perilaku overlay tetap best-effort Android.",
                    color = AppMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun DashboardScreen(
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
        Text(detail ?: if (ready) "Ready" else "Needed", color = AppMuted,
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
