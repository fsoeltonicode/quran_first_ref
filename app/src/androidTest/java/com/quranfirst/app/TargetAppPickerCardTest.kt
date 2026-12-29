package com.quranfirst.app

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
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
                    onRenameApp = { _, _ -> },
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
    fun missingIconUsesNeutralInitialsUntilTheUserProvidesADisplayName() {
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
                    onRenameApp = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithContentDescription(
            "Ikon inisial aplikasi Sample Reader: SR",
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            "Ikon asli tidak tersedia; inisial dibuat dari nama tampilan.",
        ).assertIsDisplayed()
    }

    @Test
    fun userAliasProducesInitialsAndCanBeEdited() {
        val app = SelectableTargetApp(
            packageName = "com.example.messaging",
            displayName = "WhatsApp Pribadi",
            activityClassName = "com.example.messaging.Launcher",
            metadataComplete = false,
            customDisplayName = true,
        )
        var renamedPackage: String? = null
        var renamedValue: String? = null
        composeRule.setContent {
            QuranFirstTheme {
                TargetAppPickerCard(
                    state = FocusPrototypeUiState(
                        selectableTargetApps = listOf(app),
                        selectedTargetPackages = setOf(app.packageName),
                    ),
                    onAddApp = {},
                    onSelectionChanged = { _, _ -> },
                    onRenameApp = { packageName, displayName ->
                        renamedPackage = packageName
                        renamedValue = displayName
                    },
                )
            }
        }

        composeRule.onNodeWithContentDescription(
            "Ikon inisial aplikasi WhatsApp Pribadi: WP",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("WP").assertIsDisplayed()
        composeRule.onNodeWithText("Ubah nama").performClick()
        composeRule.onNodeWithText("Nama tampilan").performTextInput(" Kerja")
        composeRule.onNodeWithText("Simpan").performClick()

        assertEquals("com.example.messaging", renamedPackage)
        assertEquals("WhatsApp Pribadi Kerja", renamedValue)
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
