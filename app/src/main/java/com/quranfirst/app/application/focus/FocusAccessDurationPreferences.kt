package com.quranfirst.app.application.focus

/**
 * Application-owned port for the configured temporary-access duration.
 *
 * Implementations may perform blocking local I/O. Callers must invoke these
 * methods on the injected application worker, never on the Android main thread.
 */
interface FocusAccessDurationPreferences {
    fun loadAccessDurationMinutes(): Int
    fun saveAccessDurationMinutes(minutes: Int)
}
