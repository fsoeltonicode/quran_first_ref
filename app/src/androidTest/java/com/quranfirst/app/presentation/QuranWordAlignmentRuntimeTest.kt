package com.quranfirst.app.presentation

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.quranfirst.app.data.quran.QuranCorpusRepository
import com.quranfirst.app.data.verification.TilawaLocalAssetBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Validates word-to-display mapping against every bundled MSI ayah and the
 * exact pinned reference used by the Tilawa SDK.
 */
@RunWith(AndroidJUnit4::class)
class QuranWordAlignmentRuntimeTest {
    @Test
    fun mapsAtLeastNinetyEightPercentOfReferenceWordsAcrossTheBundledCorpus() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val corpus = QuranCorpusRepository(context.assets)
        val tilawaAssets = TilawaLocalAssetBundle(context)

        val result = withContext(Dispatchers.IO) {
            var ayahCount = 0
            var usableAyahCount = 0
            var mappedWordCount = 0
            var totalWordCount = 0

            for (surah in 1..114) {
                corpus.loadChapter(surah).verses.forEach { verse ->
                    val referenceWords = tilawaAssets.referenceWords(surah, verse.number)
                    val alignment = QuranWordAligner.align(verse.arabicText, referenceWords)
                    ayahCount += 1
                    totalWordCount += referenceWords.size
                    if (alignment.isUsable) usableAyahCount += 1

                    alignment.wordRanges.forEach { range ->
                        if (range != null) {
                            assertTrue(range.start >= 0)
                            assertTrue(range.endExclusive <= verse.arabicText.length)
                            assertTrue(range.endExclusive > range.start)
                            mappedWordCount += 1
                        }
                    }

                    val mappedRanges = alignment.wordRanges.filterNotNull()
                    mappedRanges.zipWithNext().forEach { (left, right) ->
                        assertTrue(
                            "Overlapping MSI ranges at Surah $surah, Ayah ${verse.number}.",
                            left.endExclusive <= right.start,
                        )
                    }
                }
            }
            CorpusAlignmentResult(ayahCount, usableAyahCount, mappedWordCount, totalWordCount)
        }

        assertEquals(6_236, result.ayahCount)
        assertEquals(6_236, result.usableAyahCount)
        val mappedRatio = result.mappedWordCount.toDouble() / result.totalWordCount.toDouble()
        assertTrue(
            "Expected at least 98% mapped words, got ${result.mappedWordCount}/${result.totalWordCount} " +
                "(${"%.4f".format(mappedRatio)}).",
            mappedRatio >= 0.98,
        )
    }

    private data class CorpusAlignmentResult(
        val ayahCount: Int,
        val usableAyahCount: Int,
        val mappedWordCount: Int,
        val totalWordCount: Int,
    )
}
