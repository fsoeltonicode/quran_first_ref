package com.quranfirst.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun dashboardLaunchesTilawahAndKeepsFocusAsSecondaryModule() {
        enterTilawaFromDashboard()
        // The reader auto-scrolls to the selected ayah after loading. Bring the
        // lazy list back to the header before asserting that the landing content
        // is displayed; off-screen text is not reported as displayed by Compose.
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Quran First"))
        composeRule.onNodeWithText("Quran First").assertIsDisplayed()
        composeRule.onNodeWithText("Baca Al-Qur'an • Mushaf Standar Indonesia").assertIsDisplayed()
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Surah 1 / 114"))
        composeRule.onNodeWithText("Surah 1 / 114").assertIsDisplayed()
        awaitQuranCorpusReady()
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
        enterTilawaFromDashboard()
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
        awaitQuranCorpusReady()
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Surah 1 / 114"))
        composeRule.onNodeWithText("Berikutnya").performClick()
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Surah 2 / 114"))
        composeRule.onNodeWithText("Surah 2 / 114").assertIsDisplayed()
        awaitQuranCorpusReady()
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Alif Lām Mīm.4)"))
        composeRule.onNodeWithText("Alif Lām Mīm.4)")
            .assertIsDisplayed()
    }


    @Test
    fun readerShowsOnlyTheMsiArabicTextNotASecondTilawaReferenceLine() {
        enterTilawaFromDashboard()
        composeRule.onNodeWithTag("navigation-tilawa").performClick()
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Surah 1 / 114"))
        awaitQuranCorpusReady()
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Ayat 1"))
        composeRule.onNodeWithTag("msi-arabic-text-1").assertIsDisplayed()
        composeRule.onNodeWithText("بِسْمِ", substring = true).assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("بِسْمِ ٱللَّهِ", substring = true)
                .fetchSemanticsNodes().isEmpty(),
        )
    }


    private fun enterTilawaFromDashboard() {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("onboarding-screen").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithText("Mulai Tilawah").fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithTag("onboarding-screen").fetchSemanticsNodes().isNotEmpty()) {
            // Step 1: review Android permissions. They may remain limited in the emulator.
            composeRule.onNodeWithText("Lanjut").performClick()

            // Step 2: select one installed launcher app as a Focus target.
            composeRule.onNodeWithText("Tambah aplikasi").performClick()
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithTag("target-app-option").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onAllNodesWithTag("target-app-option").onFirst().performClick()
            composeRule.onNodeWithText("Selesai").performClick()
            composeRule.onNodeWithText("Lanjut").performClick()

            // Step 3: keep the default Tilawah plan (Surah 1, Ayah 1).
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithTag("onboarding-step-2").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText("Rentang pilihan", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Lanjut").performClick()

            // Step 4: retain the default 15-minute temporary access duration.
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText("Selesaikan setup").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Selesaikan setup").performClick()
        }
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Mulai Tilawah").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Mulai Tilawah").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("tilawa-content").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun awaitQuranCorpusReady() {
        // Keep the corpus status card in the LazyColumn viewport while waiting.
        // The header is a different lazy item, so scrolling to it does not make
        // the status text part of the Compose semantics tree.
        composeRule.onNodeWithTag("tilawa-content")
            .performScrollToNode(hasText("Teks Arab: Mushaf Standar Indonesia", substring = true))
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
        composeRule.onNodeWithText("Data Al-Qur'an offline siap").assertIsDisplayed()
    }
}
