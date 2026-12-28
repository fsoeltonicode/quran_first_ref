package com.quranfirst.app.platform.android.focus

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportedTargetAppCatalogTest {
    @Test
    fun acceptsOnlyNonEmptySelectionsFromTheFiniteCatalog() {
        assertTrue(SupportedTargetAppCatalog.isSupportedSelection(setOf("com.whatsapp")))
        assertTrue(
            SupportedTargetAppCatalog.isSupportedSelection(
                setOf("com.whatsapp", "com.shopee.id"),
            ),
        )
        assertFalse(SupportedTargetAppCatalog.isSupportedSelection(emptySet()))
        assertFalse(
            SupportedTargetAppCatalog.isSupportedSelection(
                setOf("com.whatsapp", "com.instagram.android"),
            ),
        )
    }

    @Test
    fun catalogContainsOnlyTheTwoCurrentlyDeviceTestedApps() {
        assertTrue(
            SupportedTargetAppCatalog.supportedPackageNames() ==
                setOf("com.whatsapp", "com.shopee.id"),
        )
    }
}
