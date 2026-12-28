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
        val displayName = runCatching {
            loadActivityLabel(context, component)
        }.getOrNull()
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.take(80)
            ?.takeIf { it.isNotBlank() }
            ?: packageName

        return SelectableTargetApp(
            packageName = packageName,
            displayName = displayName,
        )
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
}
