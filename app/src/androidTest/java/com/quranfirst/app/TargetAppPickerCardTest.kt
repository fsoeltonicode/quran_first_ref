package com.quranfirst.app

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.SelectableTargetApp
import com.quranfirst.app.presentation.focus.TargetAppPickerCard
import com.quranfirst.app.ui.theme.QuranFirstTheme
import java.io.ByteArrayOutputStream
import org.junit.Rule
import org.junit.Test

class TargetAppPickerCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun everySelectedAppDisplaysItsOwnFriendlyNamePackageAndDecodedIcon() {
        val apps = listOf(
            testApp("com.sample.reader", "Sample Reader", Color.RED),
            testApp("com.sample.maps", "Sample Maps", Color.GREEN),
            testApp("com.sample.media", "Sample Media", Color.BLUE),
        )
        composeRule.setContent {
            QuranFirstTheme {
                TargetAppPickerCard(
                    state = FocusPrototypeUiState(
                        selectableTargetApps = apps,
                        selectedTargetPackages = apps.mapTo(linkedSetOf()) { it.packageName },
                    ),
                    onAddApp = {},
                    onSelectionChanged = { _, _ -> },
                )
            }
        }

        apps.forEach { app ->
            composeRule.onNodeWithContentDescription("Ikon aplikasi ${app.displayName}")
                .assertIsDisplayed()
            composeRule.onNodeWithText(app.displayName).assertIsDisplayed()
            composeRule.onNodeWithText(app.packageName).assertIsDisplayed()
        }
    }

    @Test
    fun missingIconIsReportedExplicitlyAndNeverReplacedByFirstLetter() {
        val app = SelectableTargetApp(
            packageName = "com.sample.reader",
            displayName = "Sample Reader",
            activityClassName = "com.sample.reader.Launcher",
            iconPngBase64 = "",
            metadataComplete = false,
        )
        composeRule.setContent {
            QuranFirstTheme {
                TargetAppPickerCard(
                    state = FocusPrototypeUiState(
                        selectableTargetApps = listOf(app),
                        selectedTargetPackages = setOf(app.packageName),
                    ),
                    onAddApp = {},
                    onSelectionChanged = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithContentDescription(
            "Ikon aplikasi Sample Reader tidak tersedia",
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            "Nama atau ikon tidak tersedia. Target tetap dipakai karena Anda memilihnya langsung.",
        ).assertIsDisplayed()
    }

    private fun testApp(packageName: String, displayName: String, color: Int) =
        SelectableTargetApp(
            packageName = packageName,
            displayName = displayName,
            activityClassName = "$packageName.Launcher",
            iconPngBase64 = createIconPngBase64(color),
        )

    private fun createIconPngBase64(color: Int): String {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        return try {
            bitmap.eraseColor(color)
            ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            }
        } finally {
            bitmap.recycle()
        }
    }
}
