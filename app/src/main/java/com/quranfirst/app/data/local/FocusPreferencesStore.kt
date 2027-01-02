package com.quranfirst.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import com.quranfirst.app.application.entry.OnboardingCompletionRepository
import com.quranfirst.app.application.focus.FocusAccessDurationRepository
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.quranFirstPreferences by preferencesDataStore(
    name = "quran_first_preferences",
)

/**
 * DataStore contains only non-sensitive preferences. Active Focus session
 * records and selected package identifiers belong in encrypted Room.
 */
class FocusPreferencesStore(context: Context) :
    OnboardingCompletionRepository,
    FocusAccessDurationRepository {
    private val dataStore = context.applicationContext.quranFirstPreferences
    private val accessDurationKey = intPreferencesKey("focus_access_duration_minutes")
    private val onboardingCompleteKey = booleanPreferencesKey("onboarding_complete")

    override val onboardingComplete: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[onboardingCompleteKey] ?: false
    }

    override suspend fun markOnboardingComplete() {
        dataStore.edit { preferences -> preferences[onboardingCompleteKey] = true }
    }

    override val accessDurationMinutes: Flow<Int> = dataStore.data.map { preferences ->
        preferences[accessDurationKey]
            ?.takeIf { it in SUPPORTED_DURATIONS }
            ?: DEFAULT_DURATION_MINUTES
    }

    override suspend fun setAccessDurationMinutes(minutes: Int) {
        require(minutes in SUPPORTED_DURATIONS) { "Durasi akses tidak didukung." }
        dataStore.edit { preferences ->
            preferences[accessDurationKey] = minutes
        }
    }

    companion object {
        const val DEFAULT_DURATION_MINUTES = 15
        private val SUPPORTED_DURATIONS = setOf(5, 15, 30, 45, 60)
    }
}
