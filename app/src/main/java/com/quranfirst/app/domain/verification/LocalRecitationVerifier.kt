package com.quranfirst.app.domain.verification

import kotlinx.coroutines.flow.Flow

/**
 * SDK-neutral Stage A contract.
 *
 * The verifier emits provisional live feedback followed by one terminal
 * assessment. It has no authority to qualify an activity, update progress,
 * or interact with Focus.
 */
interface LocalRecitationVerifier {
    /**
     * Consumes an ordered stream of mono 16 kHz Float32 PCM chunks.
     *
     * Normal completion must emit zero or more [VerificationEvent.LiveFeedback]
     * events and exactly one [VerificationEvent.TerminalAssessment].
     * Cancellation is propagated; it is not converted into an assessment.
     */
    fun evaluate(
        request: VerificationRequest,
        audio: Flow<AudioChunk>,
    ): Flow<VerificationEvent>
}

/** Fixed audio format at the domain-verifier boundary. */
object VerificationAudioContract {
    const val SAMPLE_RATE_HZ: Int = 16_000
    const val CHANNEL_COUNT: Int = 1
    const val SAMPLE_ENCODING: String = "PCM_FLOAT32_NORMALIZED"
    const val MIN_SAMPLE_VALUE: Float = -1.0f
    const val MAX_SAMPLE_VALUE: Float = 1.0f
}

/**
 * A short-lived audio chunk. The producer transfers ownership of [samples]
 * to the consumer and must not mutate or reuse the array after emission.
 * Chunks are never persisted by this contract.
 */
data class AudioChunk(
    val sequenceNumber: Long,
    val offsetMs: Long,
    val samples: FloatArray,
) {
    init {
        require(sequenceNumber >= 0)
        require(offsetMs >= 0)
        require(samples.isNotEmpty())
        require(
            samples.all {
                it.isFinite() &&
                    it in VerificationAudioContract.MIN_SAMPLE_VALUE..VerificationAudioContract.MAX_SAMPLE_VALUE
            },
        ) { "Audio samples must be finite normalized Float32 values in [-1.0, 1.0]." }
    }
}

data class VerificationRequest(
    val activityId: String,
    val activityType: QuranActivityType,
    val passage: QuranPassageReference,
) {
    init {
        require(activityId.isNotBlank())
    }
}

enum class QuranActivityType {
    TILAWAH,
    MEMORIZATION,
}

enum class RecitationTradition {
    HAFS_AN_ASIM,
}

data class AyahCoordinate(
    val surahNumber: Int,
    val ayahNumber: Int,
) {
    init {
        require(surahNumber in 1..114)
        require(ayahNumber >= 1)
    }
}

/**
 * Inclusive canonical Quran passage identity. Page numbers and UI display
 * strings must be resolved before this reference is created.
 */
data class QuranPassageReference(
    val editionId: String,
    val editionVersion: String,
    val recitationTradition: RecitationTradition,
    val start: AyahCoordinate,
    val endInclusive: AyahCoordinate,
    val canonicalOrderStart: Int,
    val canonicalOrderEndInclusive: Int,
    val referenceChecksumSha256: String,
    /** Exact 1-based word count from the pinned Tilawa v6 reference for a single ayah. */
    val expectedWordCount: Int? = null,
) {
    init {
        require(editionId.isNotBlank())
        require(editionVersion.isNotBlank())
        require(canonicalOrderStart >= 1)
        require(canonicalOrderEndInclusive >= canonicalOrderStart)
        require(referenceChecksumSha256.matches(Regex("^[a-fA-F0-9]{64}$")))
        require(expectedWordCount == null || expectedWordCount > 0)
    }
}

sealed interface VerificationEvent {
    /** A provisional observation; never a qualification or terminal verdict. */
    data class LiveFeedback(
        val activityId: String,
        val elapsedMs: Long,
        val estimatedCoverage: Float?,
        val currentAyah: AyahCoordinate?,
        /** 1-based Quran word index when the SDK exposes a locked observed word. */
        val currentWordIndex: Int? = null,
        val findings: List<ProvisionalFinding>,
    ) : VerificationEvent {
        val isProvisional: Boolean = true

        init {
            require(activityId.isNotBlank())
            require(elapsedMs >= 0)
            require(estimatedCoverage == null || estimatedCoverage in 0.0f..1.0f)
            require(currentWordIndex == null || currentWordIndex >= 1)
        }
    }

    /** The single final verifier assessment for a normally completed stream. */
    data class TerminalAssessment(
        val assessment: RecitationAssessment,
    ) : VerificationEvent
}

data class ProvisionalFinding(
    val category: StageAFindingCategory,
    val location: AyahCoordinate?,
    val audioOffsetMs: Long?,
    /** 1-based Tilawa reference word index; null when the SDK cannot locate a word. */
    val wordIndex: Int? = null,
) {
    init {
        require(audioOffsetMs == null || audioOffsetMs >= 0)
    }
}

data class RecitationAssessment(
    val activityId: String,
    val activityType: QuranActivityType,
    val passage: QuranPassageReference,
    val outcome: AssessmentOutcome,
    val coverage: CoverageSummary,
    val findings: List<AssessmentFinding>,
    val inputQuality: AudioInputQuality,
    val model: ModelIdentity,
    val evaluatedAtEpochMs: Long,
) {
    init {
        require(activityId.isNotBlank())
        require(evaluatedAtEpochMs >= 0)
    }
}

enum class AssessmentOutcome {
    MATCHED,
    MISMATCHED,
    UNCERTAIN,
    TECHNICAL_FAILURE,
}

data class CoverageSummary(
    val estimatedCoverage: Float?,
    val matchedAyahs: List<AyahCoordinate>,
    val unclearAyahs: List<AyahCoordinate>,
) {
    init {
        require(estimatedCoverage == null || estimatedCoverage in 0.0f..1.0f)
    }
}

data class AssessmentFinding(
    val category: StageAFindingCategory,
    val location: AyahCoordinate?,
    val audioOffsetMs: Long?,
    val evidenceCode: String,
    /** 1-based word position in the pinned Tilawa reference for this ayah. */
    val wordIndex: Int? = null,
    /** Confirmed findings are distinct from SDK suspicions and uncertain candidates. */
    val certainty: FindingCertainty = FindingCertainty.CONFIRMED,
) {
    init {
        require(audioOffsetMs == null || audioOffsetMs >= 0)
        require(evidenceCode.isNotBlank())
        require(wordIndex == null || wordIndex >= 1)
    }
}

enum class FindingCertainty {
    CONFIRMED,
    SUSPECTED,
    UNCERTAIN,
}

/** Stage A content/sequence observations only; no pronunciation/tajwid labels. */
enum class StageAFindingCategory {
    POSSIBLE_OMISSION,
    POSSIBLE_SUBSTITUTION,
    POSSIBLE_INSERTION,
    POSSIBLE_REPETITION,
    UNCLEAR_ALIGNMENT,
}

data class AudioInputQuality(
    val status: AudioInputQualityStatus,
    val flags: Set<AudioInputQualityFlag>,
)

enum class AudioInputQualityStatus {
    USABLE,
    UNUSABLE,
    UNKNOWN,
}

enum class AudioInputQualityFlag {
    SILENCE,
    CLIPPING,
    LOW_LEVEL,
    SEVERE_NOISE,
    INTERRUPTED,
    UNSUPPORTED_FORMAT,
}

data class ModelIdentity(
    val modelId: String,
    val modelVersion: String,
    val runtimeId: String,
    val runtimeVersion: String,
    val assetChecksumSha256: String?,
) {
    init {
        require(modelId.isNotBlank())
        require(modelVersion.isNotBlank())
        require(runtimeId.isNotBlank())
        require(runtimeVersion.isNotBlank())
    }
}

/**
 * Application-owned policy boundary. It accepts terminal assessments only;
 * provisional live feedback has a different type and cannot be passed here.
 */
fun interface RecitationQualificationPolicy {
    fun evaluate(
        assessment: RecitationAssessment,
        activityType: QuranActivityType,
    ): QualificationDecision
}

data class QualificationDecision(
    val activityId: String,
    val status: QualificationStatus,
    val reasonCodes: List<String>,
    val policyVersion: String,
) {
    init {
        require(activityId.isNotBlank())
        require(policyVersion.isNotBlank())
    }
}

enum class QualificationStatus {
    QUALIFIED,
    NOT_QUALIFIED,
    UNCERTAIN,
    TECHNICAL_FAILURE,
}
