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
 * Resolves a launcher label without mistaking ResolveInfo's component-name
 * fallback for a friendly application label.
 */
internal object LaunchableTargetAppLabel {
    const val MISSING_LABEL = "Nama aplikasi tidak tersedia"

    fun resolve(
        activityLabel: String?,
        applicationLabel: String?,
        packageName: String,
        activityClassName: String,
    ): String {
        return clean(activityLabel, packageName, activityClassName)
            ?: clean(applicationLabel, packageName, activityClassName)
            ?: MISSING_LABEL
    }

    private fun clean(
        raw: String?,
        packageName: String,
        activityClassName: String,
    ): String? {
        val value = raw
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.take(80)
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val fullActivityClassName = when {
            activityClassName.isBlank() -> ""
            activityClassName.startsWith(".") -> packageName + activityClassName
            !activityClassName.contains(".") -> "$packageName.$activityClassName"
            else -> activityClassName
        }

        if (value.equals(packageName, ignoreCase = true) ||
            (fullActivityClassName.isNotBlank() &&
                value.equals(fullActivityClassName, ignoreCase = true))
        ) {
            return null
        }
        return value
    }
}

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

            val activityClassName = activityInfo.name.orEmpty()
            val activityLabel = runCatching {
                resolveInfo.loadLabel(packageManager)?.toString()
            }.getOrNull()
            val applicationLabel = runCatching {
                packageManager.getApplicationLabel(activityInfo.applicationInfo)?.toString()
            }.getOrNull()
            val displayName = LaunchableTargetAppLabel.resolve(
                activityLabel = activityLabel,
                applicationLabel = applicationLabel,
                packageName = packageName,
                activityClassName = activityClassName,
            )

            // ResolveInfo.loadIcon() returns Android's generic default activity
            // icon when no icon resource exists. Treat that as missing metadata
            // so the UI uses its neutral initials fallback instead of implying
            // that the generic system icon is the app's native icon.
            val iconPngBase64 = loadIconPngBase64(
                resolveInfo = resolveInfo,
                activityInfo = activityInfo,
                packageManager = packageManager,
            )
            byPackage[packageName] = SelectableTargetApp(
                packageName = packageName,
                displayName = displayName,
                activityClassName = activityClassName,
                iconPngBase64 = iconPngBase64,
                metadataComplete = displayName != LaunchableTargetAppLabel.MISSING_LABEL &&
                    iconPngBase64.isNotBlank(),
            )
        }

        return byPackage.values.sortedBy { it.displayName.lowercase() }
    }

    private fun loadIconPngBase64(
        resolveInfo: android.content.pm.ResolveInfo,
        activityInfo: android.content.pm.ActivityInfo,
        packageManager: android.content.pm.PackageManager,
    ): String {
        val iconResource = runCatching { resolveInfo.getIconResource() }.getOrDefault(0)
        if (iconResource == 0) return ""

        val iconLoaders: List<() -> Drawable?> = listOf(
            { resolveInfo.loadIcon(packageManager) },
            { activityInfo.loadIcon(packageManager) },
            { activityInfo.applicationInfo.loadIcon(packageManager) },
        )
        return iconLoaders.firstNotNullOfOrNull { load ->
            runCatching { load() }.getOrNull()
                ?.let(::drawableToPngBase64)
                ?.takeIf { it.isNotBlank() }
        }.orEmpty()
    }

    private fun drawableToPngBase64(source: Drawable?): String {
        if (source == null) return ""
        // Each icon is freshly loaded from ResolveInfo; mutate that instance
        // directly instead of cloning a resource Drawable without its Resources.
        val drawable = runCatching { source.mutate() }.getOrNull() ?: return ""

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
