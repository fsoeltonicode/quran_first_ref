package com.quranfirst.app.application.entry

/**
 * User-selected Quran activity configuration captured by the first-run wizard.
 * Hafalan may be configured here even while its execution experience is still
 * under development; the UI must communicate that limitation clearly.
 */
data class OnboardingActivityPlan(
    val activityType: String = TILAWAH,
    val surahNumber: Int = 1,
    val startingAyah: Int = 1,
    val ayahCount: Int = 1,
) {
    companion object {
        const val TILAWAH = "TILAWAH"
        const val HAFALAN = "HAFALAN"
    }
}
