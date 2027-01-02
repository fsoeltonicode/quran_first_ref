package com.quranfirst.app.application.entry

import kotlinx.coroutines.flow.Flow

/**
 * Application use case boundary for first-run entry state.
 * Persistence details stay behind OnboardingCompletionRepository.
 */
class OnboardingEntryCoordinator(
    private val repository: OnboardingCompletionRepository,
) {
    val onboardingComplete: Flow<Boolean> = repository.onboardingComplete

    suspend fun completeOnboarding() {
        repository.markOnboardingComplete()
    }
}
