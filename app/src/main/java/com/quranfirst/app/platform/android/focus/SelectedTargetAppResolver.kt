package com.quranfirst.app.platform.android.focus

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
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
 * Enriches only the exact component returned by Android's user-mediated picker.
 *
 * The selected ComponentName is the target identity. Package labels and icons
 * are optional presentation metadata: package visibility, OEM behavior, or
 * Drawable encoding must never erase a choice the user has already made.
 *
 * IMPORTANT: getActivityList always receives this non-null selected package.
 * A null package would query launcher activities across the whole profile.
 */
internal object SelectedTargetAppResolver {
    private const val ICON_SIZE_PX = 144
    private const val FALLBACK_DISPLAY_NAME = "Nama aplikasi tidak tersedia"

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

        val selectedComponent = ComponentName(packageName, activityClassName)
        val user = Process.myUserHandle()
        val launcherApps = context.getSystemService(LauncherApps::class.java)

        // Resolve the selected launcher component, never an arbitrary activity
        // from the same package. The package-scoped list is an exact fallback.
        val selectedActivity = launcherApps?.let {
            resolveExactActivity(it, selectedComponent, user)
        }

        // App-level metadata is still scoped to the package the user selected.
        // It can enrich a fallback label/icon, but it does not change identity.
        val applicationInfo = selectedActivity?.applicationInfo
            ?: runCatching {
                launcherApps?.getApplicationInfo(packageName, 0, user)
            }.getOrNull()

        val packageManager = context.packageManager
        val displayName = cleanLabel(
            runCatching { selectedActivity?.label?.toString() }.getOrNull(),
            packageName,
        ) ?: cleanLabel(
            runCatching { applicationInfo?.loadLabel(packageManager)?.toString() }.getOrNull(),
            packageName,
        ) ?: FALLBACK_DISPLAY_NAME

        val density = context.resources.displayMetrics.densityDpi
        val iconDrawable = runCatching {
            selectedActivity?.getBadgedIcon(density)
        }.getOrNull() ?: runCatching {
            applicationInfo?.loadIcon(packageManager)
        }.getOrNull()

        // Icons may be adaptive/vector/custom Drawables. Conversion is optional
        // and bounded; an encoding failure does not invalidate the selection.
        val iconPngBase64 = iconDrawable?.let { drawableToPngBase64(it) }.orEmpty()
        val metadataComplete =
            displayName != FALLBACK_DISPLAY_NAME && iconPngBase64.isNotBlank()

        return SelectableTargetApp(
            packageName = packageName,
            displayName = displayName,
            activityClassName = activityClassName,
            iconPngBase64 = iconPngBase64,
            metadataComplete = metadataComplete,
        )
    }

    private fun resolveExactActivity(
        launcherApps: LauncherApps,
        selectedComponent: ComponentName,
        user: android.os.UserHandle,
    ): LauncherActivityInfo? {
        val explicitLauncherIntent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(selectedComponent)

        val directMatch = runCatching {
            launcherApps.resolveActivity(explicitLauncherIntent, user)
        }.getOrNull()?.takeIf { it.componentName == selectedComponent }

        if (directMatch != null) return directMatch

        return runCatching {
            // A non-null package name is mandatory here. Do not replace it
            // with null and do not accept the first unrelated activity.
            launcherApps.getActivityList(selectedComponent.packageName, user)
                .firstOrNull { it.componentName == selectedComponent }
        }.getOrNull()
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
