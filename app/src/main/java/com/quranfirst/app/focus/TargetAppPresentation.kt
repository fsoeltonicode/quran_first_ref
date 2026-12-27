package com.quranfirst.app.focus

/**
 * Converts the small, explicit prototype allowlist into user-facing labels.
 *
 * Package identifiers stay local to the detector and are never interpolated
 * into notifications. Unknown identifiers use a generic label.
 */
internal object TargetAppPresentation {
    private val displayNames = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.shopee.id" to "Shopee",
    )

    fun notificationMessage(packageName: String): String {
        val appName = displayNames[packageName] ?: "Aplikasi target"
        return "$appName terdeteksi. Pemantauan lokal aktif; Focus Gate otomatis belum diterapkan."
    }
}
