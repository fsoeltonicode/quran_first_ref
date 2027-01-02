package com.quranfirst.app

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.quranfirst.app.application.entry.OnboardingActivityPlan
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.SelectableTargetApp
import com.quranfirst.app.presentation.QuranFirstEntryFlow
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class QuranFirstEntryFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun disableAutomaticClockAdvance() {
        composeRule.mainClock.autoAdvance = false
    }

    private fun advancePastSplash() {
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
    }

    private fun completePermissionAndTargetSteps() {
        composeRule.onNodeWithText("Lanjut").performClick()
        composeRule.onNodeWithTag("onboarding-step-1").assertIsDisplayed()
        composeRule.onNodeWithText("Lanjut").performClick()
        composeRule.onNodeWithTag("onboarding-step-2").assertIsDisplayed()
    }

    @Test
    fun firstRunCompletesFourStepsAndPersistsSelectedDurationAndActivityPlan() {
        val selectedDurations = mutableListOf<Int>()
        val completedPlans = mutableListOf<OnboardingActivityPlan>()

        composeRule.setContent {
            EntryFlowHarness(
                onboardingComplete = false,
                onDurationChanged = { minutes -> selectedDurations.add(minutes); Unit },
                onComplete = { plan -> completedPlans.add(plan); Unit },
            )
        }

        composeRule.onNodeWithTag("splash-screen").assertIsDisplayed()
        advancePastSplash()
        composeRule.waitForIdle()
        completePermissionAndTargetSteps()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Rentang pilihan", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Lanjut").performClick()
        composeRule.onNodeWithTag("onboarding-step-3").assertIsDisplayed()
        composeRule.onNodeWithText("60m").performClick()
        composeRule.onNodeWithText("Selesaikan setup").performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard-screen").assertIsDisplayed()
        assertEquals(listOf(60), selectedDurations)
        assertEquals(
            listOf(OnboardingActivityPlan()),
            completedPlans,
        )
    }

    @Test
    fun activityStepAllowsHafalanAndSurahSelection() {
        val completedPlans = mutableListOf<OnboardingActivityPlan>()
        composeRule.setContent {
            EntryFlowHarness(
                onboardingComplete = false,
                onComplete = { plan -> completedPlans.add(plan); Unit },
            )
        }

        advancePastSplash()
        composeRule.waitForIdle()
        completePermissionAndTargetSteps()
        composeRule.onNodeWithText("Hafalan").performClick()
        composeRule.onNodeWithText("Surah 1 dari 114").performClick()
        composeRule.onNodeWithText("Surah 2").performClick()
        composeRule.onNodeWithText("Lanjut").performClick()
        composeRule.onNodeWithText("Selesaikan setup").performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf(
                OnboardingActivityPlan(
                    activityType = OnboardingActivityPlan.HAFALAN,
                    surahNumber = 2,
                    startingAyah = 1,
                    ayahCount = 1,
                ),
            ),
            completedPlans,
        )
    }

    @Test
    fun returningUserSkipsOnboardingAfterSplash() {
        composeRule.setContent {
            EntryFlowHarness(onboardingComplete = true)
        }

        composeRule.onNodeWithTag("splash-screen").assertIsDisplayed()
        advancePastSplash()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard-screen").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("onboarding-screen").fetchSemanticsNodes().size)
    }

    @Test
    fun failedCompletionKeepsUserOnDurationStep() {
        composeRule.setContent {
            EntryFlowHarness(
                onboardingComplete = false,
                onComplete = { error("synthetic persistence failure") },
            )
        }

        advancePastSplash()
        composeRule.waitForIdle()
        completePermissionAndTargetSteps()
        composeRule.onNodeWithText("Lanjut").performClick()
        composeRule.onNodeWithText("Selesaikan setup").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(
            "Pengaturan belum dapat disimpan. Periksa kembali lalu coba lagi.",
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding-step-3").assertIsDisplayed()
    }
}

@androidx.compose.runtime.Composable
private fun EntryFlowHarness(
    onboardingComplete: Boolean,
    onDurationChanged: (Int) -> Unit = {},
    onComplete: suspend (OnboardingActivityPlan) -> Unit = {},
) {
    val focusState = FocusPrototypeUiState(
        selectableTargetApps = listOf(
            SelectableTargetApp(
                packageName = "com.example.target",
                displayName = "Example Target",
            ),
        ),
        selectedTargetPackages = setOf("com.example.target"),
    )
    QuranFirstEntryFlow(
        onboardingComplete = onboardingComplete,
        focusState = focusState,
        activityPlan = OnboardingActivityPlan(),
        onOpenUsageSettings = {},
        onOpenOverlaySettings = {},
        onOpenNotificationSettings = {},
        onAddTargetApp = {},
        onTargetAppSelectionChanged = { _, _ -> },
        onCatalogTargetAppSelectionChanged = { _, _ -> },
        onDismissTargetAppPicker = {},
        loadVerseCount = { 286 },
        onAccessDurationChanged = onDurationChanged,
        onCompleteOnboarding = onComplete,
    ) { _, onExitFocusSetup ->
        Box(Modifier.testTag("focus-setup-stub")) {
            Button(onClick = onExitFocusSetup) { Text("Kembali ke onboarding") }
        }
    }
}
