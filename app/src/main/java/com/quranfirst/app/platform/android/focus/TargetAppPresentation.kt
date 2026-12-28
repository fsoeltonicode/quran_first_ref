package com.quranfirst.app.platform.android.focus

/**
 * Converts catalog package identifiers into short user-facing labels.
 * Unknown identifiers are deliberately not interpolated into notifications.
 */
internal object TargetAppPresentation {
    fun displayName(packageName: String): String? =
        SupportedTargetAppCatalog.displayName(packageName)

    fun pendingMessage(packageName: String): String {
        val appName = displayName(packageName) ?: "Aplikasi target"
        return "$appName terdeteksi. Menyiapkan gerbang fokus uji."
    }

    fun notificationMessage(packageName: String): String {
        val appName = displayName(packageName) ?: "Aplikasi target"
        return "$appName terdeteksi. Gerbang fokus uji dipasang; alur membaca dan akses otomatis belum aktif."
    }
}
