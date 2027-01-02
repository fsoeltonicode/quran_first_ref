package com.quranfirst.app.application.focus

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusAccessDurationCoordinatorTest {
    @Test
    fun restoresPreviouslySavedDurationIntoRuntime() = runBlocking {
        val repository = FakeRepository(45)
        var applied: Int? = null
        val coordinator = FocusAccessDurationCoordinator(
            repository = repository,
            canChangeDuration = { true },
            applyRuntimeDuration = { applied = it; true },
        )

        assertTrue(coordinator.restoreStoredDuration())
        assertEquals(45, applied)
    }

    @Test
    fun doesNotRewriteRuntimeDurationWhenAnExistingSessionIsActive() = runBlocking {
        val repository = FakeRepository(45)
        var applyCalled = false
        val coordinator = FocusAccessDurationCoordinator(
            repository = repository,
            canChangeDuration = { false },
            applyRuntimeDuration = { applyCalled = true; true },
        )

        assertTrue(coordinator.restoreStoredDuration())
        assertFalse(applyCalled)
        assertEquals(45, repository.value.value)
    }

    @Test
    fun persistsSelectionAndAppliesItToRuntime() = runBlocking {
        val repository = FakeRepository(15)
        var applied: Int? = null
        val coordinator = FocusAccessDurationCoordinator(
            repository = repository,
            canChangeDuration = { true },
            applyRuntimeDuration = { applied = it; true },
        )

        assertTrue(coordinator.setAccessDurationMinutes(60))
        assertEquals(60, repository.value.value)
        assertEquals(60, applied)
    }

    @Test
    fun refusesToPersistWhenFocusSessionCannotChangeDuration() = runBlocking {
        val repository = FakeRepository(15)
        var applyCalled = false
        val coordinator = FocusAccessDurationCoordinator(
            repository = repository,
            canChangeDuration = { false },
            applyRuntimeDuration = { applyCalled = true; true },
        )

        assertFalse(coordinator.setAccessDurationMinutes(30))
        assertEquals(15, repository.value.value)
        assertFalse(applyCalled)
    }

    @Test
    fun restoresPreviousPreferenceWhenRuntimeRejectsTheChange() = runBlocking {
        val repository = FakeRepository(15)
        val coordinator = FocusAccessDurationCoordinator(
            repository = repository,
            canChangeDuration = { true },
            applyRuntimeDuration = { false },
        )

        assertFalse(coordinator.setAccessDurationMinutes(45))
        assertEquals(15, repository.value.value)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedDuration() {
        runBlocking {
            val coordinator = FocusAccessDurationCoordinator(
                repository = FakeRepository(15),
                canChangeDuration = { true },
                applyRuntimeDuration = { true },
            )
            coordinator.setAccessDurationMinutes(10)
        }
    }

    private class FakeRepository(initialMinutes: Int) : FocusAccessDurationRepository {
        val value = MutableStateFlow(initialMinutes)
        override val accessDurationMinutes: Flow<Int> = value

        override suspend fun setAccessDurationMinutes(minutes: Int) {
            value.value = minutes
        }
    }
}
