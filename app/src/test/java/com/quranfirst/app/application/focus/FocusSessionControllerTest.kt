package com.quranfirst.app.application.focus

import com.quranfirst.app.domain.focus.FocusPhase
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusSessionControllerTest {
    @Test
    fun runtimeFailurePublishesLimitedStateToTheSharedStore() {
        val stateStore = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", stateStore)
        controller.start(setOf("com.whatsapp"))

        controller.markRuntimeLimited()

        assertEquals(FocusSessionRuntimeStatus.LIMITED, stateStore.snapshot().sessionStatus)
    }

    @Test
    fun targetForegroundRequestsOverlay() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))

        val result = controller.observeForegroundPackage("com.whatsapp")

        assertEquals(FocusPhase.GATE_REQUIRED, result.snapshot.phase)
        assertEquals(FocusOverlayCommand.Show("com.whatsapp"), result.overlayCommand)
    }

    @Test
    fun anotherTargetUpdatesOverlayTarget() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp", "com.shopee.id"))
        controller.observeForegroundPackage("com.whatsapp")

        val result = controller.observeForegroundPackage("com.shopee.id")

        assertEquals(FocusOverlayCommand.Show("com.shopee.id"), result.overlayCommand)
    }

    @Test
    fun unrelatedAppAfterTargetRequestsOverlayRemoval() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))
        controller.observeForegroundPackage("com.whatsapp")

        val result = controller.observeForegroundPackage("com.android.launcher")

        assertEquals(FocusPhase.FOCUSING, result.snapshot.phase)
        assertEquals(FocusOverlayCommand.Hide, result.overlayCommand)
    }

    @Test
    fun QuranFirstForegroundAfterTargetRequestsOverlayRemoval() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))
        controller.observeForegroundPackage("com.whatsapp")

        val result = controller.observeForegroundPackage("com.quranfirst.app")

        assertEquals(FocusPhase.FOCUSING, result.snapshot.phase)
        assertEquals(FocusOverlayCommand.Hide, result.overlayCommand)
    }

    @Test
    fun repeatedTargetEventDoesNotDuplicateOverlayCommand() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))
        controller.observeForegroundPackage("com.whatsapp")

        val result = controller.observeForegroundPackage("com.whatsapp")

        assertEquals(FocusOverlayCommand.None, result.overlayCommand)
    }
    @Test
    fun unselectedAppDoesNotRequestOverlay() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))

        val result = controller.observeForegroundPackage("com.shopee.id")

        assertEquals(FocusPhase.FOCUSING, result.snapshot.phase)
        assertEquals(FocusOverlayCommand.None, result.overlayCommand)
    }

}
