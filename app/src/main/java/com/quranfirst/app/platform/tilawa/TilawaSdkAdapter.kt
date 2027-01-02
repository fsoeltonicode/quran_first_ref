package com.quranfirst.app.platform.tilawa

import android.content.Context
import dev.tilawa.Passage
import dev.tilawa.Tilawa
import dev.tilawa.TilawaEvent
import dev.tilawa.TilawaOptions
import dev.tilawa.TilawaSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

/** App-owned Quran location; intentionally independent of the SDK's public types. */
data class QuranWordRef(val surah: Int, val ayah: Int, val word: Int)

data class RecitationCapabilities(
    val modelVersion: String,
    val referenceVersion: String,
    val supported: List<String>,
    val unsupported: List<String>,
    val sdkVersion: String?,
    val tier: String?,
)

sealed interface RecitationEvent {
    data class Capabilities(val value: RecitationCapabilities) : RecitationEvent

    data class Position(
        val timeMs: Long,
        val audioMs: Long?,
        val speechMs: Long?,
        val state: String,
        val expected: QuranWordRef?,
        val observed: List<QuranWordRef>,
    ) : RecitationEvent

    data class Checker(
        val id: String,
        val state: String,
        val errorClass: String,
        val location: QuranWordRef,
        val confidence: Double,
        val due: Boolean,
    ) : RecitationEvent

    data class Unknown(val type: String) : RecitationEvent
}

internal data class PositionTiming(
    val timeMs: Long,
    val audioMs: Long?,
    val speechMs: Long?,
)

/**
 * Reads the optional timing fields that Android SDK 3.1.0 preserves in Position.json
 * but does not expose as typed Kotlin properties.
 */
internal fun parsePositionTiming(json: String, typedTimeMs: Long): PositionTiming {
    val event = try {
        JSONObject(json)
    } catch (_: JSONException) {
        return PositionTiming(typedTimeMs, null, null)
    }

    fun optionalNonNegativeLong(key: String): Long? {
        if (!event.has(key) || event.isNull(key)) return null
        return runCatching {
            val raw = event.get(key)
            if (raw !is Number) return@runCatching null
            val numeric = raw.toDouble()
            if (!numeric.isFinite() || numeric < 0.0 || numeric > Long.MAX_VALUE.toDouble()) {
                return@runCatching null
            }
            val parsed = raw.toLong()
            parsed.takeIf { numeric == parsed.toDouble() && it >= 0L }
        }.getOrNull()
    }

    return PositionTiming(
        timeMs = optionalNonNegativeLong("timeMs") ?: typedTimeMs.takeIf { it >= 0L } ?: 0L,
        audioMs = optionalNonNegativeLong("audioMs"),
        speechMs = optionalNonNegativeLong("speechMs"),
    )
}

/**
 * Narrow app-owned facade. Deliberately does not expose microphone, evidence recording,
 * report creation, or report upload APIs from the SDK.
 */
class TilawaSdkAdapter private constructor(
    private val delegate: Tilawa,
) {
    val modelId: String get() = delegate.model.id
    val modelVersion: String? get() = delegate.model.version
    val modelSha256: String? get() = delegate.model.sha256
    val tier: String? get() = delegate.model.tier

    val capabilities: RecitationCapabilities
        get() = delegate.capabilities.toAppCapabilities()

    suspend fun startFreeRecitation(): RecitationSessionAdapter =
        RecitationSessionAdapter(delegate.startFreeRecitation())

    suspend fun startMemorization(
        surah: Int,
        fromAyah: Int,
        toAyah: Int,
    ): RecitationSessionAdapter {
        require(surah in 1..114)
        require(fromAyah > 0 && toAyah >= fromAyah)
        return RecitationSessionAdapter(
            delegate.startMemorization(Passage(surah, fromAyah, toAyah)),
        )
    }

    suspend fun dispose() = delegate.dispose()

    companion object {
        /**
         * Verifies and installs bundled model/reference files before SDK initialization.
         * Telemetry is explicitly disabled. Missing assets fail initialization; there is
         * no remote fallback and the merged app manifest removes INTERNET permission.
         */
        suspend fun create(context: Context): TilawaSdkAdapter = withContext(Dispatchers.IO) {
            TilawaAssetBootstrap.install(context.applicationContext)
            val runtime = Tilawa.create(
                context.applicationContext,
                TilawaOptions(
                    tier = "lite",
                    telemetry = false,
                    recordEvidence = false,
                ),
            )
            TilawaSdkAdapter(runtime)
        }
    }
}

class RecitationSessionAdapter internal constructor(
    private val delegate: TilawaSession,
) {
    val events: Flow<RecitationEvent> = delegate.events.map { it.toAppEvent() }

    suspend fun pushAudio(samples: FloatArray, sampleRate: Int = PcmAudioContract.SAMPLE_RATE_HZ): List<RecitationEvent> {
        require(PcmAudioContract.validate(samples, sampleRate)) {
            "Tilawa audio must be non-empty, finite mono Float32 PCM in [-1, 1] at 16 kHz"
        }
        return delegate.pushAudio(samples, sampleRate).map { it.toAppEvent() }
    }

    suspend fun finish(): List<RecitationEvent> =
        delegate.end().map { it.toAppEvent() }

    fun dispose() = delegate.dispose()
}

private fun TilawaEvent.Capabilities.toAppCapabilities() = RecitationCapabilities(
    modelVersion = modelVersion,
    referenceVersion = referenceVersion,
    supported = supported.toList(),
    unsupported = unsupported.toList(),
    sdkVersion = sdkVersion,
    tier = tier,
)

private fun TilawaEvent.toAppEvent(): RecitationEvent = when (this) {
    is TilawaEvent.Capabilities -> RecitationEvent.Capabilities(toAppCapabilities())
    is TilawaEvent.Position -> {
        val timing = parsePositionTiming(json, timeMs)
        RecitationEvent.Position(
            timeMs = timing.timeMs,
            audioMs = timing.audioMs,
            speechMs = timing.speechMs,
            state = state,
            expected = expected?.toAppWord(),
            observed = observed.map { it.word.toAppWord() },
        )
    }
    is TilawaEvent.Checker -> RecitationEvent.Checker(
        id = id,
        state = state,
        errorClass = errorClass,
        location = location.toAppWord(),
        confidence = confidence,
        due = due,
    )
    is TilawaEvent.Other -> RecitationEvent.Unknown(type)
}

private fun dev.tilawa.WordRef.toAppWord() = QuranWordRef(surah, ayah, word)
