package com.quranfirst.app.platform.android.focus

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Process
import android.util.Base64
import com.quranfirst.app.application.focus.SelectableTargetApp
import java.io.ByteArrayOutputStream

/**
 * Resolves metadata only for the package explicitly returned by Android's
 * system picker. LauncherApps is used instead of a broad PackageManager query.
 *
 * IMPORTANT: packageName is always non-null and always comes from the selected
 * component. Passing null to LauncherApps.getActivityList() would enumerate all
 * launchable packages and is deliberately forbidden here.
 */
internal object SelectedTargetAppResolver {
    private const val ICON_SIZE_PX = 144

    fun resolve(
        context: Context,
        packageName: String,
        activityClassName: String,
    ): SelectableTargetApp? {
        if (packageName.isBlank() ||
            activityClassName.isBlank() ||
            packageName == context.packageName
        ) {
            return null
        }

        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return null
        val user = Process.myUserHandle()
        val packageActivities = runCatching {
            // The package argument is intentionally scoped to the one app the
            // user picked. Never replace this with null.
            launcherApps.getActivityList(packageName, user)
        }.getOrNull().orEmpty()
            .filter { it.applicationInfo.packageName == packageName }

        val selectedActivity = packageActivities.firstOrNull {
            it.componentName.className == activityClassName
        } ?: packageActivities.firstOrNull()

        val applicationInfo = runCatching {
            launcherApps.getApplicationInfo(packageName, 0, user)
        }.getOrNull() ?: selectedActivity?.applicationInfo

        val packageManager = context.packageManager
        val displayName = cleanLabel(
            runCatching { applicationInfo?.loadLabel(packageManager)?.toString() }.getOrNull(),
            packageName,
        ) ?: cleanLabel(
            runCatching { selectedActivity?.label?.toString() }.getOrNull(),
            packageName,
        ) ?: return null

        val density = context.resources.displayMetrics.densityDpi
        val iconDrawable = runCatching {
            selectedActivity?.getBadgedIcon(density)
        }.getOrNull() ?: runCatching {
            applicationInfo?.loadIcon(packageManager)
        }.getOrNull() ?: return null

        val iconPngBase64 = drawableToPngBase64(iconDrawable) ?: return null
        if (iconPngBase64.isBlank()) return null

        return SelectableTargetApp(
            packageName = packageName,
            displayName = displayName,
            activityClassName = activityClassName,
            iconPngBase64 = iconPngBase64,
        )
    }

    private fun cleanLabel(value: String?, packageName: String): String? =
        value
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.take(80)
            ?.takeIf {
                it.isNotBlank() &&
                    !it.equals(packageName, ignoreCase = true) &&
                    it.any(Char::isLetter)
            }

    private fun drawableToPngBase64(source: Drawable): String? {
        val drawable = runCatching {
            source.constantState?.newDrawable()?.mutate() ?: source.mutate()
        }.getOrNull() ?: return null
        val bitmap = runCatching {
            Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return null
        val originalBounds = Rect(drawable.bounds)
        return try {
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, ICON_SIZE_PX, ICON_SIZE_PX)
            drawable.draw(canvas)
            ByteArrayOutputStream().use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    return null
                }
                Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            }
        } catch (_: Exception) {
            null
        } finally {
            drawable.bounds = originalBounds
            bitmap.recycle()
        }
    }
}
