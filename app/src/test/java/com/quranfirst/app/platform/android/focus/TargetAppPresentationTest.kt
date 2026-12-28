package com.quranfirst.app.platform.android.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TargetAppPresentationTest {
    @Test
    fun notificationNamesWhatsApp() {
        assertEquals(
            "WhatsApp terdeteksi. Gerbang fokus uji dipasang; alur membaca dan akses otomatis belum aktif.",
            TargetAppPresentation.notificationMessage("com.whatsapp"),
        )
    }

    @Test
    fun notificationNamesShopee() {
        assertEquals(
            "Shopee terdeteksi. Gerbang fokus uji dipasang; alur membaca dan akses otomatis belum aktif.",
            TargetAppPresentation.notificationMessage("com.shopee.id"),
        )
    }

    @Test
    fun pendingNotificationNamesTargetWithoutLeakingPackageIdentifier() {
        assertEquals(
            "WhatsApp terdeteksi. Menyiapkan gerbang fokus uji.",
            TargetAppPresentation.pendingMessage("com.whatsapp"),
        )
    }

    @Test
    fun unknownPackageUsesGenericLabelWithoutLeakingIdentifier() {
        val unknownPackage = "com.example.privateapp"
        val message = TargetAppPresentation.notificationMessage(unknownPackage)

        assertEquals(
            "Aplikasi target terdeteksi. Gerbang fokus uji dipasang; alur membaca dan akses otomatis belum aktif.",
            message,
        )
        assertFalse(message.contains(unknownPackage))
    }
}
