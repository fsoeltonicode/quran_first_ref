package com.quranfirst.app.platform.android.focus

import org.junit.Assert.assertEquals
import org.junit.Test

class LaunchableTargetAppLabelTest {
    @Test
    fun usesApplicationLabelWhenResolveInfoFallsBackToActivityClassName() {
        assertEquals(
            "WhatsApp",
            LaunchableTargetAppLabel.resolve(
                activityLabel = "com.whatsapp.Main",
                applicationLabel = "WhatsApp",
                packageName = "com.whatsapp",
                activityClassName = "com.whatsapp.Main",
            ),
        )
    }

    @Test
    fun usesApplicationLabelWhenResolveInfoReturnsPackageName() {
        assertEquals(
            "Instagram",
            LaunchableTargetAppLabel.resolve(
                activityLabel = "com.instagram.android",
                applicationLabel = "Instagram",
                packageName = "com.instagram.android",
                activityClassName = "com.instagram.android.MainActivity",
            ),
        )
    }

    @Test
    fun keepsAnExplicitFriendlyActivityLabel() {
        assertEquals(
            "WhatsApp Business",
            LaunchableTargetAppLabel.resolve(
                activityLabel = "WhatsApp Business",
                applicationLabel = "WhatsApp",
                packageName = "com.whatsapp.w4b",
                activityClassName = "com.whatsapp.w4b.Main",
            ),
        )
    }

    @Test
    fun usesNeutralFallbackWhenOnlyTechnicalNamesAreAvailable() {
        assertEquals(
            LaunchableTargetAppLabel.MISSING_LABEL,
            LaunchableTargetAppLabel.resolve(
                activityLabel = "com.sample.reader",
                applicationLabel = "com.sample.reader",
                packageName = "com.sample.reader",
                activityClassName = "com.sample.reader.Launcher",
            ),
        )
    }

    @Test
    fun normalizesWhitespaceAndCapsVeryLongLabels() {
        val label = "  Sample    Reading    App  "
        assertEquals(
            "Sample Reading App",
            LaunchableTargetAppLabel.resolve(
                activityLabel = label,
                applicationLabel = null,
                packageName = "com.sample.reader",
                activityClassName = "com.sample.reader.Launcher",
            ),
        )

        val longLabel = "A".repeat(100)
        assertEquals(
            "A".repeat(80),
            LaunchableTargetAppLabel.resolve(
                activityLabel = longLabel,
                applicationLabel = null,
                packageName = "com.sample.reader",
                activityClassName = "com.sample.reader.Launcher",
            ),
        )
    }
}
