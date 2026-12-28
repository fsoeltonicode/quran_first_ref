package com.quranfirst.app.application.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusPrototypeCoordinatorTest {
    @Test
    fun refreshCapabilitiesUpdatesPresentationState() {
        val store = FocusSessionStateStore()
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(
                usageAccessGranted = true,
                overlayPermissionGranted = false,
            ),
        )
        val coordinator = FocusPrototypeCoordinator(gateway, store)

        coordinator.refreshSpecialAccess()

        assertTrue(coordinator.state().usageAccessGranted)
        assertFalse(coordinator.state().overlayPermissionGranted)
    }

    @Test
    fun foregroundProbeResultIsMappedToPresentationMessage() {
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(true, true),
            foregroundObservation = ForegroundAppObservation("com.whatsapp", 7),
        )
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore())
        coordinator.refreshSpecialAccess()

        coordinator.probeForegroundEvent()

        assertTrue(coordinator.state().focusProbeMessage.contains("com.whatsapp"))
        assertTrue(coordinator.state().focusProbeMessage.contains("7 detik"))
    }

    @Test
    fun missingUsageAccessPreventsProbeAndExplainsRequiredPermission() {
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(false, true),
        )
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore())

        coordinator.probeForegroundEvent()

        assertEquals(
            "Aktifkan Usage Access terlebih dahulu.",
            coordinator.state().focusProbeMessage,
        )
        assertFalse(gateway.foregroundProbeCalled)
    }

    @Test
    fun runtimeStateUpdatesSessionMessageWithoutActivityOwnership() {
        val store = FocusSessionStateStore()
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), store)

        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)

        assertTrue(coordinator.state().focusSessionMessage.contains("berjalan"))
    }

    @Test
    fun startingSessionPublishesStartingStateBeforeServiceCallback() {
        val store = FocusSessionStateStore()
        val gateway = FakeGateway(startOutcome = FocusSessionStartOutcome.Started)
        val coordinator = FocusPrototypeCoordinator(gateway, store)

        coordinator.startFocusSession()

        assertEquals(FocusSessionRuntimeStatus.STARTING, store.snapshot().sessionStatus)
        coordinator.stopFocusSession()
        assertTrue(gateway.stopCalled)
    }

    @Test
    fun cancelledExportIsReportedWithoutCallingAndroidGateway() {
        val gateway = FakeGateway()
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore())

        coordinator.exportDiagnostic(null)

        assertEquals("Ekspor dibatalkan.", coordinator.state().exportMessage)
        assertFalse(gateway.exportCalled)
    }

    private class FakeGateway(
        private val capabilities: FocusPrototypeCapabilities =
            FocusPrototypeCapabilities(false, false),
        private val foregroundObservation: ForegroundAppObservation? = null,
        private val startOutcome: FocusSessionStartOutcome =
            FocusSessionStartOutcome.UsageAccessRequired,
    ) : FocusPrototypeGateway {
        var foregroundProbeCalled = false
        var exportCalled = false
        var stopCalled = false

        override fun readCapabilities(): FocusPrototypeCapabilities = capabilities

        override fun latestForegroundApp(): ForegroundAppObservation? {
            foregroundProbeCalled = true
            return foregroundObservation
        }

        override fun startFocusSession(): FocusSessionStartOutcome = startOutcome

        override fun stopFocusSession(): Result<Unit> {
            stopCalled = true
            return Result.success(Unit)
        }

        override fun showManualOverlay(onDismiss: () -> Unit): ManualOverlayTestOutcome =
            ManualOverlayTestOutcome.SHOWN

        override fun removeManualOverlay(): Boolean = true

        override fun exportDiagnostic(
            destination: String,
            usageAccessGranted: Boolean,
            overlayPermissionGranted: Boolean,
        ): Result<Unit> {
            exportCalled = true
            return Result.success(Unit)
        }
    }
}
