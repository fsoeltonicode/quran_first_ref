package com.quranfirst.app.application.focus

/**
 * Public ApplicationExitInfo exposes REASON_USER_REQUESTED for Force Stop and
 * Task Manager Stop. Such exits must never resume the old Focus session.
 */
object FocusRecoveryAdmissionPolicy {
    fun mayResume(
        recoverySuppressed: Boolean,
        lastExitReason: Int?,
        userRequestedStopReason: Int,
    ): Boolean = !recoverySuppressed && lastExitReason != userRequestedStopReason
}
