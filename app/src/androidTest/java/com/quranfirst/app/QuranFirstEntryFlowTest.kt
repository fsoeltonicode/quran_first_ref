package com.quranfirst.app

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitUntil
import com.quranfirst.app.application.focus.FocusPrototypeUiState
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

    @Test
    fun firstRunReviewsFocusAndDurationBeforeCompletingOnboarding() {
        val selectedDurations = mutableListOf<Int>()
        var completionCount = 0

        composeRule.setContent {
            EntryFlowHarness(
                onboardingComplete = false,
                onDurationChanged = { minutes ->
                    selectedDurations.add(minutes)
                    Unit
                },
                onComplete = { completionCount += 1 },
            )
        }

        composeRule.onNodeWithTag("splash-screen").assertIsDisplayed()
        advancePastSplash()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("onboarding-screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Open Focus settings").performClick()
        composeRule.onNodeWithTag("focus-setup-stub").assertIsDisplayed()
        composeRule.onNodeWithText("Kembali ke onboarding").performClick()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("60m").performClick()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Mulai sekarang").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("dashboard-screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("dashboard-screen").assertIsDisplayed()
        assertEquals(listOf(60), selectedDurations)
        assertEquals(1, completionCount)
    }

    @Test
    fun returningUserSkipsOnboardingAfterSplash() {
        composeRule.setContent {
            EntryFlowHarness(onboardingComplete = true)
        }

        composeRule.onNodeWithTag("splash-screen").assertIsDisplayed()
        advancePastSplash()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("dashboard-screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("dashboard-screen").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding-screen").assertDoesNotExist()
    }

    @Test
    fun failedCompletionKeepsUserOnReviewStep() {
        composeRule.setContent {
            EntryFlowHarness(
                onboardingComplete = false,
                onComplete = { error("synthetic persistence failure") },
            )
        }

        composeRule.onNodeWithTag("splash-screen").assertIsDisplayed()
        advancePastSplash()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("onboarding-screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Open Focus settings").performClick()
        composeRule.onNodeWithText("Kembali ke onboarding").performClick()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Mulai sekarang").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText(
                "Pengaturan belum dapat disimpan. Periksa kembali lalu coba lagi.",
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(
            "Pengaturan belum dapat disimpan. Periksa kembali lalu coba lagi.",
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding-screen").assertIsDisplayed()
    }
}

@androidx.compose.runtime.Composable
private fun EntryFlowHarness(
    onboardingComplete: Boolean,
    onDurationChanged: (Int) -> Unit = {},
    onComplete: suspend () -> Unit = {},
) {
    QuranFirstEntryFlow(
        onboardingComplete = onboardingComplete,
        focusState = FocusPrototypeUiState(),
        onAccessDurationChanged = onDurationChanged,
        onCompleteOnboarding = onComplete,
    ) { _, onExitFocusSetup ->
        Box(Modifier.testTag("focus-setup-stub")) {
            Button(onClick = onExitFocusSetup) { Text("Kembali ke onboarding") }
        }
    }
}
