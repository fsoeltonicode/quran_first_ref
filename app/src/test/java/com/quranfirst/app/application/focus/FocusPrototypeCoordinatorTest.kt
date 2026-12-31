package com.quranfirst.app.application.focus

import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusPrototypeCoordinatorTest {
    @Test
    fun opensInAppLauncherCatalogWithoutSelectingAnythingAndClearsItOnClose() {
        val apps = listOf(
            SelectableTargetApp("com.sample.reader", "Sample Reader", "com.sample.reader.Launcher", "icon-reader"),
            SelectableTargetApp("com.sample.maps", "Sample Maps", "com.sample.maps.Launcher", "icon-maps"),
        )
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(launchableApps = apps),
            FocusSessionStateStore(),
        )

        coordinator.openTargetAppPicker()

        assertTrue(coordinator.state().targetAppPickerOpen)
        assertEquals(
            apps.sortedBy { it.displayName.lowercase() },
            coordinator.state().launchableTargetApps,
        )
        assertTrue(coordinator.state().selectableTargetApps.isEmpty())
        assertTrue(coordinator.state().selectedTargetPackages.isEmpty())

        coordinator.closeTargetAppPicker()

        assertFalse(coordinator.state().targetAppPickerOpen)
        assertTrue(coordinator.state().launchableTargetApps.isEmpty())
        assertTrue(coordinator.state().selectableTargetApps.isEmpty())
    }

    @Test
    fun cannotStartAnotherSessionWhileOverlayCleanupIsUnconfirmed() {
        val store = FocusSessionStateStore()
        store.updateOverlayStatus(BlockingOverlayRuntimeStatus.FAILED)
        store.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(true, true),
            startOutcome = FocusSessionStartOutcome.Started,
        )
        val coordinator = FocusPrototypeCoordinator(gateway, store)
        coordinator.addSelectedTargetApp("com.sample.reader", "com.sample.reader.Launcher")
        coordinator.refreshSpecialAccess()

        assertFalse(coordinator.state().canStartFocusSession)
        assertTrue(coordinator.state().focusSessionEligibilityMessage.contains("belum dapat dipastikan berhenti"))

        val outcome = coordinator.startFocusSession()

        assertEquals(FocusSessionStartOutcome.SessionAlreadyActive, outcome)
        assertFalse(gateway.startCalled)
        assertTrue(coordinator.state().focusSessionMessage.contains("belum dapat dipastikan berhenti"))
    }

    @Test
    fun canStartAnotherSessionAfterLimitedRuntimeConfirmsOverlayRemoval() {
        val store = FocusSessionStateStore()
        store.updateOverlayStatus(BlockingOverlayRuntimeStatus.NOT_ATTACHED)
        store.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(true, true),
            startOutcome = FocusSessionStartOutcome.Started,
        )
        val coordinator = FocusPrototypeCoordinator(gateway, store)
        coordinator.addSelectedTargetApp("com.sample.reader", "com.sample.reader.Launcher")
        coordinator.refreshSpecialAccess()

        assertTrue(coordinator.state().canStartFocusSession)
        val outcome = coordinator.startFocusSession()

        assertEquals(FocusSessionStartOutcome.Started, outcome)
        assertTrue(gateway.startCalled)
        assertEquals(FocusSessionRuntimeStatus.STARTING, store.snapshot().sessionStatus)
    }

    @Test
    fun catalogSelectionAddsOnlyCheckedAppsAndRemovalUpdatesTheSelectedSet() {
        val reader = SelectableTargetApp(
            "com.sample.reader",
            "Sample Reader",
            "com.sample.reader.Launcher",
            "reader-icon",
        )
        val maps = SelectableTargetApp(
            "com.sample.maps",
            "Sample Maps",
            "com.sample.maps.Launcher",
            "maps-icon",
        )
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(launchableApps = listOf(reader, maps)),
            FocusSessionStateStore(),
        )

        coordinator.openTargetAppPicker()
        coordinator.setCatalogTargetAppSelected(reader.packageName, true)
        coordinator.setCatalogTargetAppSelected(maps.packageName, true)
        coordinator.setCatalogTargetAppSelected(reader.packageName, false)

        assertEquals(listOf(maps), coordinator.state().selectableTargetApps)
        assertEquals(setOf(maps.packageName), coordinator.state().selectedTargetPackages)
        assertTrue(coordinator.state().targetAppPickerOpen)
    }

    @Test
    fun openingCatalogDropsPreviouslySelectedPackagesThatAreNoLongerLaunchable() {
        val stillAvailable = SelectableTargetApp(
            "com.sample.reader",
            "Sample Reader",
            "com.sample.reader.Launcher",
            "reader-icon",
        )
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(launchableApps = listOf(stillAvailable)),
            FocusSessionStateStore(),
        )
        coordinator.addSelectedTargetApp(
            "com.instagram.android",
            "com.instagram.android.MainActivity",
        )
        assertEquals(setOf("com.instagram.android"), coordinator.state().selectedTargetPackages)

        coordinator.openTargetAppPicker()

        assertTrue(coordinator.state().targetAppPickerOpen)
        assertEquals(emptyList<SelectableTargetApp>(), coordinator.state().selectableTargetApps)
        assertTrue(coordinator.state().selectedTargetPackages.isEmpty())
        assertEquals(listOf(stillAvailable), coordinator.state().launchableTargetApps)
    }

    @Test
    fun catalogIdentityAndLabelsNeverEnterDiagnosticEvents() {
        val app = SelectableTargetApp(
            "org.private.userapp",
            "Private User App",
            "org.private.userapp.Launcher",
            "icon",
        )
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(launchableApps = listOf(app)),
            FocusSessionStateStore(),
        )

        coordinator.openTargetAppPicker()
        coordinator.setCatalogTargetAppSelected(app.packageName, true)

        val diagnostics = coordinator.diagnosticSnapshot().events.toString()
        assertFalse(diagnostics.contains(app.packageName))
        assertFalse(diagnostics.contains(app.displayName))
        assertFalse(diagnostics.contains(app.activityClassName))
    }

    @Test
    fun sessionReceivesOnlyAppsCheckedInTheInternalLauncherPicker() {
        val reader = SelectableTargetApp(
            "com.sample.reader",
            "Sample Reader",
            "com.sample.reader.Launcher",
            "reader-icon",
        )
        val maps = SelectableTargetApp(
            "com.sample.maps",
            "Sample Maps",
            "com.sample.maps.Launcher",
            "maps-icon",
        )
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(true, true),
            startOutcome = FocusSessionStartOutcome.Started,
            launchableApps = listOf(reader, maps),
        )
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore())

        coordinator.openTargetAppPicker()
        coordinator.setCatalogTargetAppSelected(maps.packageName, true)
        coordinator.closeTargetAppPicker()
        val outcome = coordinator.startFocusSession()

        assertEquals(FocusSessionStartOutcome.Started, outcome)
        assertEquals(listOf(maps), gateway.startedTargetApps)
    }

    @Test
    fun activeSessionPreventsOpeningOrChangingTheInAppCatalog() {
        val store = FocusSessionStateStore()
        val app = SelectableTargetApp(
            "com.sample.reader",
            "Sample Reader",
            "com.sample.reader.Launcher",
            "icon",
        )
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(launchableApps = listOf(app)),
            store,
        )
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)

        coordinator.openTargetAppPicker()

        assertFalse(coordinator.state().targetAppPickerOpen)
        assertTrue(coordinator.state().launchableTargetApps.isEmpty())
        assertTrue(coordinator.state().targetAppsMessage.contains("Hentikan sesi aktif"))
    }

    @Test
    fun refreshCapabilitiesUpdatesPresentationState() {
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(
                usageAccessGranted = true,
                overlayPermissionGranted = false,
            ),
        )
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore())

        coordinator.refreshSpecialAccess()

        assertTrue(coordinator.state().usageAccessGranted)
        assertFalse(coordinator.state().overlayPermissionGranted)
    }

    @Test
    fun addsOnlyTheAppExplicitlyReturnedByTheSystemPicker() {
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), FocusSessionStateStore())

        coordinator.addSelectedTargetApp("com.instagram.android", "com.instagram.android.MainActivity")

        assertEquals(
            listOf("com.instagram.android" to "Instagram"),
            coordinator.state().selectableTargetApps.map { it.packageName to it.displayName },
        )
        assertEquals(setOf("com.instagram.android"), coordinator.state().selectedTargetPackages)
    }

    @Test
    fun acceptsAnyPackageWhenPickerMetadataResolverReturnsItsLabelAndIcon() {
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(displayNameOverrides = mapOf("com.example.independent" to "Independent App")),
            FocusSessionStateStore(),
        )

        coordinator.addSelectedTargetApp(
            "com.example.independent",
            "com.example.independent.LauncherActivity",
        )

        val selected = coordinator.state().selectableTargetApps.single()
        assertEquals("Independent App", selected.displayName)
        assertEquals("com.example.independent.LauncherActivity", selected.activityClassName)
        assertTrue(selected.iconPngBase64.isNotBlank())
    }

    @Test
    fun userCanSetLocalDisplayNameWithoutChangingSelectedIdentity() {
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(metadataUnavailablePackages = setOf("org.example.selected")),
            FocusSessionStateStore(),
        )
        val packageName = "org.example.selected"
        val activityName = "org.example.selected.Launcher"

        coordinator.addSelectedTargetApp(packageName, activityName)
        coordinator.renameSelectedTargetApp(packageName, "  WhatsApp   Pribadi  ")

        val selected = coordinator.state().selectableTargetApps.single()
        assertEquals(packageName, selected.packageName)
        assertEquals(activityName, selected.activityClassName)
        assertEquals("WhatsApp Pribadi", selected.displayName)
        assertTrue(selected.customDisplayName)
        assertFalse(selected.metadataComplete)
        assertFalse(coordinator.diagnosticSnapshot().events.toString().contains("WhatsApp Pribadi"))
    }

    @Test
    fun blankLocalDisplayNameIsRejected() {
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), FocusSessionStateStore())
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")
        val previousName = coordinator.state().selectableTargetApps.single().displayName

        coordinator.renameSelectedTargetApp("com.whatsapp", "   ")

        assertEquals(previousName, coordinator.state().selectableTargetApps.single().displayName)
        assertTrue(coordinator.state().targetAppsMessage.contains("tidak boleh kosong"))
    }

    @Test
    fun localDisplayNameCannotChangeDuringAnActiveSession() {
        val store = FocusSessionStateStore()
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), store)
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")
        val previousName = coordinator.state().selectableTargetApps.single().displayName
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)

        coordinator.renameSelectedTargetApp("com.whatsapp", "Nama Baru")

        assertEquals(previousName, coordinator.state().selectableTargetApps.single().displayName)
        assertTrue(coordinator.state().targetAppsMessage.contains("Hentikan sesi aktif"))
    }

    @Test
    fun selectedApplicationsAreDeduplicatedByPackageName() {
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), FocusSessionStateStore())

        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.LauncherAliasActivity")

        assertEquals(1, coordinator.state().selectableTargetApps.size)
        assertEquals(setOf("com.whatsapp"), coordinator.state().selectedTargetPackages)
        assertTrue(coordinator.state().targetAppsMessage.contains("sudah ada"))
    }

    @Test
    fun metadataPipelineStagesAreRecordedWithoutAppIdentity() {
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(
                metadataComplete = false,
                metadataDiagnostics = listOf(
                    TargetAppMetadataDiagnostic("LAUNCHER_SERVICE", "AVAILABLE"),
                    TargetAppMetadataDiagnostic("LAUNCHER_RESOLVE", "NO_MATCH"),
                    TargetAppMetadataDiagnostic("LAUNCHER_LIST", "NO_EXACT_MATCH"),
                    TargetAppMetadataDiagnostic("PACKAGE_MANAGER_ACTIVITY", "NOT_FOUND"),
                    TargetAppMetadataDiagnostic("LAUNCHER_APPLICATION_INFO", "NO_LAUNCHER_ACTIVITY"),
                    TargetAppMetadataDiagnostic("LAUNCHER_GET_APP_INFO", "NO_RESULT"),
                    TargetAppMetadataDiagnostic("PACKAGE_MANAGER_APP_INFO", "NO_RESULT"),
                    TargetAppMetadataDiagnostic("APPLICATION_LABEL", "UNUSABLE"),
                    TargetAppMetadataDiagnostic("LAUNCHER_ACTIVITY_LABEL", "NO_LAUNCHER_ACTIVITY"),
                    TargetAppMetadataDiagnostic("PACKAGE_MANAGER_ACTIVITY_LABEL", "NO_ACTIVITY_INFO"),
                    TargetAppMetadataDiagnostic("LAUNCHER_BADGED_ICON", "NO_LAUNCHER_ACTIVITY"),
                    TargetAppMetadataDiagnostic("APPLICATION_ICON", "NO_APPLICATION_INFO"),
                    TargetAppMetadataDiagnostic("PACKAGE_MANAGER_ACTIVITY_ICON", "NO_ACTIVITY_INFO"),
                    TargetAppMetadataDiagnostic("ICON_ENCODING", "NO_DRAWABLE"),
                ),
            ),
            FocusSessionStateStore(),
        )

        coordinator.addSelectedTargetApp(
            "org.private.selection",
            "org.private.selection.Launcher",
        )

        val events = coordinator.diagnosticSnapshot().events
        val lookupEvent = events.single { it.code == "APP_METADATA_LOOKUP" }
        val presentationEvent = events.single { it.code == "APP_METADATA_PRESENTATION" }
        assertEquals("PARTIAL", lookupEvent.status)
        assertEquals("PARTIAL", presentationEvent.status)
        assertTrue(lookupEvent.detail.contains("L_RESOLVE=NO_MATCH"))
        assertTrue(lookupEvent.detail.contains("PM_ACTIVITY=NOT_FOUND"))
        assertTrue(presentationEvent.detail.contains("PNG_ENCODING=NO_DRAWABLE"))
        assertFalse(events.toString().contains("org.private.selection"))
        assertFalse(events.toString().contains("Nama aplikasi tidak tersedia"))
        assertFalse(events.toString().contains("WhatsApp"))
    }

    @Test
    fun metadataPipelineRejectsUntrustedDiagnosticTokens() {
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(
                metadataComplete = false,
                metadataDiagnostics = listOf(
                    TargetAppMetadataDiagnostic("PACKAGE_MANAGER_ACTIVITY", "NOT_FOUND"),
                    TargetAppMetadataDiagnostic("org.private.selection", "Private App Label"),
                ),
            ),
            FocusSessionStateStore(),
        )

        coordinator.addSelectedTargetApp(
            "org.private.selection",
            "org.private.selection.Launcher",
        )

        val events = coordinator.diagnosticSnapshot().events
        val lookupEvent = events.single { it.code == "APP_METADATA_LOOKUP" }
        assertTrue(lookupEvent.detail.contains("PM_ACTIVITY=NOT_FOUND"))
        assertFalse(events.toString().contains("org.private.selection"))
        assertFalse(events.toString().contains("Private App Label"))
    }

    @Test
    fun selectedComponentIsKeptWhenMetadataCannotBeResolved() {
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(metadataUnavailablePackages = setOf("com.private.unknown")),
            FocusSessionStateStore(),
        )

        coordinator.addSelectedTargetApp("com.private.unknown", "com.private.unknown.Launcher")

        val selected = coordinator.state().selectableTargetApps.single()
        assertEquals("com.private.unknown", selected.packageName)
        assertEquals("com.private.unknown.Launcher", selected.activityClassName)
        assertEquals("Nama aplikasi tidak tersedia", selected.displayName)
        assertTrue(selected.iconPngBase64.isBlank())
        assertFalse(selected.metadataComplete)
        assertEquals(setOf("com.private.unknown"), coordinator.state().selectedTargetPackages)
        assertTrue(coordinator.state().targetAppsMessage.contains("target tetap aktif"))
    }

    @Test
    fun resolverExceptionDoesNotDiscardTheComponentChosenByTheUser() {
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(resolutionFailurePackages = setOf("org.example.custom")),
            FocusSessionStateStore(),
        )

        coordinator.addSelectedTargetApp("org.example.custom", "org.example.custom.Start")

        val selected = coordinator.state().selectableTargetApps.single()
        assertEquals("org.example.custom", selected.packageName)
        assertEquals("org.example.custom.Start", selected.activityClassName)
        assertFalse(selected.metadataComplete)
        assertEquals(setOf("org.example.custom"), coordinator.state().selectedTargetPackages)
    }

    @Test
    fun mismatchedResolverActivityCannotReplaceTheComponentChosenByTheUser() {
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(activityClassOverrides = mapOf("org.sample.target" to "org.sample.target.OtherActivity")),
            FocusSessionStateStore(),
        )

        coordinator.addSelectedTargetApp("org.sample.target", "org.sample.target.ChosenActivity")

        val selected = coordinator.state().selectableTargetApps.single()
        assertEquals("org.sample.target", selected.packageName)
        assertEquals("org.sample.target.ChosenActivity", selected.activityClassName)
        assertEquals("Nama aplikasi tidak tersedia", selected.displayName)
        assertTrue(selected.iconPngBase64.isBlank())
        assertFalse(selected.metadataComplete)
    }

    @Test
    fun cannotStartSessionWhileASelectedTargetIsStillBeingResolved() {
        val queuedTasks = mutableListOf<Runnable>()
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(true, true),
            startOutcome = FocusSessionStartOutcome.Started,
        )
        val coordinator = FocusPrototypeCoordinator(
            gateway,
            FocusSessionStateStore(),
            Executor { command -> queuedTasks += command },
        )

        coordinator.addSelectedTargetApp("org.sample.pending", "org.sample.pending.Launcher")

        assertTrue(coordinator.state().targetAppsLoading)
        assertEquals(FocusSessionStartOutcome.TargetAppsLoading, coordinator.startFocusSession())
        assertFalse(gateway.startCalled)
        assertEquals(1, queuedTasks.size)
    }

    @Test
    fun targetOutsideAnyTestLabelFixtureIsAcceptedAsSelectedIdentity() {
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), FocusSessionStateStore())

        coordinator.addSelectedTargetApp("net.random.vendor.app", "net.random.vendor.app.Launcher")

        assertEquals(setOf("net.random.vendor.app"), coordinator.state().selectedTargetPackages)
        assertEquals("net.random.vendor.app.Launcher", coordinator.state().selectableTargetApps.single().activityClassName)
    }

    @Test
    fun partialMetadataDoesNotPreventProbeOrSessionEligibility() {
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(true, true),
            startOutcome = FocusSessionStartOutcome.Started,
            metadataUnavailablePackages = setOf("com.unknown.target"),
        )
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore())
        coordinator.refreshSpecialAccess()

        coordinator.addSelectedTargetApp("com.unknown.target", "com.unknown.target.Launcher")

        val selected = coordinator.state().selectableTargetApps.single()
        assertFalse(selected.metadataComplete)
        assertTrue(coordinator.state().canProbeForegroundEvent)
        assertTrue(coordinator.state().canStartFocusSession)
        assertEquals(FocusSessionStartOutcome.Started, coordinator.startFocusSession())
        assertEquals(false, gateway.startedTargetApps?.single()?.metadataComplete)
    }

    @Test
    fun probeAndSessionGatesExplainThatTargetSelectionIsRequired() {
        val state = FocusPrototypeUiState(usageAccessGranted = true, overlayPermissionGranted = true)

        assertFalse(state.canProbeForegroundEvent)
        assertFalse(state.canStartFocusSession)
        assertTrue(state.probeEligibilityMessage.contains("minimal satu aplikasi"))
        assertTrue(state.focusSessionEligibilityMessage.contains("minimal satu aplikasi"))
    }

    @Test
    fun selectedAppCanBeRemovedFromTheSession() {
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), FocusSessionStateStore())
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")
        coordinator.addSelectedTargetApp("com.instagram.android", "com.instagram.android.MainActivity")

        coordinator.setTargetAppSelected("com.whatsapp", false)

        assertEquals(
            listOf("com.instagram.android" to "Instagram"),
            coordinator.state().selectableTargetApps.map { it.packageName to it.displayName },
        )
        assertEquals(setOf("com.instagram.android"), coordinator.state().selectedTargetPackages)
    }

    @Test
    fun startRequiresAtLeastOneSelectedApp() {
        val gateway = FakeGateway()
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore())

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
        coordinator.addSelectedTargetApp("com.instagram.android", "com.instagram.android.MainActivity")
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")
        coordinator.setTargetAppSelected("com.whatsapp", false)

        val outcome = coordinator.startFocusSession()

        assertEquals(FocusSessionStartOutcome.Started, outcome)
        assertEquals(
            listOf("com.instagram.android" to "Instagram"),
            gateway.startedTargetApps?.map { it.packageName to it.displayName },
        )
        assertEquals(FocusSessionRuntimeStatus.STARTING, store.snapshot().sessionStatus)
    }

    @Test
    fun cannotStartSecondSessionWhileOneIsActive() {
        val gateway = FakeGateway()
        val store = FocusSessionStateStore()
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        val coordinator = FocusPrototypeCoordinator(gateway, store)

        val outcome = coordinator.startFocusSession()

        assertEquals(FocusSessionStartOutcome.SessionAlreadyActive, outcome)
        assertFalse(gateway.startCalled)
    }

    @Test
    fun addSelectedAppResolutionRunsOnWorker() {
        val queuedTasks = mutableListOf<Runnable>()
        val worker = Executor { command -> queuedTasks += command }
        val gateway = FakeGateway()
        val coordinator = FocusPrototypeCoordinator(
            gateway = gateway,
            sessionStateStore = FocusSessionStateStore(),
            worker = worker,
        )

        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")

        assertTrue(coordinator.state().targetAppsLoading)
        assertTrue(coordinator.state().selectableTargetApps.isEmpty())
        assertFalse(gateway.resolveCalled)
        queuedTasks.single().run()
        assertTrue(gateway.resolveCalled)
        assertEquals(setOf("com.whatsapp"), coordinator.state().selectedTargetPackages)
    }

    @Test
    fun pickerCancellationKeepsExistingSelections() {
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), FocusSessionStateStore())
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")

        coordinator.targetAppPickerCancelled()

        assertEquals(setOf("com.whatsapp"), coordinator.state().selectedTargetPackages)
        assertTrue(coordinator.state().targetAppsMessage.contains("dibatalkan"))
    }

    @Test
    fun unavailableSystemPickerDoesNotClearExistingSelections() {
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), FocusSessionStateStore())
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")

        coordinator.targetAppPickerUnavailable()

        assertEquals(setOf("com.whatsapp"), coordinator.state().selectedTargetPackages)
        assertTrue(coordinator.state().targetAppsMessage.contains("tidak akan memindai"))
    }

    @Test
    fun cannotAddOrRemoveAppsDuringAnActiveSession() {
        val store = FocusSessionStateStore()
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), store)
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)

        coordinator.setTargetAppSelected("com.whatsapp", false)
        assertEquals(setOf("com.whatsapp"), coordinator.state().selectedTargetPackages)
        coordinator.addSelectedTargetApp("com.instagram.android", "com.instagram.android.MainActivity")

        assertEquals(setOf("com.whatsapp"), coordinator.state().selectedTargetPackages)
        assertTrue(coordinator.state().targetAppsMessage.contains("Hentikan sesi aktif"))
    }

    @Test
    fun foregroundProbeResultIsMappedToPresentationMessage() {
        val gateway = FakeGateway(
            capabilities = FocusPrototypeCapabilities(true, true),
            foregroundObservation = ForegroundAppObservation("com.whatsapp", 7),
        )
        val coordinator = FocusPrototypeCoordinator(gateway, FocusSessionStateStore())
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")
        coordinator.refreshSpecialAccess()

        coordinator.probeForegroundEvent()

        assertTrue(coordinator.state().focusProbeMessage.contains("WhatsApp"))
        assertFalse(coordinator.state().focusProbeMessage.contains("com.whatsapp"))
        assertTrue(coordinator.state().focusProbeMessage.contains("7 detik"))
        assertEquals("EVENT_FOUND", coordinator.state().foregroundProbeOutcome)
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
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")
        queuedTasks.removeAt(0).run()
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
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(capabilities = FocusPrototypeCapabilities(false, true)),
            FocusSessionStateStore(),
        )

        coordinator.probeForegroundEvent()

        assertEquals(
            "Aktifkan Usage Access terlebih dahulu.",
            coordinator.state().focusProbeMessage,
        )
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
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(startOutcome = FocusSessionStartOutcome.Started),
            store,
        )
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")

        coordinator.startFocusSession()

        assertEquals(FocusSessionRuntimeStatus.STARTING, store.snapshot().sessionStatus)
        coordinator.stopFocusSession()
        assertTrue(coordinator.state().focusSessionMessage.contains("Perintah berhenti"))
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
    fun diagnosticSnapshotIncludesEventsAndAggregateCountOnly() {
        val coordinator = FocusPrototypeCoordinator(FakeGateway(), FocusSessionStateStore())
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")

        val snapshot = coordinator.diagnosticSnapshot()

        assertEquals(1, snapshot.selectedAppCount)
        assertEquals("APP_ADDED", snapshot.pickerOutcome)
        assertTrue(snapshot.events.any { it.code == "APP_SELECTION" && it.status == "ADDED" })
        assertFalse(snapshot.events.toString().contains("com.whatsapp"))
        assertFalse(snapshot.events.toString().contains("WhatsApp"))
    }

    @Test
    fun diagnosticEventLogDoesNotStoreForegroundAppIdentity() {
        val coordinator = FocusPrototypeCoordinator(
            FakeGateway(
                capabilities = FocusPrototypeCapabilities(true, true),
                foregroundObservation = ForegroundAppObservation("com.whatsapp", 7),
            ),
            FocusSessionStateStore(),
        )
        coordinator.addSelectedTargetApp("com.whatsapp", "com.whatsapp.HomeActivity")
        coordinator.refreshSpecialAccess()
        coordinator.probeForegroundEvent()

        val snapshot = coordinator.diagnosticSnapshot()
        assertEquals("EVENT_FOUND", snapshot.foregroundProbeOutcome)
        assertEquals("UNDER_10_SECONDS", snapshot.foregroundEventAgeBucket)
        assertFalse(snapshot.events.toString().contains("com.whatsapp"))
    }


    @Test
    fun persistedDurationIsLoadedBeforeThePreferenceBecomesReady() {
        val queuedTasks = mutableListOf<Runnable>()
        val preferences = FakeAccessDurationPreferences(savedMinutes = 30)
        val store = FocusSessionStateStore()
        val coordinator = FocusPrototypeCoordinator(
            gateway = FakeGateway(),
            sessionStateStore = store,
            worker = Executor { command -> queuedTasks += command },
            accessDurationPreferences = preferences,
        )

        assertFalse(coordinator.state().accessDurationPreferenceReady)
        assertEquals(15, store.snapshot().accessDurationMinutes)
        assertEquals(1, queuedTasks.size)

        queuedTasks.single().run()

        assertTrue(coordinator.state().accessDurationPreferenceReady)
        assertEquals(30, store.snapshot().accessDurationMinutes)
        assertEquals(30, coordinator.state().accessDurationMinutes)
    }

    @Test
    fun durationPreferenceIsPersistedBeforeRuntimeStateChanges() {
        val queuedTasks = mutableListOf<Runnable>()
        val preferences = FakeAccessDurationPreferences(savedMinutes = 15)
        val store = FocusSessionStateStore()
        val coordinator = FocusPrototypeCoordinator(
            gateway = FakeGateway(),
            sessionStateStore = store,
            worker = Executor { command -> queuedTasks += command },
            accessDurationPreferences = preferences,
        )
        queuedTasks.removeAt(0).run()

        coordinator.setAccessDurationMinutes(10)

        assertEquals(15, store.snapshot().accessDurationMinutes)
        assertTrue(coordinator.state().accessDurationPreferenceSaving)
        assertEquals(1, queuedTasks.size)
        queuedTasks.removeAt(0).run()

        assertEquals(10, preferences.savedMinutes)
        assertEquals(10, store.snapshot().accessDurationMinutes)
        assertEquals(10, store.snapshot().configuredAccessDurationMinutes)
        assertFalse(coordinator.state().accessDurationPreferenceSaving)
    }

    @Test
    fun failedDurationSaveLeavesPreviousRuntimePreferenceUntouched() {
        val queuedTasks = mutableListOf<Runnable>()
        val preferences = FakeAccessDurationPreferences(savedMinutes = 15, failSave = true)
        val store = FocusSessionStateStore()
        val coordinator = FocusPrototypeCoordinator(
            gateway = FakeGateway(),
            sessionStateStore = store,
            worker = Executor { command -> queuedTasks += command },
            accessDurationPreferences = preferences,
        )
        queuedTasks.removeAt(0).run()

        coordinator.setAccessDurationMinutes(30)
        queuedTasks.removeAt(0).run()

        assertEquals(15, store.snapshot().accessDurationMinutes)
        assertEquals(15, store.snapshot().configuredAccessDurationMinutes)
        assertEquals(15, preferences.savedMinutes)
        assertFalse(coordinator.state().accessDurationPreferenceSaving)
        assertTrue(coordinator.state().accessTimerMessage.contains("gagal disimpan"))
    }

    @Test
    fun preferenceReadFailureKeepsThePreferenceNotReady() {
        val queuedTasks = mutableListOf<Runnable>()
        val preferences = FakeAccessDurationPreferences(failLoad = true)
        val coordinator = FocusPrototypeCoordinator(
            gateway = FakeGateway(),
            sessionStateStore = FocusSessionStateStore(),
            worker = Executor { command -> queuedTasks += command },
            accessDurationPreferences = preferences,
        )

        queuedTasks.single().run()

        assertFalse(coordinator.state().accessDurationPreferenceReady)
        assertFalse(coordinator.state().canChangeAccessDuration)
        assertTrue(coordinator.state().accessTimerMessage.contains("gagal dibaca"))
    }

    private class FakeAccessDurationPreferences(
        var savedMinutes: Int = 15,
        private val failLoad: Boolean = false,
        private val failSave: Boolean = false,
    ) : FocusAccessDurationPreferences {
        override fun loadAccessDurationMinutes(): Int {
            check(!failLoad)
            return savedMinutes
        }

        override fun saveAccessDurationMinutes(minutes: Int) {
            check(!failSave)
            savedMinutes = minutes
        }
    }

    private class FakeGateway(
        private val capabilities: FocusPrototypeCapabilities =
            FocusPrototypeCapabilities(false, false),
        private val foregroundObservation: ForegroundAppObservation? = null,
        private val startOutcome: FocusSessionStartOutcome =
            FocusSessionStartOutcome.UsageAccessRequired,
        private val displayNameOverrides: Map<String, String> = mapOf(
            "com.whatsapp" to "WhatsApp",
            "com.shopee.id" to "Shopee",
            "com.instagram.android" to "Instagram",
        ),
        private val metadataUnavailablePackages: Set<String> = emptySet(),
        private val resolutionFailurePackages: Set<String> = emptySet(),
        private val activityClassOverrides: Map<String, String> = emptyMap(),
        private val metadataComplete: Boolean = true,
        private val metadataDiagnostics: List<TargetAppMetadataDiagnostic> = emptyList(),
        private val launchableApps: List<SelectableTargetApp> = emptyList(),
    ) : FocusPrototypeGateway {
        var resolveCalled = false
        var foregroundProbeCalled = false
        var exportCalled = false
        var stopCalled = false
        var startCalled = false
        var startedTargetApps: List<SelectableTargetApp>? = null

        override fun readCapabilities(): FocusPrototypeCapabilities = capabilities

        override fun launchableTargetApps(): List<SelectableTargetApp> = launchableApps

        override fun resolveSelectedTargetApp(
            packageName: String,
            activityClassName: String,
        ): SelectableTargetApp? {
            resolveCalled = true
            if (packageName in resolutionFailurePackages) {
                error("Synthetic metadata resolver failure")
            }
            if (packageName in metadataUnavailablePackages) return null

            return SelectableTargetApp(
                packageName = packageName,
                displayName = displayNameOverrides[packageName] ?: "Aplikasi uji",
                activityClassName = activityClassOverrides[packageName] ?: activityClassName,
                iconPngBase64 = if (metadataComplete) "unit-test-icon-png" else "",
                metadataComplete = metadataComplete,
                metadataDiagnostics = metadataDiagnostics,
            )
        }

        override fun latestForegroundApp(targetPackages: Set<String>): ForegroundAppObservation? {
            foregroundProbeCalled = true
            return foregroundObservation?.takeIf { it.packageName in targetPackages }
        }

        override fun startFocusSession(
            selectedTargetApps: List<SelectableTargetApp>,
        ): FocusSessionStartOutcome {
            startCalled = true
            startedTargetApps = selectedTargetApps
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
            snapshot: FocusDiagnosticSnapshot,
        ): Result<Unit> {
            exportCalled = true
            return Result.success(Unit)
        }
    }
}
