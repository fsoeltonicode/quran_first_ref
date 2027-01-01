package com.quranfirst.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuranWordAlignerTest {
    @Test
    fun mapsReferenceWordsOntoOriginalMsiTextWithoutRebuildingIt() {
        val display = "بِسْمِ اللّٰهِ الرَّحْمَٰنِ الرَّحِيمِ"
        val reference = listOf("بِسْمِ", "ٱللَّهِ", "ٱلرَّحْمَـٰنِ", "ٱلرَّحِيمِ")

        val alignment = QuranWordAligner.align(display, reference)

        assertTrue(alignment.isUsable)
        assertEquals(reference.size, alignment.wordRanges.size)
        val slices = alignment.wordRanges.map { range ->
            assertNotNull(range)
            display.substring(range!!.start, range.endExclusive)
        }
        assertEquals("بِسْمِ", slices[0])
        assertTrue(slices[1].contains("اللّٰهِ"))
        assertTrue(slices[2].contains("الرَّحْمَٰنِ"))
        assertTrue(slices[3].contains("الرَّحِيمِ"))
    }

    @Test
    fun mapsSuperscriptAlefAndDifferentWordSegmentationByCharacterSequence() {
        val display = "صِرَاطَ الَّذِينَ"
        val reference = listOf("صِرَٰطَ", "ٱلَّذِينَ")

        val alignment = QuranWordAligner.align(display, reference)

        assertTrue(alignment.isUsable)
        val first = alignment.rangeForWord(1)
        val second = alignment.rangeForWord(2)
        assertNotNull(first)
        assertNotNull(second)
        assertEquals("صِرَاطَ", display.substring(first!!.start, first.endExclusive))
        assertEquals("الَّذِينَ", display.substring(second!!.start, second.endExclusive))
    }

    @Test
    fun leavesOnlyUnmatchedWordUnhighlighted() {
        val display = "بِسْمِ اللّٰهِ"
        val alignment = QuranWordAligner.align(display, listOf("بِسْمِ", "اللَّهُمَّ"))

        assertTrue(alignment.isUsable)
        assertNotNull(alignment.rangeForWord(1))
        assertNull(alignment.rangeForWord(2))
        assertNull(alignment.rangeForWord(0))
    }

    @Test
    fun doesNotGuessBetweenMultipleOptimalRepeatedLetterAlignments() {
        val alignment = QuranWordAligner.align(
            msiDisplayText = "ببببب",
            tilawaReferenceWords = listOf("بببب"),
        )

        assertTrue(alignment.isUsable)
        assertNull(alignment.rangeForWord(1))
    }

    @Test
    fun refusesToHighlightWhenAyahTextsAreTooDifferent() {
        val alignment = QuranWordAligner.align(
            msiDisplayText = "بِسْمِ اللّٰهِ",
            tilawaReferenceWords = listOf("الرَّحْمَٰنِ", "الرَّحِيمِ"),
        )

        assertFalse(alignment.isUsable)
        assertTrue(alignment.wordRanges.all { it == null })
    }

    @Test
    fun preservesUtf16OffsetsWhenTextContainsSupplementaryCharacters() {
        val display = "🙂 ۞ بِسْمِ اللّٰهِ"
        val alignment = QuranWordAligner.align(display, listOf("بِسْمِ", "ٱللَّهِ"))

        assertTrue(alignment.isUsable)
        val first = alignment.rangeForWord(1)
        assertNotNull(first)
        assertEquals("بِسْمِ", display.substring(first!!.start, first.endExclusive))
    }
}
