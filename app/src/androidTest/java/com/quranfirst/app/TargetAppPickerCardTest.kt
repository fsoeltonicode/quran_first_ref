package com.quranfirst.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.SelectableTargetApp
import com.quranfirst.app.presentation.focus.TargetAppPickerCard
import com.quranfirst.app.ui.theme.QuranFirstTheme
import org.junit.Rule
import org.junit.Test

class TargetAppPickerCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun selectedAppShowsIconFriendlyNameAndPackageId() {
        composeRule.setContent {
            QuranFirstTheme {
                TargetAppPickerCard(
                    state = FocusPrototypeUiState(
                        selectableTargetApps = listOf(
                            SelectableTargetApp(
                                packageName = "com.example.whatsapp",
                                displayName = "WhatsApp",
                            ),
                        ),
                        selectedTargetPackages = setOf("com.example.whatsapp"),
                    ),
                    onAddApp = {},
                    onSelectionChanged = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Logo WhatsApp").assertIsDisplayed()
        composeRule.onNodeWithText("WhatsApp").assertIsDisplayed()
        composeRule.onNodeWithText("com.example.whatsapp").assertIsDisplayed()
    }
}
