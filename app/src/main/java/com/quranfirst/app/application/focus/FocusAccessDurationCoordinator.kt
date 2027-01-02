package com.quranfirst.app.application.focus

import com.quranfirst.app.domain.focus.FocusAccessTimer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Application boundary for the non-sensitive configured Focus duration.
 * DataStore owns persistence; FocusPrototypeCoordinator remains the authority
 * for whether the runtime may accept a duration change.
 */
interface FocusAccessDurationRepository {
    val accessDurationMinutes: Flow<Int>
    suspend fun setAccessDurationMinutes(minutes: Int)
}

class FocusAccessDurationCoordinator(
    private val repository: FocusAccessDurationRepository,
    private val canChangeDuration: () -> Boolean,
    private val applyRuntimeDuration: (Int) -> Boolean,
) {
    private val mutex = Mutex()

    suspend fun restoreStoredDuration(): Boolean {
        val storedMinutes = repository.accessDurationMinutes.first()
        require(storedMinutes in FocusAccessTimer.AVAILABLE_DURATION_MINUTES)
        // Recreated Activities must not rewrite a duration while an existing
        // in-process session or temporary grant is using the current runtime value.
        if (!canChangeDuration()) return true
        check(applyRuntimeDuration(storedMinutes)) {
            "Runtime Focus tidak menerima durasi tersimpan."
        }
        return true
    }

    suspend fun setAccessDurationMinutes(minutes: Int): Boolean = mutex.withLock {
        require(minutes in FocusAccessTimer.AVAILABLE_DURATION_MINUTES) {
            "Durasi akses tidak didukung."
        }
        if (!canChangeDuration()) return@withLock false

        val previousMinutes = repository.accessDurationMinutes.first()
        repository.setAccessDurationMinutes(minutes)

        if (applyRuntimeDuration(minutes)) {
            true
        } else {
            // The runtime may have become active while DataStore was committing.
            // Restore the prior preference instead of leaving UI and runtime split.
            repository.setAccessDurationMinutes(previousMinutes)
            false
        }
    }
}
