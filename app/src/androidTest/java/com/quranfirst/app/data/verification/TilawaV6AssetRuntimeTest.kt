package com.quranfirst.app.data.verification

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.net.URI
import java.security.MessageDigest
import androidx.test.platform.app.InstrumentationRegistry
import com.quranfirst.app.domain.verification.AssessmentOutcome
import com.quranfirst.app.domain.verification.AudioChunk
import com.quranfirst.app.domain.verification.AyahCoordinate
import com.quranfirst.app.domain.verification.QuranActivityType
import com.quranfirst.app.domain.verification.QuranPassageReference
import com.quranfirst.app.domain.verification.RecitationTradition
import com.quranfirst.app.domain.verification.VerificationEvent
import com.quranfirst.app.domain.verification.VerificationRequest
import com.quranfirst.app.data.quran.QuranCorpusRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
    fun preparedAssetsAreReusedAndCorruptCopiesAreRepaired() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val assets = TilawaLocalAssetBundle(context)
        val assetBase = assets.prepare()
        val modelFile = File(URI(assetBase).path, "models/tilawa-v6-lite-int8/2/model.onnx")
        assertEquals(25_730_001L, modelFile.length())

        val preservedTimestamp = 1_650_000_000_000L
        assertTrue("Could not set the test timestamp.", modelFile.setLastModified(preservedTimestamp))
        assets.prepare()
        assertEquals(
            "A valid local model should be verified and reused, not recopied.",
            preservedTimestamp,
            modelFile.lastModified(),
        )

        modelFile.writeBytes(byteArrayOf(1, 2, 3))
        assets.prepare()
        assertEquals(25_730_001L, modelFile.length())
        val digest = MessageDigest.getInstance("SHA-256")
        modelFile.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actualSha = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        assertEquals(TilawaLocalAssetBundle.MODEL_SHA256, actualSha)
    }

    @Test
    fun pinnedReferenceMapsEveryAyahInTheBundledQuranCorpus() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val assets = TilawaLocalAssetBundle(context)
        val corpus = QuranCorpusRepository(context.assets)

        val mappedAyahCount = withContext(Dispatchers.IO) {
            var count = 0
            for (surah in 1..114) {
                val chapter = corpus.loadChapter(surah)
                chapter.verses.forEach { verse ->
                    assertTrue(
                        "Missing Tilawa reference for Surah $surah, Ayah ${verse.number}.",
                        assets.referenceWordCount(surah, verse.number) > 0,
                    )
                    count += 1
                }
            }
            count
        }

        assertEquals(6_236, mappedAyahCount)
    }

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
                editionId = "tanzil-uthmani-tilawa-ref-v6-45",
                editionVersion = "ref-v6-45",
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

            assertEquals(AssessmentOutcome.UNCERTAIN, assessment.outcome)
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
