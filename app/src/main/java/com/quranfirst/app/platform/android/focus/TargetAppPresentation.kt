package com.quranfirst.app.platform.android.focus

/**
 * Formats labels supplied by the user-mediated Android app picker.
 * Package identifiers are not used as notification fallback values.
 */
internal object TargetAppPresentation {
    fun safeDisplayName(displayName: String, packageName: String): String {
        val candidate = displayName.trim()
        return candidate.takeIf {
            it.isNotBlank() && !it.equals(packageName, ignoreCase = true)
        } ?: "Aplikasi pilihan"
    }

    fun pendingMessage(displayName: String): String {
        val appName = displayName.ifBlank { "Aplikasi pilihan" }
        return "$appName terdeteksi. Menyiapkan gerbang fokus uji."
    }

    fun notificationMessage(displayName: String): String {
        val appName = displayName.ifBlank { "Aplikasi pilihan" }
        return "$appName terdeteksi. Gerbang fokus uji dipasang; alur membaca dan akses otomatis belum aktif."
    }
}
