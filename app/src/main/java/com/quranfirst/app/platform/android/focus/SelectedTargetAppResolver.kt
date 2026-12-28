package com.quranfirst.app.platform.android.focus

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Build.VERSION_CODES
import com.quranfirst.app.application.focus.SelectableTargetApp

/**
 * Resolves metadata for exactly one component returned by Android's system
 * picker. It never queries or enumerates the device's app inventory.
 */
internal object SelectedTargetAppResolver {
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

        val component = ComponentName(packageName, activityClassName)
        // Prefer the app's main user-facing label. Some launcher activities
        // expose a technical/activity label instead of the application name.
        val displayName = cleanLabel(
            runCatching { loadApplicationLabel(context, packageName) }.getOrNull(),
            packageName,
        ) ?: cleanLabel(
            runCatching { loadActivityLabel(context, component) }.getOrNull(),
            packageName,
        ) ?: packageName

        return SelectableTargetApp(
            packageName = packageName,
            displayName = displayName,
        )
    }

    @Suppress("DEPRECATION")
    private fun loadApplicationLabel(
        context: Context,
        packageName: String,
    ): String {
        val packageManager = context.packageManager
        val applicationInfo = if (Build.VERSION.SDK_INT >= VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(0L),
            )
        } else {
            packageManager.getApplicationInfo(packageName, 0)
        }
        return applicationInfo.loadLabel(packageManager).toString()
    }

    @Suppress("DEPRECATION")
    private fun loadActivityLabel(
        context: Context,
        component: ComponentName,
    ): String {
        val packageManager = context.packageManager
        val activityInfo = if (Build.VERSION.SDK_INT >= VERSION_CODES.TIRAMISU) {
            packageManager.getActivityInfo(
                component,
                PackageManager.ComponentInfoFlags.of(0L),
            )
        } else {
            packageManager.getActivityInfo(component, 0)
        }
        return activityInfo.loadLabel(packageManager).toString()
    }

    private fun cleanLabel(value: String?, packageName: String): String? =
        value
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.take(80)
            ?.takeIf { it.isNotBlank() && !it.equals(packageName, ignoreCase = true) }
}
