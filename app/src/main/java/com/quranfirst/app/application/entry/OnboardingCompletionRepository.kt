package com.quranfirst.app.application.entry

import kotlinx.coroutines.flow.Flow

/**
 * Application-facing contract for first-run completion and activity setup.
 * Persistence details stay behind this boundary.
 */
interface OnboardingCompletionRepository {
    val onboardingComplete: Flow<Boolean>
    val activityPlan: Flow<OnboardingActivityPlan>

    suspend fun markOnboardingComplete(activityPlan: OnboardingActivityPlan)
}
