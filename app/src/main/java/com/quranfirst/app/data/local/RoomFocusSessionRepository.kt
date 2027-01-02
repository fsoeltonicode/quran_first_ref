package com.quranfirst.app.data.local

import com.quranfirst.app.application.focus.FocusSessionCheckpoint
import com.quranfirst.app.application.focus.FocusSessionRepository
import com.quranfirst.app.domain.focus.FocusAccessTimer
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException

/**
 * Room adapter. All methods are synchronous by design and MUST be called from
 * the Focus monitor worker, never from the main thread.
 */
class RoomFocusSessionRepository(
    private val databaseReady: CompletableFuture<QuranFirstDatabase>,
) : FocusSessionRepository {
    override fun saveActiveSession(checkpoint: FocusSessionCheckpoint) {
        require(checkpoint.sessionId.isNotBlank())
        require(checkpoint.selectedTargetPackageIds.isNotEmpty())
        require(checkpoint.selectedTargetPackageIds.none(String::isBlank))
        require(checkpoint.selectedTargetPackageIds.size == checkpoint.selectedTargetPackageIds.distinct().size)
        require(checkpoint.accessDurationMinutes in SUPPORTED_DURATIONS)
        database().focusSessionDao().replaceActiveSession(
            session = FocusSessionEntity(
                sessionId = checkpoint.sessionId,
                startedAtWallClockMillis = checkpoint.startedAtWallClockMillis,
                startedAtElapsedRealtimeMillis = checkpoint.startedAtElapsedRealtimeMillis,
                bootCount = checkpoint.bootCount,
                sessionStatus = checkpoint.sessionStatus,
                accessDurationMinutes = checkpoint.accessDurationMinutes,
                timerStatus = checkpoint.timerStatus,
                grantId = checkpoint.grantId,
                deadlineElapsedRealtimeMillis = checkpoint.deadlineElapsedRealtimeMillis,
                grantStartedAtWallClockMillis = checkpoint.grantStartedAtWallClockMillis,
                grantDeadlineWallClockMillis = checkpoint.grantDeadlineWallClockMillis,
                lastObservedWallClockMillis = checkpoint.lastObservedWallClockMillis,
                overlayStatus = checkpoint.overlayStatus,
            ),
            selectedPackageIds = checkpoint.selectedTargetPackageIds.toList(),
        )
    }

    override fun loadActiveSession(): FocusSessionCheckpoint? {
        val saved = database().focusSessionDao().loadActiveSession() ?: return null
        return FocusSessionCheckpoint(
            sessionId = saved.session.sessionId,
            startedAtWallClockMillis = saved.session.startedAtWallClockMillis,
            startedAtElapsedRealtimeMillis = saved.session.startedAtElapsedRealtimeMillis,
            bootCount = saved.session.bootCount,
            sessionStatus = saved.session.sessionStatus,
            accessDurationMinutes = saved.session.accessDurationMinutes,
            timerStatus = saved.session.timerStatus,
            grantId = saved.session.grantId,
            deadlineElapsedRealtimeMillis = saved.session.deadlineElapsedRealtimeMillis,
            grantStartedAtWallClockMillis = saved.session.grantStartedAtWallClockMillis,
            grantDeadlineWallClockMillis = saved.session.grantDeadlineWallClockMillis,
            lastObservedWallClockMillis = saved.session.lastObservedWallClockMillis,
            overlayStatus = saved.session.overlayStatus,
            selectedTargetPackageIds = saved.targets.mapTo(linkedSetOf()) { it.packageName },
        )
    }

    override fun deleteActiveSession() {
        database().focusSessionDao().deleteActiveSessionAndTargets()
    }

    private fun database(): QuranFirstDatabase = try {
        databaseReady.get()
    } catch (failure: InterruptedException) {
        Thread.currentThread().interrupt()
        throw IllegalStateException("Penyimpanan Focus terenkripsi belum siap.", failure)
    } catch (failure: ExecutionException) {
        throw IllegalStateException("Penyimpanan Focus terenkripsi tidak tersedia.", failure.cause)
    }

    companion object {
        private val SUPPORTED_DURATIONS = FocusAccessTimer.AVAILABLE_DURATION_MINUTES.toSet()
    }
}
