package com.quranfirst.app.domain.focus

/**
 * Pure in-memory focus policy. Android services and UI are adapters around this
 * class; this engine never reads UsageStats, displays overlays, stores data, or
 * communicates with a verifier.
 */
enum class FocusPhase {
    IDLE,
    FOCUSING,
    GATE_REQUIRED,
    TEMP_ACCESS_ACTIVE,
    LIMITED,
}

data class FocusSnapshot(
    val phase: FocusPhase = FocusPhase.IDLE,
    val targetPackages: Set<String> = emptySet(),
    val lastTargetPackage: String? = null,
)

class FocusEngine(
    private val ownPackageName: String,
) {
    private var snapshot = FocusSnapshot()

    @Synchronized
    fun current(): FocusSnapshot = snapshot

    @Synchronized
    fun start(targetPackages: Set<String>): FocusSnapshot {
        require(targetPackages.isNotEmpty()) { "Pilih minimal satu aplikasi target." }
        require(targetPackages.none(String::isBlank)) { "Nama paket aplikasi tidak boleh kosong." }
        require(ownPackageName !in targetPackages) { "Quran First tidak dapat menjadi aplikasi target." }
        snapshot = FocusSnapshot(
            phase = FocusPhase.FOCUSING,
            targetPackages = targetPackages.toSet(),
        )
        return snapshot
    }

    @Synchronized
    fun onForegroundPackage(packageName: String): FocusSnapshot {
        if (snapshot.phase == FocusPhase.IDLE || snapshot.phase == FocusPhase.LIMITED) return snapshot

        if (snapshot.phase == FocusPhase.TEMP_ACCESS_ACTIVE) {
            // Access is temporary while the deadline is active. Track only
            // whether a selected target is currently foregrounded so expiry
            // can request the gate immediately when appropriate.
            snapshot = snapshot.copy(
                lastTargetPackage = packageName.takeIf { it in snapshot.targetPackages },
            )
            return snapshot
        }

        if (packageName in snapshot.targetPackages) {
            snapshot = snapshot.copy(
                phase = FocusPhase.GATE_REQUIRED,
                lastTargetPackage = packageName,
            )
        } else if (snapshot.phase == FocusPhase.GATE_REQUIRED) {
            // A different app (including Quran First or the launcher) is now
            // foreground, so the target-app overlay should be removed.
            snapshot = snapshot.copy(
                phase = FocusPhase.FOCUSING,
                lastTargetPackage = null,
            )
        }
        return snapshot
    }

    /** Restore the existing persisted session without issuing a new grant. */
    @Synchronized
    fun restoreSession(targetPackages: Set<String>, temporaryAccessActive: Boolean): FocusSnapshot {
        require(targetPackages.isNotEmpty()) { "Sesi tersimpan tidak memiliki target." }
        require(targetPackages.none(String::isBlank)) { "Target tersimpan tidak valid." }
        require(ownPackageName !in targetPackages) { "Quran First tidak dapat menjadi target." }
        snapshot = FocusSnapshot(
            phase = if (temporaryAccessActive) FocusPhase.TEMP_ACCESS_ACTIVE else FocusPhase.FOCUSING,
            targetPackages = targetPackages.toSet(),
        )
        return snapshot
    }

    /** Enter temporary access only after the application controller validates release. */
    @Synchronized
    fun beginTemporaryAccess(): FocusSnapshot {
        check(snapshot.phase == FocusPhase.FOCUSING) {
            "Akses sementara hanya dapat dimulai saat gerbang fokus tidak sedang aktif."
        }
        snapshot = snapshot.copy(
            phase = FocusPhase.TEMP_ACCESS_ACTIVE,
            lastTargetPackage = null,
        )
        return snapshot
    }

    /**
     * Re-enter pending focus when the deadline expires. If a selected app is
     * still foregrounded, return to GATE_REQUIRED so the adapter can show it.
     */
    @Synchronized
    fun expireTemporaryAccess(): FocusSnapshot {
        if (snapshot.phase != FocusPhase.TEMP_ACCESS_ACTIVE) return snapshot
        snapshot = snapshot.copy(
            phase = if (snapshot.lastTargetPackage != null) {
                FocusPhase.GATE_REQUIRED
            } else {
                FocusPhase.FOCUSING
            },
        )
        return snapshot
    }

    /**
     * Removing the launcher task from Recents is not an explicit Stop Session
     * action. The runtime owner (service) remains responsible for the session.
     */
    @Synchronized
    fun onTaskRemoved(): FocusSnapshot = snapshot

    /**
     * Marks the session uncertain when a required platform capability/runtime
     * is unavailable. LIMITED is never interpreted as an active restriction.
     */
    @Synchronized
    fun markRuntimeLimited(): FocusSnapshot {
        if (snapshot.phase != FocusPhase.IDLE) {
            snapshot = snapshot.copy(
                phase = FocusPhase.LIMITED,
                lastTargetPackage = null,
            )
        }
        return snapshot
    }

    /**
     * Called only by the explicit reading-flow coordinator after its own
     * completion policy has been satisfied. The verifier itself has no access
     * to this engine or to Android permissions/overlay controls.
     */
    @Synchronized
    fun acknowledgeReadingRequirement(): FocusSnapshot {
        if (snapshot.phase == FocusPhase.GATE_REQUIRED) {
            snapshot = snapshot.copy(phase = FocusPhase.FOCUSING, lastTargetPackage = null)
        }
        return snapshot
    }

    /** Only an explicit Stop Session action should call this method. */
    @Synchronized
    fun stop(): FocusSnapshot {
        snapshot = FocusSnapshot()
        return snapshot
    }
}
