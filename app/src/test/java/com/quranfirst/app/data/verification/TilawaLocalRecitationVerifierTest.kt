package com.quranfirst.app.data.verification

import com.quranfirst.app.domain.verification.AssessmentOutcome
import com.quranfirst.app.domain.verification.AudioChunk
import com.quranfirst.app.domain.verification.AyahCoordinate
import com.quranfirst.app.domain.verification.FindingCertainty
import com.quranfirst.app.domain.verification.ModelIdentity
import com.quranfirst.app.domain.verification.QuranActivityType
import com.quranfirst.app.domain.verification.QuranPassageReference
import com.quranfirst.app.domain.verification.RecitationTradition
import com.quranfirst.app.domain.verification.VerificationEvent
import com.quranfirst.app.domain.verification.VerificationRequest
import dev.tilawa.TilawaEvent
import dev.tilawa.WordRef
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TilawaLocalRecitationVerifierTest {

    @Test
    fun bothActivityTypesUsePassageScopedSdkSessionAndKeepProductActivityType() = runBlocking {
        listOf(QuranActivityType.TILAWAH, QuranActivityType.MEMORIZATION).forEach { activityType ->
            val session = FakeSession()
            val gateway = FakeGateway(session)
            val verifier = TilawaLocalRecitationVerifier { gateway }

            val events = verifier.evaluate(request(activityType), flowOf(audioChunk())).toList()
            val assessment = terminal(events)

            assertEquals(passage(), gateway.startedPassage)
            assertEquals(activityType, assessment.activityType)
            assertEquals(AssessmentOutcome.UNCERTAIN, assessment.outcome)
            assertEquals(1, terminalCount(events))
            verifier.dispose()
        }
    }

    @Test
    fun crossSurahPassageIsRejectedBeforeSdkRuntimeIsCreated() = runBlocking {
        var factoryCalls = 0
        val verifier = TilawaLocalRecitationVerifier {
            factoryCalls += 1
            FakeGateway(FakeSession())
        }
        val crossSurah = request().copy(
            passage = passage().copy(
                endInclusive = AyahCoordinate(2, 1),
                canonicalOrderEndInclusive = 8,
            ),
        )

        val events = verifier.evaluate(crossSurah, flowOf(audioChunk())).toList()

        assertEquals(0, factoryCalls)
        assertEquals(AssessmentOutcome.TECHNICAL_FAILURE, terminal(events).outcome)
        assertEquals(1, terminalCount(events))
    }

    @Test
    fun multiAyahPassageCannotUseSingleAyahWordCountToProduceMatched() = runBlocking {
        var factoryCalls = 0
        val verifier = TilawaLocalRecitationVerifier {
            factoryCalls += 1
            FakeGateway(FakeSession())
        }
        val invalidPassage = passage().copy(expectedWordCount = 3)

        val events = verifier.evaluate(
            request(passageReference = invalidPassage),
            emptyFlow(),
        ).toList()

        assertEquals(0, factoryCalls)
        assertEquals(AssessmentOutcome.TECHNICAL_FAILURE, terminal(events).outcome)
        assertEquals(1, terminalCount(events))
    }

    @Test
    fun outOfOrderLockedWordCoverageCannotProduceMatched() = runBlocking {
        val singleAyah = passage().copy(
            start = AyahCoordinate(1, 1),
            endInclusive = AyahCoordinate(1, 1),
            canonicalOrderStart = 1,
            canonicalOrderEndInclusive = 1,
            expectedWordCount = 3,
        )
        val session = FakeSession(
            streamEvents = listOf(
                positionEvent(wordIndex = 1, ayahNumber = 1, timeMs = 101),
                positionEvent(wordIndex = 3, ayahNumber = 1, timeMs = 102),
                positionEvent(wordIndex = 2, ayahNumber = 1, timeMs = 103),
                positionEvent(wordIndex = 3, ayahNumber = 1, timeMs = 104),
            ),
        )
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(
            request(passageReference = singleAyah),
            flowOf(audioChunk()),
        ).toList()
        val assessment = terminal(events)

        assertEquals(AssessmentOutcome.UNCERTAIN, assessment.outcome)
        assertTrue(assessment.coverage.matchedAyahs.isEmpty())
        assertEquals(1.0f, assessment.coverage.estimatedCoverage)
        verifier.dispose()
    }

    @Test
    fun latestCheckerIsSelectedByEventTimeNotMergeArrivalOrder() = runBlocking {
        val laterResolved = checker(
            state = "resolved",
            id = "same-checker",
            timeMs = 200,
            json = """{"type":"checker","id":"same-checker","state":"resolved"}""",
        )
        val staleConfirmed = checker(
            state = "confirmed",
            id = "same-checker",
            timeMs = 100,
            json = """{"type":"checker","id":"same-checker","state":"confirmed"}""",
        )
        val session = FakeSession(
            streamEvents = listOf(laterResolved),
            endEvents = listOf(staleConfirmed),
        )
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request(), flowOf(audioChunk())).toList()
        val assessment = terminal(events)

        assertEquals(AssessmentOutcome.UNCERTAIN, assessment.outcome)
        assertTrue(assessment.findings.isEmpty())
        verifier.dispose()
    }

    @Test
    fun consumedAudioChunkIsClearedAfterSdkPush() = runBlocking {
        val chunk = audioChunk()
        val session = FakeSession()
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        verifier.evaluate(request(), flowOf(chunk)).toList()

        assertTrue(chunk.samples.all { it == 0.0f })
        verifier.dispose()
    }

    @Test
    fun completeLockedCoverageOfEveryPinnedAyahWordCanProduceMatched() = runBlocking {
        val singleAyah = passage().copy(
            start = AyahCoordinate(1, 1),
            endInclusive = AyahCoordinate(1, 1),
            canonicalOrderStart = 1,
            canonicalOrderEndInclusive = 1,
            expectedWordCount = 3,
        )
        val session = FakeSession(
            streamEvents = (1..3).map { positionEvent(wordIndex = it, ayahNumber = 1) },
        )
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request().copy(passage = singleAyah), flowOf(audioChunk())).toList()
        val assessment = terminal(events)

        assertEquals(AssessmentOutcome.MATCHED, assessment.outcome)
        assertEquals(listOf(AyahCoordinate(1, 1)), assessment.coverage.matchedAyahs)
        assertEquals(1.0f, assessment.coverage.estimatedCoverage)
        verifier.dispose()
    }

    @Test
    fun candidateSpanCannotFillAnUnobservedIntermediateWord() = runBlocking {
        val singleAyah = passage().copy(
            start = AyahCoordinate(1, 1),
            endInclusive = AyahCoordinate(1, 1),
            canonicalOrderStart = 1,
            canonicalOrderEndInclusive = 1,
            expectedWordCount = 3,
        )
        val session = FakeSession(
            streamEvents = listOf(
                positionEvent(wordIndex = 1, ayahNumber = 1),
                positionEvent(
                    wordIndex = 3,
                    ayahNumber = 1,
                    spanStartWord = 1,
                    spanEndWord = 3,
                ),
            ),
        )
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request().copy(passage = singleAyah), flowOf(audioChunk())).toList()

        assertEquals(AssessmentOutcome.UNCERTAIN, terminal(events).outcome)
        assertEquals(2f / 3f, terminal(events).coverage.estimatedCoverage!!, 0.0001f)
        verifier.dispose()
    }

    @Test
    fun lostFinalPositionCannotProduceMatchedEvenAfterEveryWordWasSeen() = runBlocking {
        val singleAyah = passage().copy(
            start = AyahCoordinate(1, 1),
            endInclusive = AyahCoordinate(1, 1),
            canonicalOrderStart = 1,
            canonicalOrderEndInclusive = 1,
            expectedWordCount = 3,
        )
        val session = FakeSession(
            streamEvents = (1..3).map { positionEvent(wordIndex = it, ayahNumber = 1) } +
                positionEvent(wordIndex = 3, ayahNumber = 1, state = "lost"),
        )
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request().copy(passage = singleAyah), flowOf(audioChunk())).toList()

        assertEquals(AssessmentOutcome.UNCERTAIN, terminal(events).outcome)
        assertTrue(terminal(events).coverage.matchedAyahs.isEmpty())
        verifier.dispose()
    }

    @Test
    fun observedWordMustMatchExpectedWordBeforeItCountsAsCoverage() = runBlocking {
        val singleAyah = passage().copy(
            start = AyahCoordinate(1, 1),
            endInclusive = AyahCoordinate(1, 1),
            canonicalOrderStart = 1,
            canonicalOrderEndInclusive = 1,
            expectedWordCount = 3,
        )
        val session = FakeSession(
            streamEvents = listOf(
                positionEvent(wordIndex = 1, ayahNumber = 1),
                positionEvent(wordIndex = 2, ayahNumber = 1, expectedWordIndex = 3),
                positionEvent(wordIndex = 3, ayahNumber = 1),
            ),
        )
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request().copy(passage = singleAyah), flowOf(audioChunk())).toList()

        assertEquals(AssessmentOutcome.UNCERTAIN, terminal(events).outcome)
        assertTrue(terminal(events).coverage.matchedAyahs.isEmpty())
        verifier.dispose()
    }

    @Test
    fun partialLockedWordCoverageNeverProducesMatched() = runBlocking {
        val singleAyah = passage().copy(
            start = AyahCoordinate(1, 1),
            endInclusive = AyahCoordinate(1, 1),
            canonicalOrderStart = 1,
            canonicalOrderEndInclusive = 1,
            expectedWordCount = 3,
        )
        val session = FakeSession(
            streamEvents = listOf(
                positionEvent(wordIndex = 1, ayahNumber = 1),
                positionEvent(wordIndex = 2, ayahNumber = 1),
            ),
        )
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request().copy(passage = singleAyah), flowOf(audioChunk())).toList()
        val assessment = terminal(events)

        assertEquals(AssessmentOutcome.UNCERTAIN, assessment.outcome)
        assertTrue(assessment.coverage.matchedAyahs.isEmpty())
        assertEquals(2f / 3f, assessment.coverage.estimatedCoverage!!, 0.0001f)
        verifier.dispose()
    }

    @Test
    fun emptyAudioAndNoSdkEvidenceRemainUncertainNotMatched() = runBlocking {
        val session = FakeSession()
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request(), emptyFlow()).toList()

        assertEquals(AssessmentOutcome.UNCERTAIN, terminal(events).outcome)
        assertEquals(1, terminalCount(events))
        assertEquals(1, session.endCalls)
        assertEquals(1, session.disposeCalls)
        verifier.dispose()
    }

    @Test
    fun emptyOrSilentAudioCannotProduceMatchedFromSdkPositionEvents() = runBlocking {
        val singleAyah = passage().copy(
            start = AyahCoordinate(1, 1),
            endInclusive = AyahCoordinate(1, 1),
            canonicalOrderStart = 1,
            canonicalOrderEndInclusive = 1,
            expectedWordCount = 3,
        )
        val completePositions = (1..3).map { positionEvent(wordIndex = it, ayahNumber = 1) }
        val inputs = listOf(
            emptyFlow<AudioChunk>(),
            flowOf(audioChunk().copy(samples = FloatArray(160))),
        )

        inputs.forEach { audio ->
            val session = FakeSession(endEvents = completePositions)
            val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

            val events = verifier.evaluate(request(passageReference = singleAyah), audio).toList()
            val assessment = terminal(events)

            assertEquals(AssessmentOutcome.UNCERTAIN, assessment.outcome)
            assertNull(assessment.coverage.estimatedCoverage)
            assertTrue(assessment.coverage.matchedAyahs.isEmpty())
            assertTrue(assessment.findings.isEmpty())
            assertFalse(events.any { it is VerificationEvent.LiveFeedback })
            assertEquals(1, terminalCount(events))
            verifier.dispose()
        }
    }

    @Test
    fun unknownPositionStateCannotProduceMatchedDespiteCompleteWordCoverage() = runBlocking {
        val singleAyah = passage().copy(
            start = AyahCoordinate(1, 1),
            endInclusive = AyahCoordinate(1, 1),
            canonicalOrderStart = 1,
            canonicalOrderEndInclusive = 1,
            expectedWordCount = 3,
        )
        val session = FakeSession(
            streamEvents = (1..3).map { positionEvent(wordIndex = it, ayahNumber = 1) } +
                positionEvent(wordIndex = 3, ayahNumber = 1, state = "future_state"),
        )
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(
            request(passageReference = singleAyah),
            flowOf(audioChunk()),
        ).toList()

        assertEquals(AssessmentOutcome.UNCERTAIN, terminal(events).outcome)
        assertTrue(terminal(events).coverage.matchedAyahs.isEmpty())
        assertEquals(1, terminalCount(events))
        verifier.dispose()
    }

    @Test
    fun confirmedInPassageCheckerProducesMismatchAndEndDuplicateIsDeduplicated() = runBlocking {
        val finding = checker(json = """{"type":"checker","id":"c1","state":"confirmed"}""")
        val session = FakeSession(
            streamEvents = listOf(finding),
            endEvents = listOf(finding, finding),
        )
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request(), flowOf(audioChunk())).toList()
        val assessment = terminal(events)

        assertEquals(AssessmentOutcome.MISMATCHED, assessment.outcome)
        assertEquals(1, assessment.findings.size)
        assertEquals(1, terminalCount(events))
        verifier.dispose()
    }

    @Test
    fun suspectedCheckerRetainsExactWordIndexWithoutClaimingConfirmedError() = runBlocking {
        val session = FakeSession(
            endEvents = listOf(
                checker(
                    state = "suspected",
                    location = WordRef(1, 2, 3),
                    id = "suspected-word-3",
                    json = """{"type":"checker","id":"suspected-word-3","state":"suspected"}""",
                ),
            ),
        )
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val assessment = terminal(verifier.evaluate(request(), emptyFlow()).toList())

        assertEquals(AssessmentOutcome.UNCERTAIN, assessment.outcome)
        assertEquals(1, assessment.findings.size)
        assertEquals(3, assessment.findings.single().wordIndex)
        assertEquals(FindingCertainty.SUSPECTED, assessment.findings.single().certainty)
        verifier.dispose()
    }

    @Test
    fun checkerOutsideRequestedPassageCannotAffectAssessment() = runBlocking {
        val outside = checker(
            location = WordRef(surah = 1, ayah = 4, word = 1),
            json = """{"type":"checker","id":"outside","state":"confirmed"}""",
        )
        val session = FakeSession(endEvents = listOf(outside))
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request(), emptyFlow()).toList()
        val assessment = terminal(events)

        assertEquals(AssessmentOutcome.UNCERTAIN, assessment.outcome)
        assertTrue(assessment.findings.isEmpty())
        assertTrue(assessment.coverage.unclearAyahs.isEmpty())
        verifier.dispose()
    }

    @Test
    fun unknownEventAndUnknownCheckerStateForceUncertainEvenWithConfirmedFinding() = runBlocking {
        val confirmed = checker(json = """{"type":"checker","id":"known","state":"confirmed"}""")
        val unknown = TilawaEvent.Other("future_event", """{"type":"future_event"}""")
        val session = FakeSession(endEvents = listOf(confirmed, unknown))
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request(), emptyFlow()).toList()

        assertEquals(AssessmentOutcome.UNCERTAIN, terminal(events).outcome)
        assertEquals(1, terminalCount(events))
        verifier.dispose()

        val unknownStateSession = FakeSession(
            endEvents = listOf(
                checker(
                    state = "future_state",
                    json = """{"type":"checker","id":"unknown-state","state":"future_state"}""",
                ),
            ),
        )
        val unknownStateVerifier = TilawaLocalRecitationVerifier { FakeGateway(unknownStateSession) }
        val unknownStateEvents = unknownStateVerifier.evaluate(request(), emptyFlow()).toList()

        assertEquals(AssessmentOutcome.UNCERTAIN, terminal(unknownStateEvents).outcome)
        assertEquals(1, terminalCount(unknownStateEvents))
        unknownStateVerifier.dispose()
    }

    @Test
    fun sdkPushFailureAndEventStreamFailureBecomeTechnicalFailure() = runBlocking {
        val pushFailureSession = FakeSession(pushFailure = IllegalStateException("SDK push failed"))
        val pushVerifier = TilawaLocalRecitationVerifier { FakeGateway(pushFailureSession) }
        val pushEvents = pushVerifier.evaluate(request(), flowOf(audioChunk())).toList()

        assertEquals(AssessmentOutcome.TECHNICAL_FAILURE, terminal(pushEvents).outcome)
        assertEquals(1, terminalCount(pushEvents))
        pushVerifier.dispose()

        val brokenEvents = flow<TilawaEvent> {
            throw IllegalStateException("SDK event stream failed")
        }
        val streamFailureSession = FakeSession(eventFlow = brokenEvents)
        val streamVerifier = TilawaLocalRecitationVerifier { FakeGateway(streamFailureSession) }
        val streamEvents = streamVerifier.evaluate(request(), emptyFlow()).toList()

        assertEquals(AssessmentOutcome.TECHNICAL_FAILURE, terminal(streamEvents).outcome)
        assertEquals(1, terminalCount(streamEvents))
        streamVerifier.dispose()
    }

    @Test
    fun discontinuousAudioOffsetBecomesTechnicalFailure() = runBlocking {
        val session = FakeSession()
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }
        val audio = flowOf(
            audioChunk(sequence = 0, offsetMs = 0),
            audioChunk(sequence = 1, offsetMs = 0),
        )

        val events = verifier.evaluate(request(), audio).toList()

        assertEquals(AssessmentOutcome.TECHNICAL_FAILURE, terminal(events).outcome)
        assertEquals(1, terminalCount(events))
        verifier.dispose()
    }

    @Test
    fun sdkEndFailureBecomesOneTechnicalTerminalAssessment() = runBlocking {
        val session = FakeSession(endFailure = IllegalStateException("SDK end failed"))
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request(), emptyFlow()).toList()

        assertEquals(AssessmentOutcome.TECHNICAL_FAILURE, terminal(events).outcome)
        assertEquals(1, terminalCount(events))
        assertEquals(1, session.disposeCalls)
        verifier.dispose()
    }

    @Test
    fun nonIncreasingAudioSequenceBecomesTechnicalFailure() = runBlocking {
        val session = FakeSession()
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }
        val audio = flowOf(
            audioChunk(sequence = 2, offsetMs = 0),
            audioChunk(sequence = 2, offsetMs = 10),
        )

        val events = verifier.evaluate(request(), audio).toList()

        assertEquals(AssessmentOutcome.TECHNICAL_FAILURE, terminal(events).outcome)
        assertEquals(1, terminalCount(events))
        verifier.dispose()
    }

    @Test
    fun cancellationPropagatesWithoutTerminalAssessmentAndDisposesSession() = runBlocking {
        val pushStarted = CompletableDeferred<Unit>()
        val session = FakeSession(
            onPush = {
                pushStarted.complete(Unit)
                awaitCancellation()
            },
        )
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }
        val collected = mutableListOf<VerificationEvent>()
        val job = launch {
            verifier.evaluate(request(), flowOf(audioChunk())).toList(collected)
        }

        pushStarted.await()
        job.cancelAndJoin()

        assertFalse(collected.any { it is VerificationEvent.TerminalAssessment })
        assertEquals(1, session.disposeCalls)
        verifier.dispose()
    }

    @Test
    fun liveEventsStayBeforeExactlyOneTerminalAssessment() = runBlocking {
        val position = positionEvent()
        val possibleMistake = checker(
            state = "suspected",
            json = """{"type":"checker","id":"live","state":"suspected"}""",
        )
        val session = FakeSession(streamEvents = listOf(position, possibleMistake))
        val verifier = TilawaLocalRecitationVerifier { FakeGateway(session) }

        val events = verifier.evaluate(request(), flowOf(audioChunk())).toList()
        val terminalIndex = events.indexOfFirst { it is VerificationEvent.TerminalAssessment }

        assertTrue(terminalIndex >= 0)
        assertTrue(events.take(terminalIndex).all { it is VerificationEvent.LiveFeedback })
        assertEquals(1, terminalCount(events))
        assertTrue(events.drop(terminalIndex + 1).isEmpty())
        assertNull(terminal(events).coverage.estimatedCoverage)
        verifier.dispose()
    }

    private fun request(
        activityType: QuranActivityType = QuranActivityType.TILAWAH,
        passageReference: QuranPassageReference = passage(),
    ) = VerificationRequest(
        activityId = "activity-test",
        activityType = activityType,
        passage = passageReference,
    )

    private fun passage() = QuranPassageReference(
        editionId = "test-edition",
        editionVersion = "1",
        recitationTradition = RecitationTradition.HAFS_AN_ASIM,
        start = AyahCoordinate(1, 1),
        endInclusive = AyahCoordinate(1, 3),
        canonicalOrderStart = 1,
        canonicalOrderEndInclusive = 3,
        referenceChecksumSha256 = TilawaLocalAssetBundle.REFERENCE_SHA256,
    )

    private fun audioChunk(sequence: Long = 0, offsetMs: Long = 0) =
        AudioChunk(sequenceNumber = sequence, offsetMs = offsetMs, samples = FloatArray(160) { 0.01f })

    private fun terminal(events: List<VerificationEvent>) =
        events.filterIsInstance<VerificationEvent.TerminalAssessment>().single().assessment

    private fun terminalCount(events: List<VerificationEvent>) =
        events.count { it is VerificationEvent.TerminalAssessment }

    private fun checker(
        state: String = "confirmed",
        errorClass: String = "wrong_word",
        location: WordRef = WordRef(1, 2, 1),
        id: String = "checker-1",
        timeMs: Long = 100,
        json: String = """{"type":"checker","id":"$id","state":"$state"}""",
    ) = TilawaEvent.Checker(
        id = id,
        timeMs = timeMs,
        state = state,
        errorClass = errorClass,
        location = location,
        expected = null,
        observed = null,
        confidence = 0.9,
        occurrence = 1,
        due = false,
        json = json,
    )

    private fun positionEvent(
        wordIndex: Int = 1,
        ayahNumber: Int = 2,
        expectedWordIndex: Int = wordIndex,
        state: String = "locked",
        spanStartWord: Int = wordIndex,
        spanEndWord: Int = wordIndex,
        timeMs: Long = 100L + wordIndex,
    ): TilawaEvent.Position {
        val word = WordRef(1, ayahNumber, wordIndex)
        val expected = WordRef(1, ayahNumber, expectedWordIndex)
        val candidate = TilawaEvent.Candidate(
            word = word,
            spanStart = WordRef(1, ayahNumber, spanStartWord),
            spanEnd = WordRef(1, ayahNumber, spanEndWord),
            confidence = 0.9,
            cost = 0.1,
            per = 0.1,
            prefix = null,
        )
        return TilawaEvent.Position(
            timeMs = timeMs,
            referenceVersion = "ref-v6-45",
            state = state,
            expected = expected,
            observed = listOf(candidate),
            hold = null,
            relocated = null,
            spanHold = false,
            withdrawn = emptyList(),
            hypotheses = emptyList(),
            json = """{"type":"position","state":"$state","word":$wordIndex}""",
        )
    }

    private class FakeGateway(
        private val session: FakeSession,
    ) : TilawaSdkGateway {
        override val modelIdentity = ModelIdentity(
            modelId = "fake-model",
            modelVersion = "test",
            runtimeId = "fake-runtime",
            runtimeVersion = "test",
            assetChecksumSha256 = null,
        )
        var startedPassage: QuranPassageReference? = null
        var disposeCalls = 0

        override suspend fun startPassageEvaluation(passage: QuranPassageReference): TilawaSdkSession {
            startedPassage = passage
            return session
        }

        override suspend fun dispose() {
            disposeCalls += 1
        }
    }

    private class FakeSession(
        private val streamEvents: List<TilawaEvent> = emptyList(),
        private val endEvents: List<TilawaEvent> = emptyList(),
        private val pushFailure: Exception? = null,
        private val endFailure: Exception? = null,
        private val eventFlow: Flow<TilawaEvent>? = null,
        private val onPush: suspend () -> Unit = {},
    ) : TilawaSdkSession {
        private val channel = Channel<TilawaEvent>(Channel.UNLIMITED)
        override val events: Flow<TilawaEvent> = eventFlow ?: channel.receiveAsFlow()
        var endCalls = 0
        var disposeCalls = 0

        override suspend fun pushAudio(samples: FloatArray, sampleRate: Int): List<TilawaEvent> {
            onPush()
            streamEvents.forEach { channel.send(it) }
            pushFailure?.let { throw it }
            return streamEvents
        }

        override suspend fun end(): List<TilawaEvent> {
            endCalls += 1
            endFailure?.let { throw it }
            endEvents.forEach { channel.send(it) }
            // Match TilawaSession: end() returns final events but does not close events.
            return endEvents
        }

        override fun dispose() {
            disposeCalls += 1
            channel.close()
        }
    }
}
