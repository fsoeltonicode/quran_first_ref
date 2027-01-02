package com.quranfirst.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.quranfirst.app.application.entry.OnboardingActivityPlan
import com.quranfirst.app.application.entry.OnboardingCompletionRepository
import com.quranfirst.app.application.focus.FocusAccessDurationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.quranFirstPreferences by preferencesDataStore(
    name = "quran_first_preferences",
)

/**
 * DataStore contains non-sensitive user preferences. Active Focus session
 * records and selected package identifiers belong in encrypted Room.
 */
class FocusPreferencesStore(context: Context) :
    OnboardingCompletionRepository,
    FocusAccessDurationRepository {
    private val dataStore = context.applicationContext.quranFirstPreferences
    private val accessDurationKey = intPreferencesKey("focus_access_duration_minutes")
    private val onboardingCompleteKey = booleanPreferencesKey("onboarding_complete")
    private val activityTypeKey = stringPreferencesKey("onboarding_activity_type")
    private val surahNumberKey = intPreferencesKey("onboarding_surah_number")
    private val startingAyahKey = intPreferencesKey("onboarding_starting_ayah")
    private val ayahCountKey = intPreferencesKey("onboarding_ayah_count")

    override val onboardingComplete: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[onboardingCompleteKey] ?: false
    }

    override val activityPlan: Flow<OnboardingActivityPlan> = dataStore.data.map { preferences ->
        OnboardingActivityPlan(
            activityType = preferences[activityTypeKey]
                ?.takeIf { it == OnboardingActivityPlan.TILAWAH || it == OnboardingActivityPlan.HAFALAN }
                ?: OnboardingActivityPlan.TILAWAH,
            surahNumber = (preferences[surahNumberKey] ?: 1).coerceIn(1, 114),
            startingAyah = (preferences[startingAyahKey] ?: 1).coerceAtLeast(1),
            ayahCount = (preferences[ayahCountKey] ?: 1).coerceAtLeast(1),
        )
    }

    override suspend fun markOnboardingComplete(activityPlan: OnboardingActivityPlan) {
        require(activityPlan.activityType == OnboardingActivityPlan.TILAWAH ||
            activityPlan.activityType == OnboardingActivityPlan.HAFALAN) {
            "Jenis aktivitas Quran tidak dikenal."
        }
        require(activityPlan.surahNumber in 1..114) { "Nomor surah tidak valid." }
        require(activityPlan.startingAyah >= 1) { "Ayat awal tidak valid." }
        require(activityPlan.ayahCount >= 1) { "Jumlah ayat tidak valid." }
        dataStore.edit { preferences ->
            preferences[activityTypeKey] = activityPlan.activityType
            preferences[surahNumberKey] = activityPlan.surahNumber
            preferences[startingAyahKey] = activityPlan.startingAyah
            preferences[ayahCountKey] = activityPlan.ayahCount
            preferences[onboardingCompleteKey] = true
        }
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
