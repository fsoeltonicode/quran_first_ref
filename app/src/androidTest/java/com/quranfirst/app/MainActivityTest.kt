package com.quranfirst.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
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
        composeRule.onNodeWithText("Surah 1 / 114").assertIsDisplayed()
        awaitQuranCorpusReady()
        composeRule.onNodeWithText("Data Al-Qur'an offline siap").assertIsDisplayed()
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Dengan nama Allah Yang Maha Pengasih, Maha Penyayang."))
        composeRule.onNodeWithText("Dengan nama Allah Yang Maha Pengasih, Maha Penyayang.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Mulai rekam bacaan")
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
        awaitQuranCorpusReady()
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Alif Lām Mīm.4)"))
        composeRule.onNodeWithText("Alif Lām Mīm.4)")
            .assertIsDisplayed()
    }
    private fun awaitQuranCorpusReady() {
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithText("Data Al-Qur'an offline siap")
                .fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithText("Data Al-Qur'an gagal dimuat")
                    .fetchSemanticsNodes().isNotEmpty()
        }
        // Fail immediately with a meaningful assertion if loading completed
        // with an error; do not let a data failure masquerade as a timeout.
        composeRule.onNodeWithText("Data Al-Qur'an offline siap").assertIsDisplayed()
    }

}
