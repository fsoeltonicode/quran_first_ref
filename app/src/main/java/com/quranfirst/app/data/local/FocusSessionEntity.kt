package com.quranfirst.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One active Focus session checkpoint. No historical session or app catalog
 * is retained by this prototype table.
 */
@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey val sessionId: String,
    val startedAtWallClockMillis: Long,
    val startedAtElapsedRealtimeMillis: Long,
    val bootCount: Int,
    @ColumnInfo(defaultValue = "'RUNNING'") val sessionStatus: String,
    val accessDurationMinutes: Int,
    val timerStatus: String,
    val grantId: String?,
    val deadlineElapsedRealtimeMillis: Long?,
    val grantStartedAtWallClockMillis: Long?,
    val grantDeadlineWallClockMillis: Long?,
    val lastObservedWallClockMillis: Long,
    val overlayStatus: String,
)

@Entity(
    tableName = "focus_session_targets",
    primaryKeys = ["sessionId", "packageName"],
    foreignKeys = [
        ForeignKey(
            entity = FocusSessionEntity::class,
            parentColumns = ["sessionId"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["sessionId"])],
)
data class FocusSessionTargetEntity(
    val sessionId: String,
    val packageName: String,
)

 
data class FocusSessionWithTargets(
    @androidx.room.Embedded val session: FocusSessionEntity,
    @androidx.room.Relation(
        parentColumn = "sessionId",
        entityColumn = "sessionId",
    )
    val targets: List<FocusSessionTargetEntity>,
)
