package com.quranfirst.app.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import kotlinx.coroutines.delay

private enum class EntryDestination {
    SPLASH,
    ONBOARDING,
    DASHBOARD,
    ACTIVITY,
    FOCUS_SETUP,
}

/**
 * Owns only the app-entry navigation state. Focus capability and duration
 * remain owned by the existing application coordinator and persistence layer.
 */
@Composable
internal fun QuranFirstEntryFlow(
    onboardingComplete: Boolean?,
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
    val destination = runCatching { EntryDestination.valueOf(destinationName) }
        .getOrDefault(EntryDestination.SPLASH)

    LaunchedEffect(onboardingComplete) {
        when {
            onboardingComplete == null -> Unit
            destination == EntryDestination.SPLASH -> {
                delay(550L)
                destinationName = if (onboardingComplete) {
                    EntryDestination.DASHBOARD.name
                } else {
                    EntryDestination.ONBOARDING.name
                }
            }
            destination == EntryDestination.ONBOARDING && onboardingComplete -> {
                // Reconcile a restored Activity state with the durable completion flag.
                destinationName = EntryDestination.DASHBOARD.name
            }
            destination == EntryDestination.DASHBOARD && !onboardingComplete -> {
                // A stale restored dashboard must not bypass first-run setup.
                destinationName = EntryDestination.ONBOARDING.name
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
        EntryDestination.SPLASH -> QuranFirstSplashScreen()
        EntryDestination.ONBOARDING -> QuranFirstOnboardingScreen(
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
                onCompleteOnboarding()
                destinationName = EntryDestination.DASHBOARD.name
            },
        )
        EntryDestination.DASHBOARD -> QuranFirstDashboardScreen(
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
