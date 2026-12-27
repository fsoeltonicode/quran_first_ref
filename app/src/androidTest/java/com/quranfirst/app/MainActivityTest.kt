package com.quranfirst.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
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
        composeRule.onNodeWithText("Deteksi aplikasi foreground").assertIsDisplayed()
        composeRule.onNodeWithText("Uji event aplikasi terakhir").assertIsDisplayed()
        composeRule.onNodeWithText("Uji overlay manual").assertIsDisplayed()
        composeRule.onNodeWithText("Uji sesi fokus latar belakang").assertIsDisplayed()
        composeRule.onNodeWithText("Mulai sesi fokus uji").assertIsDisplayed()
        composeRule.onNodeWithText("Hentikan sesi fokus uji").assertIsDisplayed()
        composeRule.onNodeWithText("Mulai uji overlay").assertIsDisplayed()
        composeRule.onNodeWithText("Ekspor laporan diagnostik").assertIsDisplayed()
        composeRule.onNodeWithText("Belum menampilkan Focus Gate otomatis", substring = true)
            .assertIsDisplayed()
    }
}
