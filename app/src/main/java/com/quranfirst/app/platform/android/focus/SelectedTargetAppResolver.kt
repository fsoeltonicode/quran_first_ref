package com.quranfirst.app.platform.android.focus

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Process
import android.util.Base64
import com.quranfirst.app.application.focus.SelectableTargetApp
import com.quranfirst.app.application.focus.TargetAppMetadataDiagnostic
import java.io.ByteArrayOutputStream

/**
 * Enriches only the exact component returned by Android's user-mediated picker.
 *
 * The selected ComponentName is the target identity. Label and icon metadata
 * are optional presentation data: failures never invalidate the user's choice.
 *
 * An owner-authorized diagnostic experiment performs one LauncherApps
 * getActivityList(null, user) call after an explicit system-picker selection.
 * The returned list is searched only for the exact selected ComponentName and
 * is discarded immediately. It is never cached, displayed, or passed onward.
 * All fallback lookups remain scoped to the selected component/package.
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

        val diagnostics = mutableListOf<TargetAppMetadataDiagnostic>()
        val selectedComponent = ComponentName(packageName, activityClassName)
        val user = Process.myUserHandle()
        val packageManager = context.packageManager

        val launcherServiceAttempt = runCatching {
            context.getSystemService(LauncherApps::class.java)
        }
        val launcherApps = launcherServiceAttempt.getOrNull()
        diagnostics += TargetAppMetadataDiagnostic(
            "LAUNCHER_SERVICE",
            when {
                launcherServiceAttempt.isFailure ->
                    failureOutcome(launcherServiceAttempt.exceptionOrNull())
                launcherApps == null -> "UNAVAILABLE"
                else -> "AVAILABLE"
            },
        )

        // Owner-authorized diagnostic probe: request the launchable-activity list
        // once, only after the user has selected a concrete component. The list
        // stays in this method and is discarded after the exact-match lookup.
        // Keep only the count and exact selected activity from the returned list.
        // The full launcher list becomes unreachable as soon as this block returns.
        val globalActivityListAttempt = if (launcherApps != null) {
            runCatching {
                val activities = launcherApps.getActivityList(null, user)
                activities.size to activities.firstOrNull {
                    it.componentName == selectedComponent
                }
            }
        } else {
            null
        }
        val globalActivityResult = globalActivityListAttempt?.getOrNull()
        val globalActivityCount = globalActivityResult?.first ?: 0
        val globalSelectedActivity = globalActivityResult?.second

        diagnostics += TargetAppMetadataDiagnostic(
            "LAUNCHER_GLOBAL_LIST",
            when {
                launcherApps == null -> "SERVICE_UNAVAILABLE"
                globalActivityListAttempt?.isFailure == true ->
                    failureOutcome(globalActivityListAttempt.exceptionOrNull())
                globalActivityCount > 0 -> "AVAILABLE"
                else -> "EMPTY"
            },
        )
        diagnostics += TargetAppMetadataDiagnostic(
            "LAUNCHER_GLOBAL_LIST_COUNT",
            "COUNT_${globalActivityCount}",
        )
        diagnostics += TargetAppMetadataDiagnostic(
            "LAUNCHER_GLOBAL_MATCH",
            when {
                launcherApps == null -> "SERVICE_UNAVAILABLE"
                globalActivityListAttempt?.isFailure == true ->
                    failureOutcome(globalActivityListAttempt.exceptionOrNull())
                globalSelectedActivity != null -> "EXACT_MATCH"
                else -> "NO_EXACT_MATCH"
            },
        )

        val explicitLauncherIntent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(selectedComponent)

        val directResolveAttempt = if (launcherApps != null && globalSelectedActivity == null) {
            runCatching { launcherApps.resolveActivity(explicitLauncherIntent, user) }
        } else {
            null
        }
        val directActivity = directResolveAttempt
            ?.getOrNull()
            ?.takeIf { it.componentName == selectedComponent }

        diagnostics += TargetAppMetadataDiagnostic(
            "LAUNCHER_RESOLVE",
            when {
                globalSelectedActivity != null -> "NOT_NEEDED_GLOBAL_MATCH"
                launcherApps == null -> "SERVICE_UNAVAILABLE"
                directResolveAttempt?.isFailure == true ->
                    failureOutcome(directResolveAttempt.exceptionOrNull())
                directActivity != null -> "EXACT_MATCH"
                directResolveAttempt?.getOrNull() != null -> "COMPONENT_MISMATCH"
                else -> "NO_MATCH"
            },
        )

        // A package-scoped fallback is used only when exact direct resolution
        // did not succeed. The package argument must remain non-null.
        val activityListAttempt = when {
            launcherApps == null -> null
            globalSelectedActivity != null || directActivity != null -> null
            else -> runCatching {
                launcherApps.getActivityList(selectedComponent.packageName, user)
            }
        }
        val listedActivity = activityListAttempt
            ?.getOrNull()
            ?.firstOrNull { it.componentName == selectedComponent }

        diagnostics += TargetAppMetadataDiagnostic(
            "LAUNCHER_LIST",
            when {
                globalSelectedActivity != null -> "NOT_NEEDED_GLOBAL_MATCH"
                launcherApps == null -> "SERVICE_UNAVAILABLE"
                directActivity != null -> "NOT_NEEDED_DIRECT_MATCH"
                activityListAttempt?.isFailure == true ->
                    failureOutcome(activityListAttempt.exceptionOrNull())
                listedActivity != null -> "EXACT_MATCH"
                else -> "NO_EXACT_MATCH"
            },
        )

        val selectedActivity = globalSelectedActivity ?: directActivity ?: listedActivity

        // Exact selected-component fallback; this does not issue an intent query.
        val packageManagerActivityAttempt = if (globalSelectedActivity != null) {
            null
        } else {
            runCatching { packageManager.getActivityInfo(selectedComponent, 0) }
        }
        val packageManagerActivity = packageManagerActivityAttempt?.getOrNull()
        diagnostics += TargetAppMetadataDiagnostic(
            "PACKAGE_MANAGER_ACTIVITY",
            when {
                globalSelectedActivity != null -> "NOT_NEEDED_GLOBAL_MATCH"
                packageManagerActivityAttempt?.isFailure == true ->
                    failureOutcome(packageManagerActivityAttempt.exceptionOrNull())
                packageManagerActivity != null -> "AVAILABLE"
                else -> "NO_RESULT"
            },
        )

        val launcherActivityApplicationInfo = runCatching {
            selectedActivity?.applicationInfo
        }.getOrNull()
        diagnostics += TargetAppMetadataDiagnostic(
            "LAUNCHER_APPLICATION_INFO",
            when {
                selectedActivity == null -> "NO_LAUNCHER_ACTIVITY"
                launcherActivityApplicationInfo != null -> "AVAILABLE"
                else -> "UNAVAILABLE"
            },
        )

        val launcherApplicationInfoAttempt = when {
            launcherActivityApplicationInfo != null -> null
            launcherApps == null -> null
            else -> runCatching {
                launcherApps.getApplicationInfo(packageName, 0, user)
            }
        }
        val launcherApplicationInfo = launcherApplicationInfoAttempt?.getOrNull()
        diagnostics += TargetAppMetadataDiagnostic(
            "LAUNCHER_GET_APP_INFO",
            when {
                launcherActivityApplicationInfo != null -> "NOT_NEEDED"
                launcherApps == null -> "SERVICE_UNAVAILABLE"
                launcherApplicationInfoAttempt?.isFailure == true ->
                    failureOutcome(launcherApplicationInfoAttempt.exceptionOrNull())
                launcherApplicationInfo != null -> "AVAILABLE"
                else -> "NO_RESULT"
            },
        )

        // This is a single-package lookup, not an installed-app inventory query.
        val packageManagerApplicationAttempt = runCatching {
            packageManager.getApplicationInfo(packageName, 0)
        }
        val packageManagerApplicationInfo = packageManagerApplicationAttempt.getOrNull()
        diagnostics += TargetAppMetadataDiagnostic(
            "PACKAGE_MANAGER_APP_INFO",
            when {
                packageManagerApplicationAttempt.isFailure ->
                    failureOutcome(packageManagerApplicationAttempt.exceptionOrNull())
                packageManagerApplicationInfo != null -> "AVAILABLE"
                else -> "NO_RESULT"
            },
        )

        val applicationInfo = launcherActivityApplicationInfo
            ?: launcherApplicationInfo
            ?: packageManagerActivity?.applicationInfo
            ?: packageManagerApplicationInfo

        val applicationLabelAttempt = applicationInfo?.let {
            runCatching { it.loadLabel(packageManager)?.toString() }
        }
        val applicationLabel = cleanLabel(applicationLabelAttempt?.getOrNull(), packageName)
        diagnostics += TargetAppMetadataDiagnostic(
            "APPLICATION_LABEL",
            when {
                applicationInfo == null -> "NO_APPLICATION_INFO"
                applicationLabelAttempt?.isFailure == true ->
                    failureOutcome(applicationLabelAttempt.exceptionOrNull())
                applicationLabel != null -> "AVAILABLE"
                else -> "UNUSABLE"
            },
        )

        // LauncherActivityInfo.getLabel() is Android's preferred activity label
        // API and already falls back to the application label when the activity
        // label is not visible. Keep the explicit ApplicationInfo fallback for
        // cases where LauncherApps cannot return a selected activity.
        val launcherActivityLabelAttempt = selectedActivity?.let {
            runCatching { it.label?.toString() }
        }
        val launcherActivityLabel = cleanLabel(launcherActivityLabelAttempt?.getOrNull(), packageName)
        diagnostics += TargetAppMetadataDiagnostic(
            "LAUNCHER_ACTIVITY_LABEL",
            when {
                selectedActivity == null -> "NO_LAUNCHER_ACTIVITY"
                launcherActivityLabelAttempt?.isFailure == true ->
                    failureOutcome(launcherActivityLabelAttempt.exceptionOrNull())
                launcherActivityLabel != null -> "AVAILABLE"
                else -> "UNUSABLE"
            },
        )

        val packageManagerActivityLabelAttempt = packageManagerActivity?.let {
            runCatching { it.loadLabel(packageManager)?.toString() }
        }
        val packageManagerActivityLabel = cleanLabel(
            packageManagerActivityLabelAttempt?.getOrNull(),
            packageName,
        )
        diagnostics += TargetAppMetadataDiagnostic(
            "PACKAGE_MANAGER_ACTIVITY_LABEL",
            when {
                packageManagerActivity == null -> "NO_ACTIVITY_INFO"
                packageManagerActivityLabelAttempt?.isFailure == true ->
                    failureOutcome(packageManagerActivityLabelAttempt.exceptionOrNull())
                packageManagerActivityLabel != null -> "AVAILABLE"
                else -> "UNUSABLE"
            },
        )

        // Keep ADR-0007 precedence: selected-activity label (which Android
        // internally falls back to its application label), then package data.
        val displayName = launcherActivityLabel
            ?: applicationLabel
            ?: packageManagerActivityLabel
            ?: FALLBACK_DISPLAY_NAME

        val density = context.resources.displayMetrics.densityDpi
        val launcherIconAttempt = selectedActivity?.let {
            runCatching { it.getBadgedIcon(density) }
        }
        val launcherIcon = launcherIconAttempt?.getOrNull()
        diagnostics += TargetAppMetadataDiagnostic(
            "LAUNCHER_BADGED_ICON",
            when {
                selectedActivity == null -> "NO_LAUNCHER_ACTIVITY"
                launcherIconAttempt?.isFailure == true ->
                    failureOutcome(launcherIconAttempt.exceptionOrNull())
                launcherIcon != null -> "LOADED"
                else -> "NO_DRAWABLE"
            },
        )

        // Retry the exact selected activity icon without profile badging before
        // leaving LauncherApps metadata and falling back to package-level data.
        val launcherUnbadgedIconAttempt = when {
            launcherIcon != null -> null
            selectedActivity == null -> null
            else -> runCatching { selectedActivity.getIcon(density) }
        }
        val launcherUnbadgedIcon = launcherUnbadgedIconAttempt?.getOrNull()
        diagnostics += TargetAppMetadataDiagnostic(
            "LAUNCHER_UNBADGED_ICON",
            when {
                launcherIcon != null -> "NOT_NEEDED"
                selectedActivity == null -> "NO_LAUNCHER_ACTIVITY"
                launcherUnbadgedIconAttempt?.isFailure == true ->
                    failureOutcome(launcherUnbadgedIconAttempt.exceptionOrNull())
                launcherUnbadgedIcon != null -> "LOADED"
                else -> "NO_DRAWABLE"
            },
        )

        val applicationIconAttempt = when {
            launcherIcon != null || launcherUnbadgedIcon != null -> null
            applicationInfo == null -> null
            else -> runCatching { applicationInfo.loadIcon(packageManager) }
        }
        val applicationIcon = applicationIconAttempt?.getOrNull()
        diagnostics += TargetAppMetadataDiagnostic(
            "APPLICATION_ICON",
            when {
                launcherIcon != null || launcherUnbadgedIcon != null -> "NOT_NEEDED"
                applicationInfo == null -> "NO_APPLICATION_INFO"
                applicationIconAttempt?.isFailure == true ->
                    failureOutcome(applicationIconAttempt.exceptionOrNull())
                applicationIcon != null -> "LOADED"
                else -> "NO_DRAWABLE"
            },
        )

        val activityIconAttempt = when {
            launcherIcon != null || launcherUnbadgedIcon != null || applicationIcon != null -> null
            packageManagerActivity == null -> null
            else -> runCatching { packageManagerActivity.loadIcon(packageManager) }
        }
        val activityIcon = activityIconAttempt?.getOrNull()
        diagnostics += TargetAppMetadataDiagnostic(
            "PACKAGE_MANAGER_ACTIVITY_ICON",
            when {
                launcherIcon != null || launcherUnbadgedIcon != null || applicationIcon != null ->
                    "NOT_NEEDED"
                packageManagerActivity == null -> "NO_ACTIVITY_INFO"
                activityIconAttempt?.isFailure == true ->
                    failureOutcome(activityIconAttempt.exceptionOrNull())
                activityIcon != null -> "LOADED"
                else -> "NO_DRAWABLE"
            },
        )

        val iconDrawable = launcherIcon
            ?: launcherUnbadgedIcon
            ?: applicationIcon
            ?: activityIcon
        val encoding = drawableToPngBase64(iconDrawable)
        diagnostics += TargetAppMetadataDiagnostic("ICON_ENCODING", encoding.outcome)

        val metadataComplete =
            displayName != FALLBACK_DISPLAY_NAME && encoding.base64.isNotBlank()

        return SelectableTargetApp(
            packageName = packageName,
            displayName = displayName,
            activityClassName = activityClassName,
            iconPngBase64 = encoding.base64,
            metadataComplete = metadataComplete,
            metadataDiagnostics = diagnostics,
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

    private fun failureOutcome(failure: Throwable?): String = when (failure) {
        is SecurityException -> "SECURITY_EXCEPTION"
        is PackageManager.NameNotFoundException -> "NOT_FOUND"
        is IllegalArgumentException -> "INVALID_ARGUMENT"
        null -> "FAILED"
        else -> "FAILED"
    }

    private data class IconEncodingResult(
        val base64: String,
        val outcome: String,
    )

    private fun drawableToPngBase64(source: Drawable?): IconEncodingResult {
        if (source == null) {
            return IconEncodingResult("", "NO_DRAWABLE")
        }

        val drawable = try {
            source.constantState?.newDrawable()?.mutate() ?: source.mutate()
        } catch (_: Exception) {
            return IconEncodingResult("", "DRAWABLE_CLONE_FAILED")
        }

        val bitmap = try {
            Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        } catch (_: Exception) {
            return IconEncodingResult("", "BITMAP_ALLOCATION_FAILED")
        }

        val originalBounds = Rect(drawable.bounds)
        var encoded = ""
        var outcome = "DRAW_FAILED"
        try {
            drawable.setBounds(0, 0, ICON_SIZE_PX, ICON_SIZE_PX)
            drawable.draw(Canvas(bitmap))
            ByteArrayOutputStream().use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    outcome = "PNG_COMPRESSION_FAILED"
                } else {
                    encoded = try {
                        Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                    } catch (_: Exception) {
                        ""
                    }
                    outcome = if (encoded.isNotBlank()) "SUCCESS" else "BASE64_ENCODING_FAILED"
                }
            }
        } catch (_: Exception) {
            outcome = "DRAW_FAILED"
            encoded = ""
        } finally {
            runCatching { drawable.bounds = originalBounds }
            bitmap.recycle()
        }

        return IconEncodingResult(encoded, outcome)
    }
}
