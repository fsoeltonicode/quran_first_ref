package com.quranfirst.app.application.verification

import com.quranfirst.app.domain.verification.AudioChunk
import com.quranfirst.app.domain.verification.AyahCoordinate
import com.quranfirst.app.domain.verification.LocalRecitationVerifier
import com.quranfirst.app.domain.verification.QuranActivityType
import com.quranfirst.app.domain.verification.QuranPassageReference
import com.quranfirst.app.domain.verification.RecitationAssessment
import com.quranfirst.app.domain.verification.RecitationTradition
import com.quranfirst.app.domain.verification.VerificationEvent
import com.quranfirst.app.domain.verification.VerificationRequest
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch

/** Platform-neutral chunk exchanged between the application coordinator and Android capture. */
internal data class MicrophoneAudioChunk(
    val sequenceNumber: Long,
    val offsetMs: Long,
    val samples: FloatArray,
)

/** App-owned boundary; Android implements it without exposing platform types to this layer. */
internal interface MicrophoneAudioSource {
    fun capture(): kotlinx.coroutines.flow.Flow<MicrophoneAudioChunk>
    fun stop()
}

internal sealed interface TilawaRecordingState {
    data object Idle : TilawaRecordingState
    data class Starting(val surah: Int, val ayah: Int) : TilawaRecordingState
    data class Listening(
        val surah: Int,
        val ayah: Int,
        val elapsedMs: Long = 0L,
    ) : TilawaRecordingState
    data class Recording(
        val surah: Int,
        val ayah: Int,
        val elapsedMs: Long = 0L,
        val currentAyah: Int? = null,
        val currentWordIndex: Int? = null,
        val provisionalFindingCount: Int = 0,
    ) : TilawaRecordingState
    data class Processing(val surah: Int, val ayah: Int, val autoDetected: Boolean = false) : TilawaRecordingState
    data class Cancelled(val surah: Int, val ayah: Int) : TilawaRecordingState
    data class Completed(
        val surah: Int,
        val ayah: Int,
        val assessment: RecitationAssessment,
        val autoDetected: Boolean = false,
    ) : TilawaRecordingState
    data class Failed(val message: String) : TilawaRecordingState
}

/**
 * Application coordinator for explicit user recording.
 *
 * It joins the app-owned microphone contract to the SDK-neutral verifier.
 * This layer knows neither Android APIs nor concrete data/platform adapters.
 */
internal class TilawaRecordingController(
    private val verifier: LocalRecitationVerifier,
    private val audioSourceFactory: (() -> Unit, (Long) -> Unit) -> MicrophoneAudioSource,
    private val referenceChecksumSha256: String,
    private val disposeVerifier: suspend () -> Unit,
    private val onStateChanged: (TilawaRecordingState) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recordingJob: Job? = null
    private var audioSource: MicrophoneAudioSource? = null
    @Volatile private var currentState: TilawaRecordingState = TilawaRecordingState.Idle

    /**
     * One user attempt evaluates exactly one ayah. The caller passes the
     * canonical order index for that ayah, not the surah's first ayah.
     */
    fun start(surah: Int, ayahNumber: Int, canonicalAyahOrder: Int, expectedWordCount: Int) {
        if (recordingJob?.isActive == true) return
        if (surah !in 1..114 || ayahNumber < 1 || canonicalAyahOrder < 1 || expectedWordCount < 1) {
            publish(TilawaRecordingState.Failed("Data ayat belum siap untuk diperiksa."))
            return
        }

        val request = runCatching {
            createRequest(surah, ayahNumber, canonicalAyahOrder, expectedWordCount)
        }.getOrElse {
            publish(TilawaRecordingState.Failed("Referensi ayat tidak dapat disiapkan."))
            return
        }
        publish(TilawaRecordingState.Starting(surah, ayahNumber))

        val source = audioSourceFactory(
            { publish(TilawaRecordingState.Listening(surah, ayahNumber)) },
            { elapsed ->
                val state = currentState
                when (state) {
                    is TilawaRecordingState.Listening -> publish(state.copy(elapsedMs = elapsed))
                    is TilawaRecordingState.Recording -> publish(state.copy(elapsedMs = elapsed))
                    else -> Unit
                }
            },
        )
        audioSource = source

        recordingJob = scope.launch {
            val activityDetector = RecitationActivityDetector()
            val autoEndDetected = AtomicBoolean(false)
            try {
                val audio = source.capture().transform { chunk ->
                    val state = currentState
                    val currentWord = (state as? TilawaRecordingState.Recording)?.currentWordIndex
                    when (
                        activityDetector.accept(
                            samples = chunk.samples,
                            offsetMs = chunk.offsetMs,
                            currentWordIndex = currentWord,
                            expectedWordCount = expectedWordCount,
                        )
                    ) {
                        RecitationActivityDetector.Signal.SPEECH_STARTED -> {
                            if (state is TilawaRecordingState.Listening) {
                                publish(
                                    TilawaRecordingState.Recording(
                                        surah = surah,
                                        ayah = ayahNumber,
                                        elapsedMs = state.elapsedMs,
                                    ),
                                )
                            }
                        }
                        RecitationActivityDetector.Signal.AYAH_END_DETECTED -> {
                            autoEndDetected.set(true)
                            publish(
                                TilawaRecordingState.Processing(
                                    surah = surah,
                                    ayah = ayahNumber,
                                    autoDetected = true,
                                ),
                            )
                            source.stop()
                        }
                        RecitationActivityDetector.Signal.NONE -> Unit
                    }
                    emit(
                        AudioChunk(
                            sequenceNumber = chunk.sequenceNumber,
                            offsetMs = chunk.offsetMs,
                            samples = chunk.samples,
                        ),
                    )
                }
                verifier.evaluate(request, audio).collect { event ->
                    when (event) {
                        is VerificationEvent.LiveFeedback -> {
                            val state = currentState
                            when (state) {
                                is TilawaRecordingState.Recording -> publish(
                                    state.copy(
                                        elapsedMs = event.elapsedMs,
                                        currentAyah = event.currentAyah?.ayahNumber,
                                        currentWordIndex = event.currentWordIndex,
                                        provisionalFindingCount = event.findings.size,
                                    ),
                                )
                                is TilawaRecordingState.Listening -> {
                                    if (event.currentWordIndex != null) {
                                        activityDetector.markSpeechStarted(event.elapsedMs)
                                        publish(
                                            TilawaRecordingState.Recording(
                                                surah = surah,
                                                ayah = ayahNumber,
                                                elapsedMs = event.elapsedMs,
                                                currentAyah = event.currentAyah?.ayahNumber,
                                                currentWordIndex = event.currentWordIndex,
                                                provisionalFindingCount = event.findings.size,
                                            ),
                                        )
                                    }
                                }
                                else -> Unit
                            }
                        }
                        is VerificationEvent.TerminalAssessment -> {
                            publish(
                                TilawaRecordingState.Completed(
                                    surah = surah,
                                    ayah = ayahNumber,
                                    assessment = event.assessment,
                                    autoDetected = autoEndDetected.get(),
                                ),
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                publish(TilawaRecordingState.Failed(failure.userFacingMessage()))
            } finally {
                source.stop()
                if (audioSource === source) audioSource = null
                recordingJob = null
            }
        }
    }

    /**
     * Interrupts an active capture because the Activity is leaving the foreground.
     * Unlike [stop], this cancels evaluation and must not produce a terminal assessment.
     * Processing after an explicit user stop is allowed to finish.
     */
    fun interrupt() {
        val state = currentState
        val passage = when (state) {
            is TilawaRecordingState.Starting -> state.surah to state.ayah
            is TilawaRecordingState.Listening -> state.surah to state.ayah
            is TilawaRecordingState.Recording -> state.surah to state.ayah
            else -> return
        }
        publish(TilawaRecordingState.Cancelled(passage.first, passage.second))
        audioSource?.stop()
        recordingJob?.cancel()
    }

    /** Ends capture normally; verifier then calls TilawaSession.end(). */
    fun stop() {
        val state = currentState
        val surah = when (state) {
            is TilawaRecordingState.Recording -> state.surah to state.ayah
            is TilawaRecordingState.Listening -> state.surah to state.ayah
            is TilawaRecordingState.Starting -> state.surah to state.ayah
            else -> return
        }
        publish(TilawaRecordingState.Processing(surah.first, surah.second))
        audioSource?.stop()
    }

    fun preparationFailed(message: String) {
        publish(TilawaRecordingState.Failed(message))
    }

    fun permissionDenied() {
        publish(TilawaRecordingState.Failed("Izin mikrofon ditolak. Izinkan mikrofon untuk memeriksa bacaan."))
    }

    fun isBusy(): Boolean = recordingJob?.isActive == true

    fun close() {
        audioSource?.stop()
        recordingJob?.cancel()
        scope.launch(NonCancellable) {
            runCatching { disposeVerifier() }
        }
        scope.cancel()
    }

    private fun createRequest(
        surah: Int,
        ayahNumber: Int,
        canonicalAyahOrder: Int,
        expectedWordCount: Int,
    ): VerificationRequest {
        val passage = QuranPassageReference(
            editionId = "tanzil-uthmani-tilawa-ref-v6-45",
            editionVersion = "ref-v6-45",
            recitationTradition = RecitationTradition.HAFS_AN_ASIM,
            start = AyahCoordinate(surah, ayahNumber),
            endInclusive = AyahCoordinate(surah, ayahNumber),
            canonicalOrderStart = canonicalAyahOrder,
            canonicalOrderEndInclusive = canonicalAyahOrder,
            referenceChecksumSha256 = referenceChecksumSha256,
            expectedWordCount = expectedWordCount,
        )
        return VerificationRequest(
            activityId = UUID.randomUUID().toString(),
            activityType = QuranActivityType.TILAWAH,
            passage = passage,
        )
    }

    private fun publish(state: TilawaRecordingState) {
        currentState = state
        scope.launch { onStateChanged(state) }
    }

    private fun Throwable.userFacingMessage(): String {
        val raw = message.orEmpty()
        return when {
            raw.contains("permission", ignoreCase = true) ->
                "Akses mikrofon tidak tersedia. Periksa izin mikrofon aplikasi."
            raw.contains("microphone", ignoreCase = true) ||
                raw.contains("audio", ignoreCase = true) ->
                "Mikrofon gagal dibuka atau audio tidak dapat dibaca pada perangkat ini."
            else -> "Pemeriksaan bacaan gagal secara teknis. Tidak ada hasil kelulusan yang diberikan."
        }
    }
}
