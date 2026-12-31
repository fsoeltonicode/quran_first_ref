package com.quranfirst.app.data.quran

import android.content.res.AssetManager
import org.json.JSONObject

data class QuranVerse(
    val number: Int,
    val arabicText: String,
    val indonesianTranslation: String,
    val footnotes: String?,
)

data class QuranChapter(
    val number: Int,
    val verses: List<QuranVerse>,
)

/**
 * Reads the pinned Mushaf Standar Indonesia and Ministry of Religious Affairs
 * translation snapshots packaged into the APK at build time.
 *
 * Source strings are returned verbatim. The translation is joined to Arabic
 * by the explicit (chapter, verse) key, never by array offset alone.
 */
class QuranCorpusRepository(
    private val assets: AssetManager,
) {
    private val arabicCorpus: JSONObject by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        readJsonAsset("tilawa/quran-kemenag-msi.json")
    }

    private val translationCorpus: JSONObject by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        readJsonAsset("tilawa/translation-indonesian-kemenag.json")
    }

    /**
     * Returns the 1-based canonical ayah index at which this surah begins.
     * Counts come from the same pinned Arabic corpus used to render the reader.
     */
    fun canonicalOrderStart(chapterNumber: Int): Int {
        require(chapterNumber in 1..114) {
            "Nomor surah harus berada pada rentang 1 sampai 114."
        }
        var start = 1
        for (chapter in 1 until chapterNumber) {
            start += arabicCorpus.getJSONArray(chapter.toString()).length()
        }
        return start
    }

    fun loadChapter(chapterNumber: Int): QuranChapter {
        require(chapterNumber in 1..114) {
            "Nomor surah harus berada pada rentang 1 sampai 114."
        }

        val chapterKey = chapterNumber.toString()
        val arabicVerses = arabicCorpus.getJSONArray(chapterKey)
        val translationVerses = translationCorpus.getJSONArray(chapterKey)
        check(arabicVerses.length() == translationVerses.length()) {
            "Jumlah ayat Arab dan terjemahan tidak sama pada surah " + chapterKey
        }

        val translationsByVerse = HashMap<Int, JSONObject>(translationVerses.length())
        for (index in 0 until translationVerses.length()) {
            val translation = translationVerses.getJSONObject(index)
            check(translation.getInt("chapter") == chapterNumber) {
                "Data terjemahan berada pada surah yang salah."
            }
            val verseNumber = translation.getInt("verse")
            check(translationsByVerse.put(verseNumber, translation) == null) {
                "Nomor ayat terjemahan ganda pada surah " + chapterKey
            }
        }

        val verses = buildList(arabicVerses.length()) {
            for (index in 0 until arabicVerses.length()) {
                val arabic = arabicVerses.getJSONObject(index)
                check(arabic.getInt("chapter") == chapterNumber) {
                    "Data Arab berada pada surah yang salah."
                }
                val verseNumber = arabic.getInt("verse")
                val translation = translationsByVerse[verseNumber]
                    ?: error("Terjemahan tidak ditemukan untuk " + chapterKey + ":" + verseNumber)
                val arabicText = arabic.getString("text")
                val translatedText = translation.getString("text")
                check(arabicText.isNotBlank() && translatedText.isNotBlank()) {
                    "Teks ayat tidak boleh kosong pada " + chapterKey + ":" + verseNumber
                }

                add(
                    QuranVerse(
                        number = verseNumber,
                        arabicText = arabicText,
                        indonesianTranslation = translatedText,
                        footnotes = translation.optString("footnotes")
                            .takeIf { it.isNotBlank() },
                    ),
                )
            }
        }.sortedBy(QuranVerse::number)

        check(verses.size == translationsByVerse.size) {
            "Ada nomor ayat terjemahan yang tidak memiliki pasangan teks Arab."
        }
        check(verses.map(QuranVerse::number) == (1..verses.size).toList()) {
            "Penomoran ayat tidak berurutan pada surah " + chapterKey
        }

        return QuranChapter(
            number = chapterNumber,
            verses = verses,
        )
    }

    private fun readJsonAsset(path: String): JSONObject =
        assets.open(path).bufferedReader(Charsets.UTF_8).use { reader ->
            JSONObject(reader.readText())
        }
}
