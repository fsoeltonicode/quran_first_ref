package com.quranfirst.app.application.focus

import java.util.concurrent.Executor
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
    fun refreshLoadsSupportedAppsAndSelectionCanBeChanged() {
        val gateway = FakeGateway()
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore())

        coordinator.refreshSupportedTargetApps()

        assertEquals(2, coordinator.state().selectableTargetApps.size)
        coordinator.setTargetAppSelected("com.whatsapp", true)
        coordinator.setTargetAppSelected("com.shopee.id", true)
        coordinator.setTargetAppSelected("com.whatsapp", false)

        assertEquals(setOf("com.shopee.id"), coordinator.state().selectedTargetPackages)
    }

    @Test
    fun refreshDropsSelectionWhenAppIsNoLongerAvailable() {
        val gateway = FakeGateway()
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore())
        coordinator.refreshSupportedTargetApps()
        coordinator.setTargetAppSelected("com.whatsapp", true)

        gateway.availableApps = listOf(SelectableTargetApp("com.shopee.id", "Shopee"))
        coordinator.refreshSupportedTargetApps()

        assertEquals(setOf("com.shopee.id"), coordinator.state().selectableTargetApps.map { it.packageName }.toSet())
        assertTrue(coordinator.state().selectedTargetPackages.isEmpty())
    }

    @Test
    fun unsupportedAppCannotBeAddedToSelection() {
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), FocusSessionStateStore())
        coordinator.refreshSupportedTargetApps()

        coordinator.setTargetAppSelected("com.instagram.android", true)

        assertTrue(coordinator.state().selectedTargetPackages.isEmpty())
        assertTrue(coordinator.state().targetAppsMessage.contains("tidak tersedia"))
    }

    @Test
    fun startRequiresAtLeastOneSelectedApp() {
        val gateway = FakeGateway()
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore())
        coordinator.refreshSupportedTargetApps()

        val outcome = coordinator.startFocusSession()

        assertEquals(FocusSessionStartOutcome.TargetAppSelectionRequired, outcome)
        assertFalse(gateway.startCalled)
    }

    @Test
    fun startPassesOnlySelectedAppsToGateway() {
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(true, true),
            startOutcome = FocusSessionStartOutcome.Started,
        )
        val store = FocusSessionStateStore()
        val coordinator = FocusPrototypeCoordinator(gateway, store)
        coordinator.refreshSupportedTargetApps()
        coordinator.setTargetAppSelected("com.shopee.id", true)

        val outcome = coordinator.startFocusSession()

        assertEquals(FocusSessionStartOutcome.Started, outcome)
        assertEquals(setOf("com.shopee.id"), gateway.startedTargetPackages)
        assertEquals(FocusSessionRuntimeStatus.STARTING, store.snapshot().sessionStatus)
    }

    @Test
    fun cannotStartSecondSessionWhileOneIsActive() {
        val gateway = FakeGateway(startOutcome = FocusSessionStartOutcome.Started)
        val store = FocusSessionStateStore()
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        val coordinator = FocusPrototypeCoordinator(gateway, store)
        coordinator.refreshSupportedTargetApps()
        coordinator.setTargetAppSelected("com.whatsapp", true)

        val outcome = coordinator.startFocusSession()

        assertEquals(FocusSessionStartOutcome.SessionAlreadyActive, outcome)
        assertFalse(gateway.startCalled)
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
    fun potentiallyBlockingForegroundProbeIsSubmittedToWorker() {
        val queuedTasks = mutableListOf<Runnable>()
        val worker = Executor { command -> queuedTasks += command }
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(true, true),
            foregroundObservation = ForegroundAppObservation("com.whatsapp", 2),
        )
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore(), worker)
        coordinator.refreshSpecialAccess()

        coordinator.probeForegroundEvent()

        assertFalse(gateway.foregroundProbeCalled)
        assertTrue(coordinator.state().focusProbeMessage.contains("Memeriksa"))
        queuedTasks.single().run()
        assertTrue(gateway.foregroundProbeCalled)
        assertTrue(coordinator.state().focusProbeMessage.contains("2 detik"))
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
        coordinator.refreshSupportedTargetApps()
        coordinator.setTargetAppSelected("com.whatsapp", true)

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

    @Test
    fun cannotChangeSelectionDuringAnActiveSession() {
        val store = FocusSessionStateStore()
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), store)
        coordinator.refreshSupportedTargetApps()

        coordinator.setTargetAppSelected("com.whatsapp", true)

        assertTrue(coordinator.state().selectedTargetPackages.isEmpty())
        assertTrue(coordinator.state().targetAppsMessage.contains("Hentikan sesi aktif"))
    }

    private class FakeGateway(
        private val capabilities: FocusPrototypeCapabilities =
            FocusPrototypeCapabilities(false, false),
        private val foregroundObservation: ForegroundAppObservation? = null,
        private val startOutcome: FocusSessionStartOutcome =
            FocusSessionStartOutcome.UsageAccessRequired,
    ) : FocusPrototypeGateway {
        var availableApps: List<SelectableTargetApp> = listOf(
            SelectableTargetApp("com.whatsapp", "WhatsApp"),
            SelectableTargetApp("com.shopee.id", "Shopee"),
        )
        var foregroundProbeCalled = false
        var exportCalled = false
        var stopCalled = false
        var startCalled = false
        var startedTargetPackages: Set<String>? = null

        override fun readCapabilities(): FocusPrototypeCapabilities = capabilities

        override fun selectableTargetApps(): List<SelectableTargetApp> = availableApps

        override fun latestForegroundApp(): ForegroundAppObservation? {
            foregroundProbeCalled = true
            return foregroundObservation
        }

        override fun startFocusSession(
            selectedTargetPackages: Set<String>,
        ): FocusSessionStartOutcome {
            startCalled = true
            startedTargetPackages = selectedTargetPackages
            return startOutcome
        }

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
