package com.quranfirst.app.data.verification

import android.content.Context
import com.quranfirst.app.domain.verification.AssessmentFinding
import com.quranfirst.app.domain.verification.AssessmentOutcome
import com.quranfirst.app.domain.verification.AudioInputQuality
import com.quranfirst.app.domain.verification.AudioInputQualityStatus
import com.quranfirst.app.domain.verification.AudioChunk
import com.quranfirst.app.domain.verification.AyahCoordinate
import com.quranfirst.app.domain.verification.CoverageSummary
import com.quranfirst.app.domain.verification.LocalRecitationVerifier
import com.quranfirst.app.domain.verification.ModelIdentity
import com.quranfirst.app.domain.verification.ProvisionalFinding
import com.quranfirst.app.domain.verification.RecitationAssessment
import com.quranfirst.app.domain.verification.StageAFindingCategory
import com.quranfirst.app.domain.verification.VerificationAudioContract
import com.quranfirst.app.domain.verification.VerificationEvent
import com.quranfirst.app.domain.verification.VerificationRequest
import dev.tilawa.Passage
import dev.tilawa.SessionPolicy
import dev.tilawa.Tilawa
import dev.tilawa.TilawaEvent
import dev.tilawa.TilawaOptions
import dev.tilawa.TilawaSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

/**
 * First Stage A adapter increment.
 *
 * It owns only the Tilawa SDK boundary. It does not capture microphone audio,
 * qualify an activity, persist progress, or communicate with Focus.
 *
 * The runtime is app-instance scoped and loaded lazily. Call [dispose] from
 * the application owner when the verifier is no longer needed.
 */
class TilawaLocalRecitationVerifier(
    context: Context,
) : LocalRecitationVerifier {

    private val appContext = context.applicationContext
    private val evaluationMutex = Mutex()
    private val runtimeMutex = Mutex()
    private var runtime: Tilawa? = null

    override fun evaluate(
        request: VerificationRequest,
        audio: Flow<AudioChunk>,
    ): Flow<VerificationEvent> = channelFlow {
        evaluationMutex.withLock {
            var session: TilawaSession? = null
            var eventCollector: Job? = null
            val observedEvents = mutableListOf<TilawaEvent>()
            val activeFindings = linkedMapOf<String, ProvisionalFinding>()
            var terminalSent = false
            var eventCollectionFailure: Exception? = null

            try {
                validateRequest(request)
                val tilawa = getRuntime()
                val activeSession = tilawa.startMemorization(
                    Passage(
                        surah = request.passage.start.surahNumber,
                        fromAyah = request.passage.start.ayahNumber,
                        toAyah = request.passage.endInclusive.ayahNumber,
                    ),
                    // Pronunciation Mode is intentionally not enabled in Stage A.
                    SessionPolicy(countSelfCorrections = false, pronunciation = null),
                )
                session = activeSession

                // Subscribe before the first push; the SDK documents this as required.
                eventCollector = launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        activeSession.events.collect { event ->
                            observedEvents += event
                            when (event) {
                                is TilawaEvent.Position -> {
                                    send(positionFeedback(request, event, activeFindings.values.toList()))
                                }
                                is TilawaEvent.Checker -> {
                                    if (!request.containsWord(event.location)) {
                                        activeFindings.remove(event.id)
                                        return@collect
                                    }
                                    val category = TilawaStageAFindingMapper.category(event.errorClass)
                                    when (event.state) {
                                        "resolved", "uncertain" -> activeFindings.remove(event.id)
                                        "suspected", "confirmed" -> {
                                            if (category != null) {
                                                activeFindings[event.id] = ProvisionalFinding(
                                                    category = category,
                                                    location = event.location.toAyahCoordinate(),
                                                    audioOffsetMs = event.timeMs,
                                                )
                                            }
                                        }
                                    }
                                    send(
                                        VerificationEvent.LiveFeedback(
                                            activityId = request.activityId,
                                            elapsedMs = event.timeMs,
                                            estimatedCoverage = null,
                                            currentAyah = event.location.toAyahCoordinate(),
                                            findings = activeFindings.values.toList(),
                                        ),
                                    )
                                }
                                is TilawaEvent.Capabilities -> Unit
                                is TilawaEvent.Other -> Unit
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        // Keep a failed SDK event stream from cancelling the outer Flow;
                        // it becomes one explicit technical terminal assessment below.
                        eventCollectionFailure = failure
                    }
                }

                var lastSequence: Long? = null
                var totalSamples = 0L
                audio.collect { chunk ->
                    validateChunk(chunk, lastSequence, totalSamples)
                    // pushAudio is suspendable and runs away from the real-time capture callback.
                    activeSession.pushAudio(
                        samples = chunk.samples,
                        sampleRate = VerificationAudioContract.SAMPLE_RATE_HZ,
                    )
                    lastSequence = chunk.sequenceNumber
                    totalSamples += chunk.samples.size
                }

                // end() drains inference and returns its final events. The same events can
                // also arrive through session.events, so merge by raw JSON after collection.
                val endEvents = activeSession.end()
                eventCollector.join()
                eventCollectionFailure?.let { throw it }
                val knownJson = observedEvents.mapTo(hashSetOf()) { it.json }
                endEvents.filterNot { it.json in knownJson }.forEach(observedEvents::add)

                send(
                    terminalAssessment(
                        request = request,
                        events = observedEvents,
                        model = modelIdentity(tilawa),
                    ),
                )
                terminalSent = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (!terminalSent) {
                    send(
                        technicalFailure(
                            request = request,
                            model = runtime?.let(::modelIdentity) ?: UNAVAILABLE_MODEL,
                        ),
                    )
                    terminalSent = true
                }
            } finally {
                session?.dispose()
                eventCollector?.cancelAndJoin()
            }
        }
    }

    /**
     * Disposes the cached SDK runtime. The application owner must call this
     * during its own shutdown/lifecycle boundary.
     */
    suspend fun dispose() {
        evaluationMutex.withLock {
            runtimeMutex.withLock {
                runtime?.dispose()
                runtime = null
            }
        }
    }

    private suspend fun getRuntime(): Tilawa = runtimeMutex.withLock {
        runtime?.let { return@withLock it }

        val assets = TilawaLocalAssetBundle(appContext)
        val assetBase = withContext(Dispatchers.IO) { assets.prepare() }
        val created = Tilawa.create(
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

        try {
            validateRuntime(created)
            withContext(Dispatchers.IO) { assets.verifySdkCache(requireAll = true) }
            runtime = created
            created
        } catch (failure: Exception) {
            created.dispose()
            throw failure
        }
    }

    private fun validateRequest(request: VerificationRequest) {
        require(request.passage.recitationTradition.name == "HAFS_AN_ASIM") {
            "Tilawa v6 integration supports Hafs 'an 'Asim only."
        }
        require(request.passage.start.surahNumber == request.passage.endInclusive.surahNumber) {
            "Tilawa Android Passage accepts one surah only; cross-surah passages are unsupported."
        }
        require(request.passage.endInclusive.ayahNumber >= request.passage.start.ayahNumber) {
            "Passage end precedes passage start."
        }
        require(request.passage.referenceChecksumSha256.equals(TilawaLocalAssetBundle.REFERENCE_SHA256, ignoreCase = true)) {
            "Canonical passage reference does not match the pinned Tilawa v6 reference."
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
        check(capabilities.referenceVersion == REFERENCE_VERSION) { "Unexpected Tilawa reference version." }
        check(capabilities.tier == "lite") { "Capability tier does not match." }
        check(capabilities.backend == "onnxruntime-android") { "Capability backend does not match." }
        check(REQUIRED_STAGE_A_CLASSES.all { it in capabilities.supported }) {
            "The SDK does not expose the expected Stage A checker classes."
        }
    }

    private fun positionFeedback(
        request: VerificationRequest,
        event: TilawaEvent.Position,
        activeFindings: List<ProvisionalFinding>,
    ): VerificationEvent.LiveFeedback {
        val observedWord = event.observed.firstOrNull { request.containsWord(it.word) }?.word
        val expectedWord = event.expected?.takeIf { request.containsWord(it) }
        val observedLocation = observedWord?.let { AyahCoordinate(it.surah, it.ayah) }
        val expectedLocation = expectedWord?.let { AyahCoordinate(it.surah, it.ayah) }
        val findings = activeFindings.toMutableList()
        if (event.state == "ambiguous" || event.state == "lost") {
            findings += ProvisionalFinding(
                category = StageAFindingCategory.UNCLEAR_ALIGNMENT,
                location = observedLocation ?: expectedLocation,
                audioOffsetMs = event.timeMs,
            )
        }
        return VerificationEvent.LiveFeedback(
            activityId = request.activityId,
            elapsedMs = event.timeMs,
            estimatedCoverage = null,
            currentAyah = observedLocation,
            findings = findings.distinct(),
        )
    }

    private fun terminalAssessment(
        request: VerificationRequest,
        events: List<TilawaEvent>,
        model: ModelIdentity,
    ): VerificationEvent.TerminalAssessment {
        val positions = events.filterIsInstance<TilawaEvent.Position>().filter { position ->
            position.expected?.let { request.containsWord(it) } == true ||
                position.observed.any { request.containsWord(it.word) }
        }
        val checkers = events.filterIsInstance<TilawaEvent.Checker>()
            .filter { request.containsWord(it.location) }
        val latestCheckers = checkers.groupBy { it.id }.values.map { it.last() }
        val confirmedStageA = latestCheckers.filter {
            it.state == "confirmed" && TilawaStageAFindingMapper.category(it.errorClass) != null
        }
        val unsupportedOrUnknown = events.any { it is TilawaEvent.Other } ||
            positions.any { it.state !in setOf("acquiring", "locked", "ambiguous", "lost") } ||
            latestCheckers.any {
                TilawaStageAFindingMapper.category(it.errorClass) == null ||
                    it.state !in setOf("confirmed", "resolved", "uncertain", "suspected")
            }
        val unresolved = latestCheckers.any {
            it.state == "resolved" || it.state == "uncertain" || it.state == "suspected"
        }

        val findings = confirmedStageA.map { checker ->
            AssessmentFinding(
                category = requireNotNull(TilawaStageAFindingMapper.category(checker.errorClass)),
                location = checker.location.toAyahCoordinate(),
                audioOffsetMs = checker.timeMs,
                evidenceCode = "tilawa:${checker.errorClass}:${checker.state}",
            )
        }

        // The Android SDK has no explicit positive terminal-completion event or
        // completion ratio. No checker warning is therefore not proof of MATCHED.
        val outcome = when {
            confirmedStageA.isNotEmpty() -> AssessmentOutcome.MISMATCHED
            unsupportedOrUnknown || unresolved -> AssessmentOutcome.UNCERTAIN
            else -> AssessmentOutcome.UNCERTAIN
        }

        val unclearAyahs = buildList {
            positions.filter { it.state == "ambiguous" || it.state == "lost" }.forEach { position ->
                position.expected?.takeIf { request.containsWord(it) }
                    ?.let { add(AyahCoordinate(it.surah, it.ayah)) }
                position.observed.firstOrNull { request.containsWord(it.word) }?.word
                    ?.let { add(AyahCoordinate(it.surah, it.ayah)) }
            }
            latestCheckers.filter { it.state in setOf("resolved", "uncertain", "suspected") }
                .forEach { add(it.location.toAyahCoordinate()) }
        }.distinct()

        return VerificationEvent.TerminalAssessment(
            RecitationAssessment(
                activityId = request.activityId,
                activityType = request.activityType,
                passage = request.passage,
                outcome = outcome,
                coverage = CoverageSummary(
                    estimatedCoverage = null,
                    // A locked word position is not proof that the complete ayah was recited.
                    matchedAyahs = emptyList(),
                    unclearAyahs = unclearAyahs,
                ),
                findings = findings,
                inputQuality = AudioInputQuality(AudioInputQualityStatus.UNKNOWN, emptySet()),
                model = model,
                evaluatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    private fun technicalFailure(
        request: VerificationRequest,
        model: ModelIdentity,
    ) = VerificationEvent.TerminalAssessment(
        RecitationAssessment(
            activityId = request.activityId,
            activityType = request.activityType,
            passage = request.passage,
            outcome = AssessmentOutcome.TECHNICAL_FAILURE,
            coverage = CoverageSummary(null, emptyList(), emptyList()),
            findings = emptyList(),
            inputQuality = AudioInputQuality(AudioInputQualityStatus.UNKNOWN, emptySet()),
            model = model,
            evaluatedAtEpochMs = System.currentTimeMillis(),
        ),
    )

    private fun validateChunk(chunk: AudioChunk, lastSequence: Long?, totalSamples: Long) {
        require(lastSequence == null || chunk.sequenceNumber > lastSequence) {
            "Audio chunk sequence must be strictly increasing."
        }
        val expectedOffsetMs = totalSamples * 1_000L / VerificationAudioContract.SAMPLE_RATE_HZ
        require(chunk.offsetMs == expectedOffsetMs) { "Audio chunk offset is not contiguous." }
    }

    private fun modelIdentity(tilawa: Tilawa) = ModelIdentity(
        modelId = tilawa.model.id,
        modelVersion = tilawa.model.version ?: "unknown",
        runtimeId = "dev.tilawa:tilawa-android",
        runtimeVersion = SDK_VERSION,
        assetChecksumSha256 = tilawa.model.sha256,
    )

    private fun VerificationRequest.containsWord(word: dev.tilawa.WordRef): Boolean =
        word.surah == passage.start.surahNumber &&
            word.ayah in passage.start.ayahNumber..passage.endInclusive.ayahNumber

    private fun dev.tilawa.WordRef.toAyahCoordinate() = AyahCoordinate(surah, ayah)

    private companion object {
        const val SDK_VERSION = "3.1.0"
        const val MODEL_ID = "tilawa-v6-lite-int8"
        const val MODEL_VERSION = "2"
        const val MODEL_SHA256 = "fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0"
        const val REFERENCE_VERSION = "ref-v6-45"
        val REQUIRED_STAGE_A_CLASSES = setOf("wrong_word", "omitted_word", "added_word", "skipped_passage")

        val UNAVAILABLE_MODEL = ModelIdentity(
            modelId = "unavailable",
            modelVersion = "unavailable",
            runtimeId = "dev.tilawa:tilawa-android",
            runtimeVersion = SDK_VERSION,
            assetChecksumSha256 = null,
        )
    }
}

internal object TilawaStageAFindingMapper {
    fun category(errorClass: String): StageAFindingCategory? = when (errorClass) {
        "wrong_word" -> StageAFindingCategory.POSSIBLE_SUBSTITUTION
        "omitted_word", "skipped_passage" -> StageAFindingCategory.POSSIBLE_OMISSION
        "added_word" -> StageAFindingCategory.POSSIBLE_INSERTION
        else -> null
    }
}
