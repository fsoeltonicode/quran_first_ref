package com.quranfirst.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
        composeRule.onNodeWithText("Uji baca Al-Qur'an").assertIsDisplayed()
        composeRule.onNodeWithText("Kesiapan uji baca").assertIsDisplayed()
        composeRule.onNodeWithText("Belum siap untuk merekam dan menilai bacaan.").assertIsDisplayed()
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

}
