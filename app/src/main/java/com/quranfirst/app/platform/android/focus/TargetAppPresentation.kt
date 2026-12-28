package com.quranfirst.app.platform.android.focus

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

    fun displayName(packageName: String): String? = displayNames[packageName]

    fun pendingMessage(packageName: String): String {
        val appName = displayName(packageName) ?: "Aplikasi target"
        return "$appName terdeteksi. Menyiapkan gerbang fokus uji."
    }

    fun notificationMessage(packageName: String): String {
        val appName = displayName(packageName) ?: "Aplikasi target"
        return "$appName terdeteksi. Gerbang fokus uji dipasang; alur membaca dan akses otomatis belum aktif."
    }
}
