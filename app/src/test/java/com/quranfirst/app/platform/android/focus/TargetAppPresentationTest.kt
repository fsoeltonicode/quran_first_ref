package com.quranfirst.app.platform.android.focus

import org.junit.Assert.assertEquals
import org.junit.Test

class TargetAppPresentationTest {
    @Test
    fun notificationUsesTheUserSelectedAppLabel() {
        assertEquals(
            "Instagram terdeteksi. Gerbang fokus uji dipasang; alur membaca dan akses otomatis belum aktif.",
            TargetAppPresentation.notificationMessage("Instagram"),
        )
    }

    @Test
    fun pendingNotificationUsesTheUserSelectedAppLabel() {
        assertEquals(
            "WhatsApp terdeteksi. Menyiapkan gerbang fokus uji.",
            TargetAppPresentation.pendingMessage("WhatsApp"),
        )
    }

    @Test
    fun blankLabelFallsBackToGenericDescription() {
        assertEquals(
            "Aplikasi pilihan terdeteksi. Gerbang fokus uji dipasang; alur membaca dan akses otomatis belum aktif.",
            TargetAppPresentation.notificationMessage(""),
        )
    }
}
