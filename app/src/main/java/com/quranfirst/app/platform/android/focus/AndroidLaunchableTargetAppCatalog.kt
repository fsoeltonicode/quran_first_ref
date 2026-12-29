package com.quranfirst.app.platform.android.focus

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.util.Base64
import com.quranfirst.app.application.focus.SelectableTargetApp
import java.io.ByteArrayOutputStream

/**
 * Loads launcher entries for the in-app Focus target picker.
 *
 * This is deliberately invoked only when the user opens the picker. Results
 * stay in memory, are deduplicated by package, and are never logged or stored.
 * The manifest query is restricted to ACTION_MAIN + CATEGORY_LAUNCHER; this
 * adapter does not enumerate all installed packages or applications.
 */
internal class AndroidLaunchableTargetAppCatalog(context: Context) {
    private val appContext = context.applicationContext

    fun load(): List<SelectableTargetApp> {
        val packageManager = appContext.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val matches = packageManager.queryIntentActivities(launcherIntent, 0)
        val byPackage = linkedMapOf<String, SelectableTargetApp>()

        matches.forEach { resolveInfo ->
            val activityInfo = resolveInfo.activityInfo ?: return@forEach
            val packageName = activityInfo.packageName?.trim().orEmpty()
            if (packageName.isBlank() || packageName == appContext.packageName ||
                byPackage.containsKey(packageName)
            ) {
                return@forEach
            }

            val activityLabel = runCatching {
                resolveInfo.loadLabel(packageManager)?.toString()?.trim()
                    ?.takeIf { it.isNotBlank() }
            }.getOrNull()
            val applicationLabel = runCatching {
                packageManager.getApplicationLabel(activityInfo.applicationInfo)
                    ?.toString()?.trim()?.takeIf { it.isNotBlank() }
            }.getOrNull()
            val displayName = activityLabel ?: applicationLabel ?: packageName

            val icon = runCatching { resolveInfo.loadIcon(packageManager) }.getOrNull()
            val iconPngBase64 = drawableToPngBase64(icon)
            byPackage[packageName] = SelectableTargetApp(
                packageName = packageName,
                displayName = displayName,
                activityClassName = activityInfo.name.orEmpty(),
                iconPngBase64 = iconPngBase64,
                metadataComplete = (activityLabel ?: applicationLabel) != null && iconPngBase64.isNotBlank(),
            )
        }

        return byPackage.values.sortedBy { it.displayName.lowercase() }
    }

    private fun drawableToPngBase64(source: Drawable?): String {
        if (source == null) return ""
        val drawable = runCatching {
            source.constantState?.newDrawable()?.mutate() ?: source.mutate()
        }.getOrNull() ?: return ""

        val bitmap = runCatching {
            Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return ""

        val originalBounds = Rect(drawable.bounds)
        return try {
            drawable.setBounds(0, 0, ICON_SIZE_PX, ICON_SIZE_PX)
            drawable.draw(Canvas(bitmap))
            ByteArrayOutputStream().use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    ""
                } else {
                    Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                }
            }
        } catch (_: Exception) {
            ""
        } finally {
            runCatching { drawable.bounds = originalBounds }
            bitmap.recycle()
        }
    }

    private companion object {
        const val ICON_SIZE_PX = 96
    }
}
