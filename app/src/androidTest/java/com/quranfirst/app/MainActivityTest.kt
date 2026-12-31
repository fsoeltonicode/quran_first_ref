package com.quranfirst.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun startsOnTilawaAndKeepsFocusAsSecondaryModule() {
        composeRule.onNodeWithText("Quran First").assertIsDisplayed()
        composeRule.onNodeWithText("Baca Al-Qur'an • Mushaf Standar Indonesia").assertIsDisplayed()
        composeRule.onNodeWithText("Data Al-Qur'an offline siap").assertIsDisplayed()
        composeRule.onNodeWithText("Surah 1 / 114").assertIsDisplayed()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText(
                "Dengan nama Allah Yang Maha Pengasih, Maha Penyayang.",
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Dengan nama Allah Yang Maha Pengasih, Maha Penyayang.")
            .performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Android Focus").performClick()
        composeRule.onNodeWithText("Quran First").assertIsDisplayed()
        composeRule.onNodeWithText("Aplikasi untuk sesi ini")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Tambah aplikasi")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Belum ada aplikasi dipilih.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Deteksi aplikasi target terakhir", substring = true)
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Uji aplikasi target terakhir")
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
        composeRule.onNodeWithText("Alur tilawah dan verifikasi bacaan belum dibuat", substring = true)
            .performScrollTo().assertIsDisplayed()
    }

    @Test
    fun tilawaLoadsTheNextSurahFromTheBundledCorpus() {
        composeRule.onNodeWithText("Surah 1 / 114").assertIsDisplayed()
        composeRule.onNodeWithText("Berikutnya").performClick()
        composeRule.onNodeWithText("Surah 2 / 114").assertIsDisplayed()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Alif Lām Mīm.4)")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Alif Lām Mīm.4)")
            .performScrollTo().assertIsDisplayed()
    }
}
