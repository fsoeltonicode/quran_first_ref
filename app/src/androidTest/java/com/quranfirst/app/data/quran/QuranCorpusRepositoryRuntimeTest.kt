package com.quranfirst.app.data.quran

import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Isolates bundled Quran corpus access from Compose so cold-start failures can
 * be attributed to asset packaging/parsing or to UI/lifecycle orchestration.
 */
@RunWith(AndroidJUnit4::class)
class QuranCorpusRepositoryRuntimeTest {
    @Test
    fun bundledCorpusLoadsSurahOneAndTwoOffMainThread() {
        // JUnit4 requires test methods to return void. Keep coroutine execution
        // inside a regular test method rather than exposing runBlocking's result.
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val assetNames = context.assets.list("tilawa").orEmpty().toSet()
            assertTrue("Missing Arabic corpus asset: $assetNames", "quran-kemenag-msi.json" in assetNames)
            assertTrue(
                "Missing Indonesian translation asset: $assetNames",
                "translation-indonesian-kemenag.json" in assetNames,
            )

            val repository = QuranCorpusRepository(context.assets)
            val startedAt = SystemClock.elapsedRealtime()
            val results = withContext(Dispatchers.IO) {
                val first = repository.loadChapter(1)
                val firstCanonicalStart = repository.canonicalOrderStart(1)
                val second = repository.loadChapter(2)
                val secondCanonicalStart = repository.canonicalOrderStart(2)
                first to (firstCanonicalStart to (second to secondCanonicalStart))
            }
            val coldElapsedMs = SystemClock.elapsedRealtime() - startedAt
            val warmStartedAt = SystemClock.elapsedRealtime()
            val cachedFirst = withContext(Dispatchers.IO) { repository.loadChapter(1) }
            val warmElapsedMs = SystemClock.elapsedRealtime() - warmStartedAt
            val first = results.first
            val firstCanonicalStart = results.second.first
            val second = results.second.second.first
            val secondCanonicalStart = results.second.second.second

            assertSame("A loaded surah should be returned from the repository cache.", first, cachedFirst)

            withContext(Dispatchers.IO) {
                repository.loadChapter(3)
                repository.loadChapter(4)
                repository.loadChapter(5)
            }
            val reloadedFirst = withContext(Dispatchers.IO) { repository.loadChapter(1) }
            assertNotSame(
                "Old chapter objects should be evicted after the bounded LRU cache fills.",
                first,
                reloadedFirst,
            )

            assertEquals(1, first.number)
            assertEquals(7, first.verses.size)
            assertEquals(1, firstCanonicalStart)
            assertEquals(2, second.number)
            assertEquals(286, second.verses.size)
            assertEquals(8, secondCanonicalStart)
            Log.i(
                TAG,
                "QURAN_CORPUS_DIAGNOSTIC cold_elapsed_ms=$coldElapsedMs warm_cache_elapsed_ms=$warmElapsedMs " +
                    "surah1=7 surah2=286 cache_identity=true",
            )
        }
    }

    private companion object {
        const val TAG = "QuranCorpusRuntimeTest"
    }
}
