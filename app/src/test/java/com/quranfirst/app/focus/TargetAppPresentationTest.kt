package com.quranfirst.app.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TargetAppPresentationTest {
    @Test
    fun notificationNamesWhatsApp() {
        assertEquals(
            "WhatsApp terdeteksi. Pemantauan lokal aktif; Focus Gate otomatis belum diterapkan.",
            TargetAppPresentation.notificationMessage("com.whatsapp"),
        )
    }

    @Test
    fun notificationNamesShopee() {
        assertEquals(
            "Shopee terdeteksi. Pemantauan lokal aktif; Focus Gate otomatis belum diterapkan.",
            TargetAppPresentation.notificationMessage("com.shopee.id"),
        )
    }

    @Test
    fun unknownPackageUsesGenericLabelWithoutLeakingIdentifier() {
        val unknownPackage = "com.example.privateapp"
        val message = TargetAppPresentation.notificationMessage(unknownPackage)

        assertEquals(
            "Aplikasi target terdeteksi. Pemantauan lokal aktif; Focus Gate otomatis belum diterapkan.",
            message,
        )
        assertFalse(message.contains(unknownPackage))
    }
}
