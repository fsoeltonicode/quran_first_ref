package com.quranfirst.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.quranfirst.app.application.focus.FocusSessionCheckpoint
import java.util.concurrent.CompletableFuture
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomFocusSessionRepositoryTest {
    @Test
    fun activeSessionAndSelectedTargetsCommitUpdateAndDeleteAtomically() {
        System.loadLibrary("sqlcipher")
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        val passphrase = ByteArray(32) { index -> (index + 1).toByte() }
        val database = Room.inMemoryDatabaseBuilder(
            context,
            QuranFirstDatabase::class.java,
        )
            .openHelperFactory(SupportOpenHelperFactory(passphrase, null, true))
            .build()
        val repository = RoomFocusSessionRepository(CompletableFuture.completedFuture(database))

        try {
            val original = checkpoint()
            repository.saveActiveSession(original)
            assertEquals(original, repository.loadActiveSession())

            val updated = original.copy(
                lastObservedWallClockMillis = original.lastObservedWallClockMillis + 15_000L,
            )
            repository.saveActiveSession(updated)
            assertEquals(updated, repository.loadActiveSession())

            repository.deleteActiveSession()
            assertNull(repository.loadActiveSession())
        } finally {
            database.close()
            passphrase.fill(0)
        }
    }

    private fun checkpoint() = FocusSessionCheckpoint(
        sessionId = "session-room-test",
        startedAtWallClockMillis = 1_000_000L,
        startedAtElapsedRealtimeMillis = 5_000L,
        bootCount = 4,
        sessionStatus = "RUNNING",
        accessDurationMinutes = 15,
        timerStatus = "ACTIVE",
        grantId = "grant-room-test",
        deadlineElapsedRealtimeMillis = 905_000L,
        grantStartedAtWallClockMillis = 1_005_000L,
        grantDeadlineWallClockMillis = 1_905_000L,
        lastObservedWallClockMillis = 1_005_000L,
        overlayStatus = "UNKNOWN",
        selectedTargetPackageIds = setOf("com.example.alpha", "com.example.beta"),
    )
}
