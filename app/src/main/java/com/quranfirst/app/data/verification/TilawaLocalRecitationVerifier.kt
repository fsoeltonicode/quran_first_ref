package com.quranfirst.app.data.verification

import android.content.Context
import java.util.concurrent.atomic.AtomicBoolean
import com.quranfirst.app.domain.verification.AssessmentFinding
import com.quranfirst.app.domain.verification.AssessmentOutcome
import com.quranfirst.app.domain.verification.AudioInputQuality
import com.quranfirst.app.domain.verification.AudioInputQualityStatus
import com.quranfirst.app.domain.verification.AudioChunk
import com.quranfirst.app.domain.verification.AyahCoordinate
import com.quranfirst.app.domain.verification.CoverageSummary
import com.quranfirst.app.domain.verification.FindingCertainty
import com.quranfirst.app.domain.verification.LocalRecitationVerifier
import com.quranfirst.app.domain.verification.ModelIdentity
import com.quranfirst.app.domain.verification.ProvisionalFinding
import com.quranfirst.app.domain.verification.RecitationAssessment
import com.quranfirst.app.domain.verification.StageAFindingCategory
import com.quranfirst.app.domain.verification.VerificationAudioContract
import com.quranfirst.app.domain.verification.VerificationEvent
import com.quranfirst.app.domain.verification.VerificationRequest
import dev.tilawa.TilawaEvent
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

/**
 * First Stage A adapter increment.
 *
 * It owns only the Tilawa SDK boundary. It does not capture microphone audio,
 * qualify an activity, persist progress, or communicate with Focus.
 *
 * The runtime is app-instance scoped and loaded lazily. Call [dispose] from
 * the application owner when the verifier is no longer needed.
 */
class TilawaLocalRecitationVerifier internal constructor(
    private val runtimeFactory: suspend () -> TilawaSdkGateway,
) : LocalRecitationVerifier {

    constructor(context: Context) : this({
        AndroidTilawaSdkGateway.create(context.applicationContext)
    })

    private val evaluationMutex = Mutex()
    private val runtimeMutex = Mutex()
    private var runtime: TilawaSdkGateway? = null

    override fun evaluate(
        request: VerificationRequest,
        audio: Flow<AudioChunk>,
    ): Flow<VerificationEvent> = channelFlow {
        evaluationMutex.withLock {
            var session: TilawaSdkSession? = null
            var eventCollector: Job? = null
            val observedEvents = mutableListOf<TilawaEvent>()
            val pushedEvents = mutableListOf<TilawaEvent>()
            val observedEventJson = hashSetOf<String>()
            val activeFindings = linkedMapOf<String, ProvisionalFinding>()
            var terminalSent = false
            var eventCollectionFailure: Exception? = null
            val hasNonZeroAudioSample = AtomicBoolean(false)

            try {
                validateRequest(request)
                val tilawa = getRuntime()
                val activeSession = tilawa.startPassageEvaluation(request.passage)
                session = activeSession

                // Subscribe before the first push; the SDK documents this as required.
                eventCollector = launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        activeSession.events.collect { event ->
                            if (observedEventJson.add(event.json)) observedEvents += event
                            when (event) {
                                is TilawaEvent.Position -> {
                                    if (hasNonZeroAudioSample.get()) {
                                        send(positionFeedback(request, event, activeFindings.values.toList()))
                                    }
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
                                                    wordIndex = event.location.word,
                                                )
                                            } else {
                                                activeFindings.remove(event.id)
                                            }
                                        }
                                        else -> activeFindings.remove(event.id)
                                    }
                                    if (hasNonZeroAudioSample.get()) send(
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
                    try {
                        validateChunk(chunk, lastSequence, totalSamples)
                        if (chunk.samples.any { it != 0.0f }) hasNonZeroAudioSample.set(true)
                        // pushAudio is suspendable and runs away from the real-time capture callback.
                        pushedEvents += activeSession.pushAudio(
                            samples = chunk.samples,
                            sampleRate = VerificationAudioContract.SAMPLE_RATE_HZ,
                        )
                        lastSequence = chunk.sequenceNumber
                        totalSamples += chunk.samples.size
                    } finally {
                        // The SDK has consumed this chunk; do not retain user audio in memory.
                        chunk.samples.fill(0.0f)
                    }
                }

                // SDK end() drains inference and returns final events, but does NOT close
                // session.events. Cancel the live collector explicitly, then merge every
                // pushAudio() and end() return value so no terminal event is lost or awaited
                // on an event channel that remains open until dispose().
                val endEvents = activeSession.end()
                eventCollector?.cancelAndJoin()
                eventCollector = null
                eventCollectionFailure?.let { throw it }
                (pushedEvents + endEvents).forEach { event ->
                    if (observedEventJson.add(event.json)) observedEvents += event
                }

                send(
                    terminalAssessment(
                        request = request,
                        events = observedEvents,
                        model = tilawa.modelIdentity,
                        hasUsableAudio = totalSamples > 0L && hasNonZeroAudioSample.get(),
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
                            model = runtime?.modelIdentity ?: UNAVAILABLE_MODEL,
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

    private suspend fun getRuntime(): TilawaSdkGateway = runtimeMutex.withLock {
        runtime?.let { return@withLock it }
        runtimeFactory().also { runtime = it }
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
        require(
            request.passage.expectedWordCount == null ||
                request.passage.start == request.passage.endInclusive,
        ) {
            "An expected word count can only validate a single ayah."
        }
        require(request.passage.referenceChecksumSha256.equals(TilawaLocalAssetBundle.REFERENCE_SHA256, ignoreCase = true)) {
            "Canonical passage reference does not match the pinned Tilawa v6 reference."
        }
    }

    private fun positionFeedback(
        request: VerificationRequest,
        event: TilawaEvent.Position,
        activeFindings: List<ProvisionalFinding>,
    ): VerificationEvent.LiveFeedback {
        val observedWord = event.observed.firstOrNull {
            event.state == "locked" && request.containsWord(it.word)
        }?.word
        val expectedWord = event.expected?.takeIf { request.containsWord(it) }
        val observedLocation = observedWord?.let { AyahCoordinate(it.surah, it.ayah) }
        val expectedLocation = expectedWord?.let { AyahCoordinate(it.surah, it.ayah) }
        val findings = activeFindings.toMutableList()
        if (event.state == "ambiguous" || event.state == "lost") {
            findings += ProvisionalFinding(
                category = StageAFindingCategory.UNCLEAR_ALIGNMENT,
                location = observedLocation ?: expectedLocation,
                audioOffsetMs = event.timeMs,
                wordIndex = observedWord?.word ?: expectedWord?.word,
            )
        }
        return VerificationEvent.LiveFeedback(
            activityId = request.activityId,
            elapsedMs = event.timeMs,
            estimatedCoverage = null,
            currentAyah = observedLocation ?: expectedLocation,
            currentWordIndex = observedWord?.word,
            findings = findings.distinct(),
        )
    }

    private fun terminalAssessment(
        request: VerificationRequest,
        events: List<TilawaEvent>,
        model: ModelIdentity,
        hasUsableAudio: Boolean,
    ): VerificationEvent.TerminalAssessment {
        val positions = events.filterIsInstance<TilawaEvent.Position>().filter { position ->
            position.expected?.let { request.containsWord(it) } == true ||
                position.observed.any { request.containsWord(it.word) }
        }
        val checkers = events.filterIsInstance<TilawaEvent.Checker>()
            .filter { request.containsWord(it.location) }
        // The event channel and pushAudio/end return values are merged and de-duplicated.
        // Their collection order is not guaranteed to be the event-time order.
        val latestCheckers = checkers.groupBy { it.id }.values.map { group ->
            group.sortedBy { it.timeMs }.last()
        }
        val confirmedStageA = latestCheckers.filter {
            it.state == "confirmed" && TilawaStageAFindingMapper.category(it.errorClass) != null
        }
        val unsupportedOrUnknown = events.any { it is TilawaEvent.Other } ||
            positions.any { it.state !in setOf("acquiring", "locked", "ambiguous", "lost") } ||
            latestCheckers.any {
                TilawaStageAFindingMapper.category(it.errorClass) == null ||
                    it.state !in setOf("confirmed", "resolved", "uncertain", "suspected")
            }
        val unresolved = latestCheckers.any { it.state == "uncertain" || it.state == "suspected" }

        // A positive result requires every word index in the exact pinned Tilawa
        // reference to have a locked, expected==observed alignment in this ayah.
        // The final locked position must also reach the reference's final word.
        val expectedWordCount = request.passage.expectedWordCount
        val lockedWordIndexes = buildSet {
            positions.filter { it.state == "locked" }.forEach positionLoop@ { position ->
                val expected = position.expected ?: return@positionLoop
                if (!request.containsWord(expected)) return@positionLoop
                position.observed.forEach candidateLoop@ { candidate ->
                    val word = candidate.word
                    if (word != expected || !request.containsWord(word)) return@candidateLoop
                    // Do not infer skipped intermediate words from a candidate span.
                    // Each reference word must have its own locked observed==expected event.
                    add(word.word)
                }
            }
        }
        val orderedLockedWordIndexes = positions
            .asSequence()
            .filter { it.state == "locked" }
            .sortedBy { it.timeMs }
            .mapNotNull { position ->
                val expected = position.expected ?: return@mapNotNull null
                if (!request.containsWord(expected)) return@mapNotNull null
                if (position.observed.any { it.word == expected && request.containsWord(it.word) }) {
                    expected.word
                } else {
                    null
                }
            }
            .fold(mutableListOf<Int>()) { sequence, wordIndex ->
                if (sequence.lastOrNull() != wordIndex) sequence.add(wordIndex)
                sequence
            }
        // For equal event timestamps, the later item in the SDK's merged sequence wins.
        // This matters when a final "lost" event follows a same-time "locked" event.
        val finalPosition = positions.withIndex()
            .maxWithOrNull(compareBy<IndexedValue<TilawaEvent.Position>> { it.value.timeMs }.thenBy { it.index })
            ?.value
        val reachedFinalExpectedWord = expectedWordCount != null &&
            finalPosition?.takeIf { it.state == "locked" }?.let { position ->
                position.expected?.let { expected ->
                    expected.surah == request.passage.start.surahNumber &&
                        expected.ayah == request.passage.start.ayahNumber &&
                        expected.word == expectedWordCount &&
                        position.observed.any { it.word == expected }
                } == true
            } == true
        val expectedWordSequence = expectedWordCount?.let { (1..it).toList() }
        val completeAyahCoverage = expectedWordCount != null &&
            orderedLockedWordIndexes == expectedWordSequence &&
            (1..expectedWordCount).all { it in lockedWordIndexes } &&
            reachedFinalExpectedWord

        val findings = if (!hasUsableAudio) emptyList() else latestCheckers.mapNotNull { checker ->
            val category = TilawaStageAFindingMapper.category(checker.errorClass)
                ?: return@mapNotNull null
            val certainty = when (checker.state) {
                "confirmed" -> FindingCertainty.CONFIRMED
                "suspected" -> FindingCertainty.SUSPECTED
                "uncertain" -> FindingCertainty.UNCERTAIN
                else -> return@mapNotNull null
            }
            AssessmentFinding(
                category = category,
                location = checker.location.toAyahCoordinate(),
                audioOffsetMs = checker.timeMs,
                evidenceCode = "tilawa:${checker.errorClass}:${checker.state}",
                wordIndex = checker.location.word,
                certainty = certainty,
            )
        }

        // The Android SDK has no explicit positive terminal-completion event.
        // MATCHED is derived only from complete locked word coverage plus final-word
        // evidence; absence of checker warnings alone can never produce MATCHED.
        val outcome = when {
            !hasUsableAudio -> AssessmentOutcome.UNCERTAIN
            unsupportedOrUnknown || unresolved -> AssessmentOutcome.UNCERTAIN
            confirmedStageA.isNotEmpty() -> AssessmentOutcome.MISMATCHED
            completeAyahCoverage -> AssessmentOutcome.MATCHED
            else -> AssessmentOutcome.UNCERTAIN
        }

        val unclearAyahs = if (!hasUsableAudio) emptyList() else buildList {
            positions.filter { it.state == "ambiguous" || it.state == "lost" }.forEach { position ->
                position.expected?.takeIf { request.containsWord(it) }
                    ?.let { add(AyahCoordinate(it.surah, it.ayah)) }
                position.observed.firstOrNull { request.containsWord(it.word) }?.word
                    ?.let { add(AyahCoordinate(it.surah, it.ayah)) }
            }
            latestCheckers.filter { it.state in setOf("uncertain", "suspected") }
                .forEach { add(it.location.toAyahCoordinate()) }
        }.distinct()

        return VerificationEvent.TerminalAssessment(
            RecitationAssessment(
                activityId = request.activityId,
                activityType = request.activityType,
                passage = request.passage,
                outcome = outcome,
                coverage = if (hasUsableAudio) CoverageSummary(
                    estimatedCoverage = expectedWordCount?.let { count ->
                        (lockedWordIndexes.size.toFloat() / count.toFloat()).coerceIn(0.0f, 1.0f)
                    },
                    matchedAyahs = if (outcome == AssessmentOutcome.MATCHED) {
                        listOf(request.passage.start)
                    } else emptyList(),
                    unclearAyahs = unclearAyahs,
                ) else CoverageSummary(null, emptyList(), emptyList()),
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

    private fun VerificationRequest.containsWord(word: dev.tilawa.WordRef): Boolean =
        word.surah == passage.start.surahNumber &&
            word.ayah in passage.start.ayahNumber..passage.endInclusive.ayahNumber

    private fun dev.tilawa.WordRef.toAyahCoordinate() = AyahCoordinate(surah, ayah)

    private companion object {
        const val SDK_VERSION = "3.1.0"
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
