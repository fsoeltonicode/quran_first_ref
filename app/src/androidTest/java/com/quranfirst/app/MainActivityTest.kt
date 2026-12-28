package com.quranfirst.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.SelectableTargetApp
import com.quranfirst.app.presentation.focus.TargetAppPickerCard
import com.quranfirst.app.ui.theme.QuranFirstTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun showsFocusCapabilityProbesAndDiagnosticExport() {
        composeRule.onNodeWithText("Quran First").assertIsDisplayed()
        composeRule.onNodeWithText("Aplikasi untuk sesi ini")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Tambah aplikasi")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Belum ada aplikasi dipilih.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Deteksi aplikasi foreground", substring = true)
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Uji event aplikasi terakhir")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Uji overlay manual", substring = true)
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Uji sesi fokus latar belakang", substring = true)
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Mulai sesi fokus uji")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hentikan sesi fokus uji")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Mulai uji overlay")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Ekspor laporan diagnostik")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("konten tilawah, verifikasi bacaan", substring = true)
            .performScrollTo().assertIsDisplayed()
    }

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
