package com.quranfirst.app.diagnostics

/**
 * Subjective user feedback about one completed recitation session.
 * This is evaluation metadata, not a ground-truth Quran correctness label.
 */
enum class TilawaSessionFeedback {
    ACCURATE,
    PARTIALLY_ACCURATE,
    INACCURATE,
    UNABLE_TO_ASSESS,
    TECHNICAL_ISSUE,
}
