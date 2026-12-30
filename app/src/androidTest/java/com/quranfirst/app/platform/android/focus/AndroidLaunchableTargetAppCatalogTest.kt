package com.quranfirst.app.platform.android.focus

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidLaunchableTargetAppCatalogTest {
    @Test
    fun launcherCatalogProvidesFriendlyNamesAndDecodableNativeIconsWhenAvailable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val apps = AndroidLaunchableTargetAppCatalog(context).load()

        assertTrue("Expected launcher apps to be visible to the scoped query.", apps.isNotEmpty())
        assertTrue("Quran First must not be listed as its own target.", apps.none {
            it.packageName == context.packageName
        })

        val decoratedEntry = apps.firstOrNull { app ->
            app.displayName != LaunchableTargetAppLabel.MISSING_LABEL &&
                app.displayName != app.packageName &&
                app.iconPngBase64.isNotBlank()
        }
        assertNotNull(
            "Expected at least one launcher entry with a friendly label and encoded icon.",
            decoratedEntry,
        )

        val encodedIcon = Base64.decode(decoratedEntry!!.iconPngBase64, Base64.DEFAULT)
        val bitmap = BitmapFactory.decodeByteArray(encodedIcon, 0, encodedIcon.size)
        assertNotNull("The encoded launcher icon must decode to a bitmap.", bitmap)
        bitmap?.recycle()
    }
}
