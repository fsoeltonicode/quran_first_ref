package com.quranfirst.app.application.entry

import kotlinx.coroutines.flow.Flow

/**
 * Application-facing contract for first-run completion state.
 * The presentation layer observes and requests completion without depending
 * directly on DataStore or another persistence implementation.
 */
interface OnboardingCompletionRepository {
    val onboardingComplete: Flow<Boolean>

    suspend fun markOnboardingComplete()
}
