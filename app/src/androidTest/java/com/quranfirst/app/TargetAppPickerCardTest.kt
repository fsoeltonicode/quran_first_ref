package com.quranfirst.app

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNode
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.SelectableTargetApp
import com.quranfirst.app.presentation.focus.TargetAppPickerCard
import com.quranfirst.app.ui.theme.QuranFirstTheme
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TargetAppPickerCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun selectedAppsDisplayTheirFriendlyNamePackageAndNativeIcon() {
        val apps = listOf(
            testApp("com.sample.reader", "Sample Reader", Color.RED),
            testApp("com.sample.maps", "Sample Maps", Color.GREEN),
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
                    onCatalogSelectionChanged = { _, _ -> },
                    onDismissPicker = {},
                )
            }
        }

        apps.forEach { app ->
            composeRule.onNodeWithContentDescription("Ikon aplikasi ${app.displayName}")
                .assertIsDisplayed()
            composeRule.onNodeWithText(app.displayName).assertIsDisplayed()
            composeRule.onNodeWithText(app.packageName).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Atur nama").assertDoesNotExist()
    }

    @Test
    fun internalPickerShowsLauncherAppsAndReturnsCheckboxSelection() {
        val apps = listOf(
            testApp("com.sample.chat", "Sample Chat", Color.RED),
            testApp("com.sample.maps", "Sample Maps", Color.GREEN),
        )
        var selectedPackage: String? = null
        var selectedValue: Boolean? = null
        composeRule.setContent {
            QuranFirstTheme {
                TargetAppPickerCard(
                    state = FocusPrototypeUiState(
                        launchableTargetApps = apps,
                        targetAppPickerOpen = true,
                    ),
                    onAddApp = {},
                    onSelectionChanged = { _, _ -> },
                    onCatalogSelectionChanged = { packageName, selected ->
                        selectedPackage = packageName
                        selectedValue = selected
                    },
                    onDismissPicker = {},
                )
            }
        }

        composeRule.onNodeWithText("Pilih aplikasi").assertIsDisplayed()
        composeRule.onNodeWithText("Sample Chat").assertIsDisplayed()
        composeRule.onNodeWithText("Sample Maps").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Pilih Sample Maps").performClick()

        assertEquals("com.sample.maps", selectedPackage)
        assertEquals(true, selectedValue)
    }

    @Test
    fun internalPickerCanSearchByFriendlyAppName() {
        val apps = listOf(
            testApp("com.sample.chat", "Sample Chat", Color.RED),
            testApp("com.sample.maps", "Sample Maps", Color.GREEN),
        )
        composeRule.setContent {
            QuranFirstTheme {
                TargetAppPickerCard(
                    state = FocusPrototypeUiState(
                        launchableTargetApps = apps,
                        targetAppPickerOpen = true,
                    ),
                    onAddApp = {},
                    onSelectionChanged = { _, _ -> },
                    onCatalogSelectionChanged = { _, _ -> },
                    onDismissPicker = {},
                )
            }
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("Maps")
        composeRule.onNodeWithText("Sample Maps").assertIsDisplayed()
        composeRule.onNodeWithText("Sample Chat").assertDoesNotExist()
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
