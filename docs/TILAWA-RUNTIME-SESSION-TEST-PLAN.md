# Tilawa Runtime Session Test Plan

## Purpose

Exercise the app-owned Tilawa adapter's session lifecycle on an Android emulator before adding microphone capture. These tests use deterministic synthetic PCM silence only; they do not request microphone permission or use user audio.

## Coverage

The `TilawaOfflineRuntimeTest` instrumentation suite covers:

1. **Offline runtime initialization**
   - The installed app does not hold `android.permission.INTERNET`.
   - The pinned v6 Lite model, reference version, and lite tier are loaded from bundled assets.

2. **Free-recitation lifecycle**
   - Create a free-recitation session.
   - Subscribe to the app-owned event flow and observe the session's initial capabilities event.
   - Push a short mono `FloatArray` at 16 kHz.
   - Finish the session and verify repeated `finish()` calls return the same drained result.
   - Verify audio pushes are rejected after finishing.
   - Dispose the session and runtime.

3. **Memorization lifecycle**
   - Reject an invalid surah before invoking the SDK.
   - Create a memorization session for Al-Fatihah (1:1–1:7).
   - Push a short synthetic PCM buffer.
   - Dispose the session and verify both subsequent audio pushes and finish attempts are rejected.
   - Dispose the runtime.

## Explicit non-goals

- No microphone capture or `RECORD_AUDIO` permission.
- No network access, telemetry, evidence recording, or report upload.
- No Focus integration, verified progress, production qualification, pronunciation, or tajwid.
- No claim about recognition accuracy from synthetic silence.

## Acceptance

The emulator instrumentation task must pass on the pinned SDK and model. A passing lifecycle suite demonstrates that adapter/session creation, audio ingress, event mapping, finish, and disposal work on the test emulator. It does not establish real-voice recognition quality, physical-device compatibility, or production readiness.

## Next gate

After these tests pass, review real-device and audio-capture design separately before adding microphone permission or capture code.
