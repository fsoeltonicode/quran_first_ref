package com.quranfirst.app.presentation

import kotlin.math.max

/**
 * A UTF-16 range in the original Mushaf Standar Indonesia display string.
 * The end offset is exclusive, matching Kotlin String.substring semantics.
 */
internal data class QuranWordTextRange(
    val start: Int,
    val endExclusive: Int,
) {
    init {
        require(start >= 0)
        require(endExclusive > start)
    }
}

/**
 * Maps the 1-based word positions emitted by Tilawa onto the original MSI
 * string without changing or reconstructing the Quran text.
 *
 * A word is exposed only when every normalized reference character can be
 * aligned to an identical display character. Words that cannot be mapped are
 * null and must not be highlighted. This is deliberately fail-closed.
 */
internal data class QuranWordAlignment(
    val wordRanges: List<QuranWordTextRange?>,
    val editDistance: Int,
    val normalizedReferenceLength: Int,
    val normalizedDisplayLength: Int,
    val isUsable: Boolean,
) {
    fun rangeForWord(oneBasedWordIndex: Int): QuranWordTextRange? {
        if (!isUsable || oneBasedWordIndex < 1) return null
        return wordRanges.getOrNull(oneBasedWordIndex - 1)
    }
}

internal object QuranWordAligner {
    private const val MAX_EDIT_DISTANCE = 8
    private const val MAX_EDIT_RATIO = 0.20

    private data class DisplayCharacters(
        val characters: CharArray,
        val starts: IntArray,
        val ends: IntArray,
    )

    fun align(
        msiDisplayText: String,
        tilawaReferenceWords: List<String>,
    ): QuranWordAlignment {
        val referenceCharacters = ArrayList<Char>()
        val referenceWordRanges = ArrayList<IntRange>(tilawaReferenceWords.size)
        tilawaReferenceWords.forEach { word ->
            val start = referenceCharacters.size
            appendNormalized(word, referenceCharacters)
            referenceWordRanges += start until referenceCharacters.size
        }

        val display = normalizeDisplay(msiDisplayText)
        val reference = referenceCharacters.toCharArray()
        val referenceLength = reference.size
        val displayLength = display.characters.size
        if (referenceLength == 0 || displayLength == 0) {
            return unavailableAlignment(tilawaReferenceWords.size, referenceLength, displayLength)
        }

        // Ayahs are short strings, so a full edit-distance matrix keeps the
        // traceback straightforward and deterministic on the selected ayah.
        val costs = Array(referenceLength + 1) { IntArray(displayLength + 1) }
        for (i in 0..referenceLength) costs[i][0] = i
        for (j in 0..displayLength) costs[0][j] = j

        for (i in 1..referenceLength) {
            for (j in 1..displayLength) {
                val substitutionCost = if (reference[i - 1] == display.characters[j - 1]) 0 else 1
                costs[i][j] = minOf(
                    costs[i - 1][j - 1] + substitutionCost,
                    costs[i - 1][j] + 1,
                    costs[i][j - 1] + 1,
                )
            }
        }

        val editDistance = costs[referenceLength][displayLength]
        val editRatio = editDistance.toDouble() / max(referenceLength, displayLength).toDouble()
        if (editDistance > MAX_EDIT_DISTANCE || editRatio > MAX_EDIT_RATIO) {
            return QuranWordAlignment(
                wordRanges = List(tilawaReferenceWords.size) { null },
                editDistance = editDistance,
                normalizedReferenceLength = referenceLength,
                normalizedDisplayLength = displayLength,
                isUsable = false,
            )
        }

        // Build the suffix costs as well. A character is considered safe only
        // when every optimal alignment maps it to the same identical display
        // character; repeated-letter ambiguities are deliberately not guessed.
        val suffixCosts = Array(referenceLength + 1) { IntArray(displayLength + 1) }
        for (i in referenceLength downTo 0) {
            suffixCosts[i][displayLength] = referenceLength - i
        }
        for (j in displayLength downTo 0) {
            suffixCosts[referenceLength][j] = displayLength - j
        }
        for (i in referenceLength - 1 downTo 0) {
            for (j in displayLength - 1 downTo 0) {
                val substitutionCost = if (reference[i] == display.characters[j]) 0 else 1
                suffixCosts[i][j] = minOf(
                    suffixCosts[i + 1][j + 1] + substitutionCost,
                    suffixCosts[i + 1][j] + 1,
                    suffixCosts[i][j + 1] + 1,
                )
            }
        }

        val displayIndexByReference = IntArray(referenceLength) { -1 }
        for (referenceIndex in 0 until referenceLength) {
            var uniqueDisplayIndex = -1
            var hasAlternativeOptimalMapping = false
            for (displayIndex in 0..displayLength) {
                // An optimal deletion means this reference character is not
                // guaranteed to be present in the display text.
                if (
                    costs[referenceIndex][displayIndex] + 1 +
                    suffixCosts[referenceIndex + 1][displayIndex] == editDistance
                ) {
                    hasAlternativeOptimalMapping = true
                }

                if (displayIndex < displayLength) {
                    val substitutionCost = if (
                        reference[referenceIndex] == display.characters[displayIndex]
                    ) 0 else 1
                    if (
                        costs[referenceIndex][displayIndex] + substitutionCost +
                        suffixCosts[referenceIndex + 1][displayIndex + 1] == editDistance
                    ) {
                        if (substitutionCost != 0) {
                            hasAlternativeOptimalMapping = true
                        } else if (uniqueDisplayIndex == -1) {
                            uniqueDisplayIndex = displayIndex
                        } else if (uniqueDisplayIndex != displayIndex) {
                            hasAlternativeOptimalMapping = true
                        }
                    }
                }
            }

            if (!hasAlternativeOptimalMapping && uniqueDisplayIndex >= 0) {
                displayIndexByReference[referenceIndex] = uniqueDisplayIndex
            }
        }

        var previousEnd = -1
        val mappedRanges = referenceWordRanges.map { wordRange ->
            if (wordRange.isEmpty()) return@map null
            var firstDisplayIndex = Int.MAX_VALUE
            var lastDisplayIndex = -1
            for (referenceIndex in wordRange) {
                val displayIndex = displayIndexByReference[referenceIndex]
                if (displayIndex < 0) return@map null
                firstDisplayIndex = minOf(firstDisplayIndex, displayIndex)
                lastDisplayIndex = maxOf(lastDisplayIndex, displayIndex)
            }

            val startOffset = display.starts[firstDisplayIndex]
            var endOffset = includeTrailingArabicMarks(
                text = msiDisplayText,
                initialEnd = display.ends[lastDisplayIndex],
            )
            if (startOffset < previousEnd || endOffset <= startOffset) return@map null
            previousEnd = endOffset
            QuranWordTextRange(startOffset, endOffset)
        }

        return QuranWordAlignment(
            wordRanges = mappedRanges,
            editDistance = editDistance,
            normalizedReferenceLength = referenceLength,
            normalizedDisplayLength = displayLength,
            isUsable = true,
        )
    }

    private fun unavailableAlignment(
        wordCount: Int,
        referenceLength: Int,
        displayLength: Int,
    ) = QuranWordAlignment(
        wordRanges = List(wordCount) { null },
        editDistance = max(referenceLength, displayLength),
        normalizedReferenceLength = referenceLength,
        normalizedDisplayLength = displayLength,
        isUsable = false,
    )

    private fun appendNormalized(value: String, destination: MutableList<Char>) {
        var offset = 0
        while (offset < value.length) {
            val codePoint = value.codePointAt(offset)
            normalizedArabicLetter(codePoint)?.let(destination::add)
            offset += Character.charCount(codePoint)
        }
    }

    private fun normalizeDisplay(value: String): DisplayCharacters {
        val characters = ArrayList<Char>()
        val starts = ArrayList<Int>()
        val ends = ArrayList<Int>()
        var offset = 0
        while (offset < value.length) {
            val codePoint = value.codePointAt(offset)
            val nextOffset = offset + Character.charCount(codePoint)
            normalizedArabicLetter(codePoint)?.let { normalized ->
                characters += normalized
                starts += offset
                ends += nextOffset
            }
            offset = nextOffset
        }
        return DisplayCharacters(
            characters = characters.toCharArray(),
            starts = starts.toIntArray(),
            ends = ends.toIntArray(),
        )
    }

    private fun normalizedArabicLetter(codePoint: Int): Char? {
        // Tatweel, harakat, Quranic annotation marks and small letters are
        // orthographic display marks, not alignment characters.
        val characterType = Character.getType(codePoint)
        if (
            codePoint == 0x0640 ||
            codePoint == 0x0670 ||
            codePoint in 0x064B..0x065F ||
            codePoint in 0x06D6..0x06ED ||
            characterType == Character.NON_SPACING_MARK.toInt() ||
            characterType == Character.COMBINING_SPACING_MARK.toInt() ||
            characterType == Character.ENCLOSING_MARK.toInt()
        ) {
            return null
        }

        return when (codePoint) {
            // Alef variants and standalone hamza are normalized for matching.
            0x0621, 0x0622, 0x0623, 0x0625, 0x0671, 0x0672, 0x0673, 0x0675 -> 'ا'
            // Ya variants and hamza-on-ya.
            0x0626, 0x0649, 0x06CC -> 'ي'
            // Hamza-on-waw.
            0x0624 -> 'و'
            in 0x0621..0x064A -> codePoint.toChar()
            else -> null
        }
    }

    private fun includeTrailingArabicMarks(text: String, initialEnd: Int): Int {
        var end = initialEnd
        while (end < text.length) {
            val codePoint = text.codePointAt(end)
            val type = Character.getType(codePoint)
            val isArabicMark = type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt() ||
                codePoint in 0x06D6..0x06ED ||
                codePoint == 0x0670
            if (!isArabicMark) break
            end += Character.charCount(codePoint)
        }
        return end
    }
}
