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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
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
    data class Starting(val surah: Int) : TilawaRecordingState
    data class Recording(
        val surah: Int,
        val elapsedMs: Long = 0L,
        val currentAyah: Int? = null,
        val currentWordIndex: Int? = null,
        val provisionalFindingCount: Int = 0,
    ) : TilawaRecordingState
    data class Processing(val surah: Int) : TilawaRecordingState
    data class Completed(
        val surah: Int,
        val assessment: RecitationAssessment,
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

    fun start(surah: Int, verseCount: Int, canonicalOrderStart: Int) {
        if (recordingJob?.isActive == true) return
        if (surah !in 1..114 || verseCount < 1 || canonicalOrderStart < 1) {
            publish(TilawaRecordingState.Failed("Data surah belum siap untuk diperiksa."))
            return
        }

        val request = runCatching {
            createRequest(surah, verseCount, canonicalOrderStart)
        }.getOrElse {
            publish(TilawaRecordingState.Failed("Referensi surah tidak dapat disiapkan."))
            return
        }
        publish(TilawaRecordingState.Starting(surah))

        val source = audioSourceFactory(
            { publish(TilawaRecordingState.Recording(surah)) },
            { elapsed ->
                val state = currentState
                if (state is TilawaRecordingState.Recording) {
                    publish(state.copy(elapsedMs = elapsed))
                }
            },
        )
        audioSource = source

        recordingJob = scope.launch {
            try {
                val audio = source.capture().map { chunk ->
                    AudioChunk(
                        sequenceNumber = chunk.sequenceNumber,
                        offsetMs = chunk.offsetMs,
                        samples = chunk.samples,
                    )
                }
                verifier.evaluate(request, audio).collect { event ->
                    when (event) {
                        is VerificationEvent.LiveFeedback -> {
                            val state = currentState
                            if (state is TilawaRecordingState.Recording) {
                                publish(
                                    state.copy(
                                        elapsedMs = event.elapsedMs,
                                        currentAyah = event.currentAyah?.ayahNumber,
                                        currentWordIndex = event.currentWordIndex,
                                        provisionalFindingCount = event.findings.size,
                                    ),
                                )
                            }
                        }
                        is VerificationEvent.TerminalAssessment -> {
                            publish(
                                TilawaRecordingState.Completed(
                                    surah = surah,
                                    assessment = event.assessment,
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

    /** Ends capture normally; verifier then calls TilawaSession.end(). */
    fun stop() {
        val state = currentState
        val surah = when (state) {
            is TilawaRecordingState.Recording -> state.surah
            is TilawaRecordingState.Starting -> state.surah
            else -> return
        }
        publish(TilawaRecordingState.Processing(surah))
        audioSource?.stop()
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
        verseCount: Int,
        canonicalOrderStart: Int,
    ): VerificationRequest {
        val passage = QuranPassageReference(
            editionId = "quran-kemenag-msi",
            editionVersion = "sha256-01788dff3f4eeae066238f54a2f5ad111a088dd526fdd49fdbb780570c5d10c1",
            recitationTradition = RecitationTradition.HAFS_AN_ASIM,
            start = AyahCoordinate(surah, 1),
            endInclusive = AyahCoordinate(surah, verseCount),
            canonicalOrderStart = canonicalOrderStart,
            canonicalOrderEndInclusive = canonicalOrderStart + verseCount - 1,
            referenceChecksumSha256 = referenceChecksumSha256,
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
