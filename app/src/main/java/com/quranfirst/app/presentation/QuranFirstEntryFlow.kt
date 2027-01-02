package com.quranfirst.app.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private enum class EntryDestination {
    SPLASH,
    ONBOARDING,
    DASHBOARD,
    ACTIVITY,
    FOCUS_SETUP,
}

/**
 * App entry flow: Splash -> first-run onboarding -> Dashboard.
 * The onboarding includes a guided Focus setup step before the user can enter
 * the Dashboard. Existing activity modules remain hosted by QuranFirstRoot.
 */
@Composable
internal fun QuranFirstEntryFlow(
    onboardingComplete: Boolean,
    onCompleteOnboarding: () -> Unit,
    activityContent: @Composable (startOnFocus: Boolean) -> Unit,
) {
    var destinationName by rememberSaveable { mutableStateOf(EntryDestination.SPLASH.name) }
    var focusSetupVisited by rememberSaveable { mutableStateOf(false) }
    var focusSetupReturnToDashboard by rememberSaveable { mutableStateOf(false) }
    val destination = runCatching { EntryDestination.valueOf(destinationName) }
        .getOrDefault(EntryDestination.SPLASH)

    LaunchedEffect(onboardingComplete) {
        if (destination == EntryDestination.SPLASH) {
            delay(500L)
            destinationName = if (onboardingComplete) {
                EntryDestination.DASHBOARD.name
            } else {
                EntryDestination.ONBOARDING.name
            }
        }
    }

    BackHandler(enabled = destination == EntryDestination.ACTIVITY || destination == EntryDestination.FOCUS_SETUP) {
        destinationName = if (destination == EntryDestination.FOCUS_SETUP) {
            if (focusSetupReturnToDashboard) EntryDestination.DASHBOARD.name else EntryDestination.ONBOARDING.name
        } else {
            EntryDestination.DASHBOARD.name
        }
    }

    when (destination) {
        EntryDestination.SPLASH -> SplashScreen()
        EntryDestination.ONBOARDING -> OnboardingScreen(
            focusSetupVisited = focusSetupVisited,
            onOpenFocusSetup = {
                focusSetupVisited = true
                focusSetupReturnToDashboard = false
                destinationName = EntryDestination.FOCUS_SETUP.name
            },
            onComplete = {
                onCompleteOnboarding()
                destinationName = EntryDestination.DASHBOARD.name
            },
        )
        EntryDestination.DASHBOARD -> DashboardScreen(
            onOpenTilawah = { destinationName = EntryDestination.ACTIVITY.name },
            onOpenFocus = {
                focusSetupReturnToDashboard = true
                destinationName = EntryDestination.FOCUS_SETUP.name
            },
        )
        EntryDestination.ACTIVITY -> activityContent(false)
        EntryDestination.FOCUS_SETUP -> activityContent(true)
    }
}

@Composable
private fun SplashScreen() {
    Column(
        modifier = Modifier.fillMaxSize().testTag("splash-screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "QURAN FIRST",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(8.dp))
        Text("Mulai dari Al-Qur'an, lanjutkan dengan fokus.")
    }
}

@Composable
private fun OnboardingScreen(
    focusSetupVisited: Boolean,
    onOpenFocusSetup: () -> Unit,
    onComplete: () -> Unit,
) {
    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp)
                .testTag("onboarding-screen"),
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Selamat datang di Quran First", style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text("Gunakan Tilawah untuk membaca dan berlatih. Setelah aktivitas, Focus membantu memberi ruang dari aplikasi yang mengganggu.")
            Spacer(Modifier.height(24.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Siapkan Focus", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text("Pilih aplikasi yang ingin dibatasi, lalu ikuti petunjuk untuk mengaktifkan akses penggunaan dan izin tampilan di atas aplikasi. Izin hanya aktif setelah kamu menyetujuinya di pengaturan Android.")
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = onOpenFocusSetup, modifier = Modifier.fillMaxWidth()) {
                        Text(if (focusSetupVisited) "Buka kembali pengaturan Focus" else "Buka pengaturan Focus")
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onComplete,
                enabled = focusSetupVisited,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (focusSetupVisited) "Selesai, lanjut ke Dashboard" else "Buka pengaturan Focus terlebih dahulu")
            }
        }
    }
}

@Composable
private fun DashboardScreen(
    onOpenTilawah: () -> Unit,
    onOpenFocus: () -> Unit,
) {
    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp)
                .testTag("dashboard-screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Quran First", style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Dashboard", style = MaterialTheme.typography.titleLarge)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Tilawah", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Baca Al-Qur'an dan gunakan bantuan pemeriksaan bacaan di perangkat.")
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onOpenTilawah, modifier = Modifier.fillMaxWidth()) {
                        Text("Mulai Tilawah")
                    }
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Hafalan", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Mode Hafalan akan tersedia pada tahap implementasi berikutnya.")
                }
            }
            OutlinedButton(onClick = onOpenFocus, modifier = Modifier.fillMaxWidth()) {
                Text("Pengaturan Focus")
            }
        }
    }
}
