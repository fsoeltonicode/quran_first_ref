package com.quranfirst.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update

@Dao
interface FocusSessionDao {
    @Transaction
    @Query("SELECT * FROM focus_sessions LIMIT 1")
    fun loadActiveSession(): FocusSessionWithTargets?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertSession(session: FocusSessionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertTargets(targets: List<FocusSessionTargetEntity>)

    @Update
    fun updateSession(session: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions")
    fun deleteActiveSession()

    @Transaction
    fun saveActiveSession(
        session: FocusSessionEntity,
        selectedPackageIds: List<String>,
    ) {
        require(selectedPackageIds.isNotEmpty())
        require(selectedPackageIds.all(String::isNotBlank))
        require(selectedPackageIds.distinct().size == selectedPackageIds.size)
        val existing = loadActiveSession()
        if (existing == null || existing.session.sessionId != session.sessionId) {
            deleteActiveSession()
            insertSession(session)
            insertTargets(
                selectedPackageIds.map { packageName ->
                    FocusSessionTargetEntity(session.sessionId, packageName)
                },
            )
        } else {
            val existingTargets = existing.targets.mapTo(linkedSetOf()) { it.packageName }
            require(existingTargets == selectedPackageIds.toSet()) {
                "Target aktif tidak boleh berubah di tengah sesi."
            }
            updateSession(session)
        }
    }

    @Transaction
    fun deleteActiveSessionAndTargets() {
        deleteActiveSession()
    }
}
