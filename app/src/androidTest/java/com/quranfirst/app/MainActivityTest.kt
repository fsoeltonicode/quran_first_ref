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
        awaitQuranCorpusReady("Dengan nama Allah Yang Maha Pengasih, Maha Penyayang.")
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Dengan nama Allah Yang Maha Pengasih, Maha Penyayang."))
        composeRule.onNodeWithText("Dengan nama Allah Yang Maha Pengasih, Maha Penyayang.")
            .assertIsDisplayed()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Mulai rekam bacaan")
                .fetchSemanticsNodes().isNotEmpty()
        }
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
        composeRule.onNodeWithText("Sesi fokus dan timer akses", substring = true)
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
        // The preceding test deliberately leaves Focus selected; rememberSaveable
        // correctly restores that user choice when the Activity task is relaunched.
        // Navigate explicitly so this test does not assume a fresh-install state.
        composeRule.onNodeWithTag("navigation-tilawa").performClick()
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Surah 1 / 114"))
        composeRule.onNodeWithText("Surah 1 / 114").assertIsDisplayed()

        // The surah selector is available before the offline corpus finishes loading.
        // Wait for the first chapter to become usable before switching chapters so
        // this test does not cancel an in-flight initial load as an incidental race.
        awaitQuranCorpusReady("Dengan nama Allah Yang Maha Pengasih, Maha Penyayang.")
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Surah 1 / 114"))
        composeRule.onNodeWithText("Berikutnya").performClick()
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Surah 2 / 114"))
        composeRule.onNodeWithText("Surah 2 / 114").assertIsDisplayed()
        awaitQuranCorpusReady("Alif Lām Mīm.4)")
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Alif Lām Mīm.4)"))
        composeRule.onNodeWithText("Alif Lām Mīm.4)")
            .assertIsDisplayed()
    }

    private fun awaitQuranCorpusReady(expectedVerseText: String) {
        // The reader may auto-scroll to an ayah, while this test may have scrolled
        // back to the surah selector. Bring the persistent corpus status card into
        // view before waiting; a LazyColumn does not expose off-screen text nodes.
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Teks Arab: Mushaf Standar Indonesia, Kemenag/LPMQ (Hafs)."))
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Data Al-Qur'an offline siap")
                .fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithText("Data Al-Qur'an gagal dimuat")
                    .fetchSemanticsNodes().isNotEmpty()
        }
        val loadFailed = composeRule.onAllNodesWithText("Data Al-Qur'an gagal dimuat")
            .fetchSemanticsNodes().isNotEmpty()
        if (loadFailed) {
            composeRule.onNodeWithText("Data Al-Qur'an gagal dimuat").assertIsDisplayed()
            throw AssertionError("Quran corpus loading completed with an error.")
        }
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText(expectedVerseText))
        composeRule.onNodeWithText(expectedVerseText).assertIsDisplayed()
    }
}
