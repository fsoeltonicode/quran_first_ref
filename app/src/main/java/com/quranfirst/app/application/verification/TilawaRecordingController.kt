package com.quranfirst.app.application.verification

import android.content.Context
import com.quranfirst.app.data.verification.TilawaLocalAssetBundle
import com.quranfirst.app.data.verification.TilawaLocalRecitationVerifier
import com.quranfirst.app.domain.verification.AyahCoordinate
import com.quranfirst.app.domain.verification.QuranActivityType
import com.quranfirst.app.domain.verification.QuranPassageReference
import com.quranfirst.app.domain.verification.RecitationAssessment
import com.quranfirst.app.domain.verification.RecitationTradition
import com.quranfirst.app.domain.verification.VerificationEvent
import com.quranfirst.app.domain.verification.VerificationRequest
import com.quranfirst.app.platform.android.audio.AndroidMicrophoneAudioSource
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

internal sealed interface TilawaRecordingState {
    data object Idle : TilawaRecordingState
    data class Starting(val surah: Int) : TilawaRecordingState
    data class Recording(
        val surah: Int,
        val elapsedMs: Long = 0L,
        val currentAyah: Int? = null,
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
 * Activity-owned coordinator for explicit user recording.
 *
 * It connects the Android microphone Flow to the existing SDK-neutral
 * LocalRecitationVerifier. It never writes audio to disk or sends it remotely.
 */
internal class TilawaRecordingController(
    context: Context,
    private val onStateChanged: (TilawaRecordingState) -> Unit,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val verifier = TilawaLocalRecitationVerifier(appContext)
    private var recordingJob: Job? = null
    private var audioSource: AndroidMicrophoneAudioSource? = null
    @Volatile private var currentState: TilawaRecordingState = TilawaRecordingState.Idle

    fun start(surah: Int, verseCount: Int, canonicalOrderStart: Int) {
        if (recordingJob?.isActive == true) return
        if (surah !in 1..114 || verseCount < 1 || canonicalOrderStart < 1) {
            publish(TilawaRecordingState.Failed("Data surah belum siap untuk diperiksa."))
            return
        }

        val request = runCatching { createRequest(surah, verseCount, canonicalOrderStart) }.getOrElse {
            publish(TilawaRecordingState.Failed("Referensi surah tidak dapat disiapkan."))
            return
        }
        publish(TilawaRecordingState.Starting(surah))

        val source = AndroidMicrophoneAudioSource(
            context = appContext,
            onRecordingStarted = {
                publish(TilawaRecordingState.Recording(surah))
            },
            onAudioDuration = { elapsed ->
                val state = currentState
                if (state is TilawaRecordingState.Recording) {
                    publish(state.copy(elapsedMs = elapsed))
                }
            },
        )
        audioSource = source

        recordingJob = scope.launch {
            try {
                verifier.evaluate(request, source.capture()).collect { event ->
                    when (event) {
                        is VerificationEvent.LiveFeedback -> {
                            val state = currentState
                            if (state is TilawaRecordingState.Recording) {
                                publish(
                                    state.copy(
                                        elapsedMs = event.elapsedMs,
                                        currentAyah = event.currentAyah?.ayahNumber,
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
        if (state is TilawaRecordingState.Recording || state is TilawaRecordingState.Starting) {
            publish(TilawaRecordingState.Processing(state.surah))
            audioSource?.stop()
        }
    }

    fun permissionDenied() {
        publish(TilawaRecordingState.Failed("Izin mikrofon ditolak. Izinkan mikrofon untuk memeriksa bacaan."))
    }

    fun isBusy(): Boolean = recordingJob?.isActive == true

    fun close() {
        audioSource?.stop()
        recordingJob?.cancel()
        scope.launch(NonCancellable) {
            runCatching { verifier.dispose() }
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
            referenceChecksumSha256 = TilawaLocalAssetBundle.REFERENCE_SHA256,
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
            raw.contains("Missing packaged Tilawa asset", ignoreCase = true) ||
                raw.contains("Packaged Tilawa asset", ignoreCase = true) ->
                "Mesin Tilawa belum siap: aset model/verifier/reference belum tersedia atau tidak lolos verifikasi."
            raw.contains("permission", ignoreCase = true) ->
                "Akses mikrofon tidak tersedia. Periksa izin mikrofon aplikasi."
            raw.contains("microphone", ignoreCase = true) ||
                raw.contains("audio", ignoreCase = true) ->
                "Mikrofon gagal dibuka atau audio tidak dapat dibaca pada perangkat ini."
            else -> "Pemeriksaan bacaan gagal secara teknis. Tidak ada hasil kelulusan yang diberikan."
        }
    }
}
