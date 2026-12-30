package com.quranfirst.app.domain.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class FocusEngineTest {
    private val engine = FocusEngine(ownPackageName = "com.quranfirst.app")

    @Test
    fun startRequiresAtLeastOneTarget() {
        assertThrows(IllegalArgumentException::class.java) {
            engine.start(emptySet())
        }
        assertEquals(FocusPhase.IDLE, engine.current().phase)
    }

    @Test
    fun ownPackageCannotBeATarget() {
        assertThrows(IllegalArgumentException::class.java) {
            engine.start(setOf("com.quranfirst.app"))
        }
    }

    @Test
    fun targetForegroundRequiresGateAndRecordsOnlyInMemoryPackage() {
        engine.start(setOf("com.example.social"))

        val result = engine.onForegroundPackage("com.example.social")

        assertEquals(FocusPhase.GATE_REQUIRED, result.phase)
        assertEquals("com.example.social", result.lastTargetPackage)
    }

    @Test
    fun unrelatedForegroundPackageDoesNotTriggerGate() {
        engine.start(setOf("com.example.social"))

        val result = engine.onForegroundPackage("com.example.reader")

        assertEquals(FocusPhase.FOCUSING, result.phase)
        assertNull(result.lastTargetPackage)
    }

    @Test
    fun ownPackageDoesNotTriggerGate() {
        engine.start(setOf("com.example.social"))

        val result = engine.onForegroundPackage("com.quranfirst.app")

        assertEquals(FocusPhase.FOCUSING, result.phase)
    }

    @Test
    fun leavingTargetForegroundClearsPendingGate() {
        engine.start(setOf("com.example.social"))
        engine.onForegroundPackage("com.example.social")

        val result = engine.onForegroundPackage("com.example.reader")

        assertEquals(FocusPhase.FOCUSING, result.phase)
        assertNull(result.lastTargetPackage)
    }

    @Test
    fun returningToOwnAppClearsPendingGate() {
        engine.start(setOf("com.example.social"))
        engine.onForegroundPackage("com.example.social")

        val result = engine.onForegroundPackage("com.quranfirst.app")

        assertEquals(FocusPhase.FOCUSING, result.phase)
        assertNull(result.lastTargetPackage)
    }

    @Test
    fun readingAcknowledgementReturnsToFocusing() {
        engine.start(setOf("com.example.social"))
        engine.onForegroundPackage("com.example.social")

        val result = engine.acknowledgeReadingRequirement()

        assertEquals(FocusPhase.FOCUSING, result.phase)
        assertNull(result.lastTargetPackage)
    }

    @Test
    fun removingRecentAppsTaskDoesNotStopSession() {
        engine.start(setOf("com.example.social"))
        engine.onForegroundPackage("com.example.social")

        val result = engine.onTaskRemoved()

        assertEquals(FocusPhase.GATE_REQUIRED, result.phase)
        assertEquals(setOf("com.example.social"), result.targetPackages)
        assertEquals("com.example.social", result.lastTargetPackage)
    }

    @Test
    fun runtimeUnavailableMovesActiveSessionToLimited() {
        engine.start(setOf("com.example.social"))

        val result = engine.markRuntimeLimited()

        assertEquals(FocusPhase.LIMITED, result.phase)
        assertEquals(setOf("com.example.social"), result.targetPackages)
        assertNull(result.lastTargetPackage)
    }

    @Test
    fun limitedSessionDoesNotTreatTargetEventAsSuccessfulGate() {
        engine.start(setOf("com.example.social"))
        engine.markRuntimeLimited()

        val result = engine.onForegroundPackage("com.example.social")

        assertEquals(FocusPhase.LIMITED, result.phase)
        assertNull(result.lastTargetPackage)
    }

    @Test
    fun stopClearsSessionAndTargets() {
        engine.start(setOf("com.example.social"))
        engine.onForegroundPackage("com.example.social")

        val result = engine.stop()

        assertEquals(FocusSnapshot(), result)
    }

    @Test
    fun temporaryAccessTracksForegroundTargetWithoutShowingGateUntilExpiry() {
        engine.start(setOf("com.example.social"))
        engine.beginTemporaryAccess()

        val target = engine.onForegroundPackage("com.example.social")

        assertEquals(FocusPhase.TEMP_ACCESS_ACTIVE, target.phase)
        assertEquals("com.example.social", target.lastTargetPackage)

        val expired = engine.expireTemporaryAccess()

        assertEquals(FocusPhase.GATE_REQUIRED, expired.phase)
        assertEquals("com.example.social", expired.lastTargetPackage)
    }

    @Test
    fun temporaryAccessExpiryWithoutTargetReturnsToFocusing() {
        engine.start(setOf("com.example.social"))
        engine.beginTemporaryAccess()

        val expired = engine.expireTemporaryAccess()

        assertEquals(FocusPhase.FOCUSING, expired.phase)
        assertNull(expired.lastTargetPackage)
    }

}
