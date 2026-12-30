package com.quranfirst.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface FocusSessionDao {
    @Transaction
    @Query("SELECT * FROM focus_sessions LIMIT 1")
    fun loadActiveSession(): FocusSessionWithTargets?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertSession(session: FocusSessionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertTargets(targets: List<FocusSessionTargetEntity>)

    @Query("DELETE FROM focus_sessions")
    fun deleteActiveSession()

    @Transaction
    fun replaceActiveSession(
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
    fun deleteActiveSessionAndTargets() {
        deleteActiveSession()
    }
}
