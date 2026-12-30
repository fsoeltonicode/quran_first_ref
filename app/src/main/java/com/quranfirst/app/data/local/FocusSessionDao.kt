package com.quranfirst.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions LIMIT 1")
    suspend fun loadActiveSession(): FocusSessionEntity?

    @Query("SELECT packageName FROM focus_session_targets WHERE sessionId = :sessionId ORDER BY packageName")
    suspend fun loadSelectedTargetPackageIds(sessionId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: FocusSessionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTargets(targets: List<FocusSessionTargetEntity>)

    @Query("DELETE FROM focus_sessions")
    suspend fun deleteActiveSession()

    @Transaction
    suspend fun replaceActiveSession(
        session: FocusSessionEntity,
        selectedPackageIds: List<String>,
    ) {
        require(selectedPackageIds.isNotEmpty())
        require(selectedPackageIds.all(String::isNotBlank))
        require(selectedPackageIds.distinct().size == selectedPackageIds.size)
        deleteActiveSession()
        insertSession(session)
        insertTargets(
            selectedPackageIds.map { packageName ->
                FocusSessionTargetEntity(session.sessionId, packageName)
            },
        )
    }

    @Transaction
    suspend fun deleteActiveSessionAndTargets() {
        deleteActiveSession()
    }
}
