package com.quranfirst.app.platform.android.focus

import android.content.Context
import com.quranfirst.app.application.focus.SelectableTargetApp

/**
 * Finite app catalog for the device-feasibility prototype.
 *
 * Keep this list synchronized with the manifest's exact <queries> declarations.
 * Adding a package requires a documented product/policy review and device tests.
 */
internal object SupportedTargetAppCatalog {
    private data class Definition(
        val packageName: String,
        val fallbackDisplayName: String,
    )

    private val definitions = listOf(
        Definition("com.whatsapp", "WhatsApp"),
        Definition("com.shopee.id", "Shopee"),
    )
    private val definitionsByPackage = definitions.associateBy { it.packageName }

    fun installedApps(context: Context): List<SelectableTargetApp> {
        val packageManager = context.packageManager
        return definitions.mapNotNull { definition ->
            val applicationInfo = runCatching {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(definition.packageName, 0)
            }.getOrNull() ?: return@mapNotNull null

            val label = runCatching {
                packageManager.getApplicationLabel(applicationInfo).toString()
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: definition.fallbackDisplayName

            SelectableTargetApp(
                packageName = definition.packageName,
                displayName = label,
            )
        }.sortedBy { it.displayName.lowercase() }
    }

    fun isSupportedSelection(packageNames: Set<String>): Boolean =
        packageNames.isNotEmpty() && packageNames.all { it in definitionsByPackage }

    fun displayName(packageName: String): String? =
        definitionsByPackage[packageName]?.fallbackDisplayName

    fun supportedPackageNames(): Set<String> = definitionsByPackage.keys
}
