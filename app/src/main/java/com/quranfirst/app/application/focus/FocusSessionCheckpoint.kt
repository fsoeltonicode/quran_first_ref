package com.quranfirst.app.application.focus

/**
 * App-owned persistence contract for the single active Focus session.
 * Package IDs are retained only while this session exists.
 */
data class FocusSessionCheckpoint(
    val sessionId: String,
    val startedAtWallClockMillis: Long,
    val startedAtElapsedRealtimeMillis: Long,
    val bootCount: Int,
    val sessionStatus: String,
    val accessDurationMinutes: Int,
    val timerStatus: String,
    val grantId: String?,
    val deadlineElapsedRealtimeMillis: Long?,
    val grantStartedAtWallClockMillis: Long?,
    val grantDeadlineWallClockMillis: Long?,
    val lastObservedWallClockMillis: Long,
    val overlayStatus: String,
    val selectedTargetPackageIds: Set<String>,
)

data class FocusSessionStartContext(
    val sessionId: String,
    val startedAtWallClockMillis: Long,
    val startedAtElapsedRealtimeMillis: Long,
    val bootCount: Int,
)

enum class FocusSessionRestoreOutcome {
    RESTORED,
    NO_SESSION,
    EXPIRED_GRANT,
    FAIL_CLOSED,
}

interface FocusSessionRepository {
    /** Synchronous contract; callers must invoke it only from a worker thread. */
    fun saveActiveSession(checkpoint: FocusSessionCheckpoint)
    fun loadActiveSession(): FocusSessionCheckpoint?
    fun deleteActiveSession()
}
