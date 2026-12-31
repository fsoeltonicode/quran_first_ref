package com.quranfirst.app.data.verification

import android.content.Context
import com.quranfirst.app.domain.verification.ModelIdentity
import com.quranfirst.app.domain.verification.QuranPassageReference
import dev.tilawa.Passage
import dev.tilawa.SessionPolicy
import dev.tilawa.Tilawa
import dev.tilawa.TilawaEvent
import dev.tilawa.TilawaOptions
import dev.tilawa.TilawaSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Narrow test seam around the experimental Tilawa SDK.
 *
 * The domain-facing verifier depends on this app-owned gateway, never on SDK
 * lifecycle details. Implementations must remain local-only.
 */
internal interface TilawaSdkGateway {
    val modelIdentity: ModelIdentity

    suspend fun startPassageEvaluation(passage: QuranPassageReference): TilawaSdkSession

    suspend fun dispose()
}

internal interface TilawaSdkSession {
    val events: Flow<TilawaEvent>

    suspend fun pushAudio(samples: FloatArray, sampleRate: Int): List<TilawaEvent>

    suspend fun end(): List<TilawaEvent>

    fun dispose()
}

/** Production gateway for the pinned Tilawa Android SDK. */
internal class AndroidTilawaSdkGateway private constructor(
    private val tilawa: Tilawa,
) : TilawaSdkGateway {

    override val modelIdentity = ModelIdentity(
        modelId = tilawa.model.id,
        modelVersion = tilawa.model.version ?: "unknown",
        runtimeId = "dev.tilawa:tilawa-android",
        runtimeVersion = SDK_VERSION,
        assetChecksumSha256 = tilawa.model.sha256,
    )

    /**
     * The SDK's free-recitation entry point has no declared-passage argument.
     * Stage A always evaluates a user-selected passage, so both Quran activity
     * types use the SDK's passage-scoped entry point. The product activity type
     * remains unchanged in VerificationRequest and the terminal assessment;
     * this SDK mode does not redefine TILAWAH as MEMORIZATION.
     */
    override suspend fun startPassageEvaluation(
        passage: QuranPassageReference,
    ): TilawaSdkSession {
        val session = tilawa.startMemorization(
            Passage(
                surah = passage.start.surahNumber,
                fromAyah = passage.start.ayahNumber,
                toAyah = passage.endInclusive.ayahNumber,
            ),
            SessionPolicy(countSelfCorrections = false, pronunciation = null),
        )
        return AndroidTilawaSdkSession(session)
    }

    override suspend fun dispose() {
        tilawa.dispose()
    }

    private class AndroidTilawaSdkSession(
        private val session: TilawaSession,
    ) : TilawaSdkSession {
        override val events: Flow<TilawaEvent> = session.events

        override suspend fun pushAudio(samples: FloatArray, sampleRate: Int): List<TilawaEvent> =
            session.pushAudio(samples = samples, sampleRate = sampleRate)

        override suspend fun end(): List<TilawaEvent> = session.end()

        override fun dispose() {
            session.dispose()
        }
    }

    companion object {
        private const val SDK_VERSION = "3.1.0"
        private const val MODEL_ID = "tilawa-v6-lite-int8"
        private const val MODEL_VERSION = "2"
        private const val MODEL_SHA256 = "fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0"
        private const val REFERENCE_VERSION = "ref-v6-45"
        private val REQUIRED_STAGE_A_CLASSES =
            setOf("wrong_word", "omitted_word", "added_word", "skipped_passage")

        suspend fun create(context: Context): AndroidTilawaSdkGateway {
            val appContext = context.applicationContext
            val assets = TilawaLocalAssetBundle(appContext)
            val assetBase = withContext(Dispatchers.IO) { assets.prepare() }
            val created = withContext(Dispatchers.IO) {
                Tilawa.create(
                    appContext,
                    TilawaOptions(
                        tier = "lite",
                        assetBase = assetBase,
                        threads = 1,
                        providers = listOf("cpu"),
                        recordEvidence = false,
                        telemetry = false,
                    ),
                )
            }

            try {
                validateRuntime(created)
                withContext(Dispatchers.IO) { assets.verifySdkCache(requireAll = true) }
                return AndroidTilawaSdkGateway(created)
            } catch (failure: Exception) {
                withContext(Dispatchers.IO) { created.dispose() }
                throw failure
            }
        }

        private fun validateRuntime(tilawa: Tilawa) {
            val model = tilawa.model
            val capabilities = tilawa.capabilities
            check(model.id == MODEL_ID) { "Unexpected Tilawa model id." }
            check(model.version == MODEL_VERSION) { "Unexpected Tilawa model version." }
            check(model.sha256 == MODEL_SHA256) { "Unexpected Tilawa model checksum." }
            check(model.tier == "lite") { "Unexpected Tilawa model tier." }
            check(model.backend == "onnxruntime-android") { "Unexpected Tilawa backend." }
            check(capabilities.sdkVersion == SDK_VERSION) { "Unexpected Tilawa SDK version." }
            check(capabilities.modelVersion == MODEL_ID) { "Capability model id does not match." }
            check(capabilities.modelRelease == MODEL_VERSION) { "Capability model release does not match." }
            check(capabilities.modelSha256 == MODEL_SHA256) { "Capability model checksum does not match." }
            check(capabilities.referenceVersion == REFERENCE_VERSION) { "Unexpected reference version." }
            check(capabilities.tier == "lite") { "Capability tier does not match." }
            check(capabilities.backend == "onnxruntime-android") { "Capability backend does not match." }
            check(REQUIRED_STAGE_A_CLASSES.all { it in capabilities.supported }) {
                "The SDK does not expose the expected Stage A checker classes."
            }
        }
    }
}
