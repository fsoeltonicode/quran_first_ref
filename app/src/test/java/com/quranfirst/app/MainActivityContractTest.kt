package com.quranfirst.app

import org.junit.Assert.assertEquals
import org.junit.Test

class MainActivityContractTest {
    @Test
    fun buildConfigPublishesTheConfiguredApplicationIdentity() {
        assertEquals("com.quranfirst.app", BuildConfig.APPLICATION_ID)
        assertEquals("0.1.0", BuildConfig.VERSION_NAME)
    }
}
