package com.quranfirst.app.data.verification

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.quranfirst.app.domain.verification.AssessmentOutcome
import com.quranfirst.app.domain.verification.AudioChunk
import com.quranfirst.app.domain.verification.AyahCoordinate
import com.quranfirst.app.domain.verification.QuranActivityType
import com.quranfirst.app.domain.verification.QuranPassageReference
import com.quranfirst.app.domain.verification.RecitationTradition
import com.quranfirst.app.domain.verification.VerificationEvent
import com.quranfirst.app.domain.verification.VerificationRequest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs only in the opt-in DEBUG emulator job with the pinned ONNX assets
 * packaged locally. Silence must never be promoted to a positive match.
 */
@RunWith(AndroidJUnit4::class)
class TilawaV6AssetRuntimeTest {

    @Test
    fun pinnedOnnxModelsLoadAndSilenceStaysUncertain() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val assets = TilawaLocalAssetBundle(context)

        assertEquals(4, assets.referenceWordCount(1, 1))
        assertEquals("بِسْمِ", assets.referenceWords(1, 1).first())

        val request = VerificationRequest(
            activityId = "instrumentation-silence",
            activityType = QuranActivityType.TILAWAH,
            passage = QuranPassageReference(
                editionId = "quran-kemenag-msi",
                editionVersion = "sha256-01788dff3f4eeae066238f54a2f5ad111a088dd526fdd49fdbb780570c5d10c1",
                recitationTradition = RecitationTradition.HAFS_AN_ASIM,
                start = AyahCoordinate(1, 1),
                endInclusive = AyahCoordinate(1, 1),
                canonicalOrderStart = 1,
                canonicalOrderEndInclusive = 1,
                referenceChecksumSha256 = TilawaLocalAssetBundle.REFERENCE_SHA256,
                expectedWordCount = 4,
            ),
        )
        val verifier = TilawaLocalRecitationVerifier(context)
        try {
            val events = verifier.evaluate(
                request,
                flowOf(
                    AudioChunk(
                        sequenceNumber = 0,
                        offsetMs = 0,
                        samples = FloatArray(32_000) { 0.0f },
                    ),
                ),
            ).toList()
            val assessment = events.filterIsInstance<VerificationEvent.TerminalAssessment>()
                .single().assessment

            assertNotEquals(AssessmentOutcome.MATCHED, assessment.outcome)
            assertEquals("tilawa-v6-lite-int8", assessment.model.modelId)
            assertEquals("2", assessment.model.modelVersion)
            assertEquals(TilawaLocalAssetBundle.MODEL_SHA256, assessment.model.assetChecksumSha256)
            assertEquals("3.1.0", assessment.model.runtimeVersion)
            assertTrue(assessment.coverage.matchedAyahs.isEmpty())
        } finally {
            verifier.dispose()
        }
    }
}
