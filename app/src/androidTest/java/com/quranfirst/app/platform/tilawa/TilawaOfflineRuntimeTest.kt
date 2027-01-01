package com.quranfirst.app.platform.tilawa

import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TilawaOfflineRuntimeTest {
    @Test
    fun initializesPinnedRuntimeFromBundledAssetsWithoutInternetPermission() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        assertFalse(
            "The installed app must not hold INTERNET permission",
            context.packageManager.checkPermission(
                android.Manifest.permission.INTERNET,
                context.packageName,
            ) == PackageManager.PERMISSION_GRANTED,
        )

        val adapter = TilawaSdkAdapter.create(context)
        try {
            assertTrue(
                "Unexpected Tilawa model identity: ${adapter.modelId}",
                adapter.modelId.contains("tilawa-v6-lite-int8", ignoreCase = true),
            )
            assertTrue(
                "Unexpected Tilawa model version: ${adapter.modelVersion}",
                !adapter.modelVersion.isNullOrBlank(),
            )
            assertTrue(
                "Unexpected Tilawa reference identity: ${adapter.capabilities.referenceVersion}",
                adapter.capabilities.referenceVersion.contains("v6-45", ignoreCase = true),
            )
            assertTrue(
                "Runtime should report the lite tier",
                adapter.tier.equals("lite", ignoreCase = true),
            )
        } finally {
            adapter.dispose()
        }
    }
}
