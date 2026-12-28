package com.quranfirst.app.platform.android

import android.app.Application
import com.quranfirst.app.application.focus.FocusPrototypeCoordinator
import com.quranfirst.app.application.focus.FocusSessionController
import com.quranfirst.app.application.focus.FocusSessionStateStore
import com.quranfirst.app.platform.android.focus.AndroidFocusPrototypeGateway

/**
 * Explicit application composition root for the single-module prototype.
 * Dependencies are constructed once and passed to consumers; this is not a
 * global mutable Service state holder or a general-purpose service locator.
 */
class QuranFirstApplication : Application() {
    lateinit var focusSessionController: FocusSessionController
        private set

    lateinit var focusSessionStateStore: FocusSessionStateStore
        private set

    lateinit var focusPrototypeCoordinator: FocusPrototypeCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        focusSessionController = FocusSessionController(packageName)
        focusSessionStateStore = FocusSessionStateStore()
        val gateway = AndroidFocusPrototypeGateway(this, focusSessionStateStore)
        focusPrototypeCoordinator = FocusPrototypeCoordinator(gateway, focusSessionStateStore)
    }
}
