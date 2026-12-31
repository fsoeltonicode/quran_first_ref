package com.quranfirst.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import com.quranfirst.app.application.focus.FocusAccessDurationPreferences

private val Context.quranFirstPreferences by preferencesDataStore(
    name = "quran_first_preferences",
)

/**
 * DataStore contains only non-sensitive preferences. Active Focus session
 * records and selected package identifiers belong in encrypted Room.
 */
class FocusPreferencesStore(context: Context) : FocusAccessDurationPreferences {
    private val dataStore = context.applicationContext.quranFirstPreferences
    private val accessDurationKey = intPreferencesKey("focus_access_duration_minutes")
    private val handledUserStopExitTimestampKey = longPreferencesKey("handled_user_stop_exit_timestamp")
    private val recoverySuppressedKey = booleanPreferencesKey("focus_recovery_suppressed")

    val accessDurationMinutes: Flow<Int> = dataStore.data.map { preferences ->
        preferences[accessDurationKey]
            ?.takeIf { it in SUPPORTED_DURATIONS }
            ?: DEFAULT_DURATION_MINUTES
    }

    val handledUserStopExitTimestamp: Flow<Long> = dataStore.data.map { preferences ->
        preferences[handledUserStopExitTimestampKey] ?: 0L
    }

    val recoverySuppressed: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[recoverySuppressedKey] ?: false
    }

    suspend fun setRecoverySuppressed(suppressed: Boolean) {
        dataStore.edit { preferences ->
            preferences[recoverySuppressedKey] = suppressed
        }
    }

    suspend fun markUserStopExitHandled(timestampMillis: Long) {
        require(timestampMillis >= 0L)
        dataStore.edit { preferences ->
            preferences[handledUserStopExitTimestampKey] = timestampMillis
        }
    }

    suspend fun setAccessDurationMinutes(minutes: Int) {
        require(minutes in SUPPORTED_DURATIONS) { "Durasi akses tidak didukung." }
        dataStore.edit { preferences ->
            preferences[accessDurationKey] = minutes
        }
    }

    override fun loadAccessDurationMinutes(): Int =
        runBlocking { accessDurationMinutes.first() }

    override fun saveAccessDurationMinutes(minutes: Int) {
        runBlocking { setAccessDurationMinutes(minutes) }
    }

    companion object {
        const val DEFAULT_DURATION_MINUTES = 15
        private val SUPPORTED_DURATIONS = setOf(5, 10, 15, 30)
    }
}
