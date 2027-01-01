# Tilawa audio timestamp contract — investigation record

**Status:** SDK 3.1.0 semantics verified; app-owned parser and threshold helper implemented  
**Applies to:** any future mainline audio adapter and recitation-activity detector  
**Legacy branch:** read-only evidence source; do not modify it as part of this recovery.

## Evidence established from the legacy implementation

1. `AndroidMicrophoneAudioSource` emits mono PCM16-derived Float32 chunks at 16,000 samples/second.
2. `offsetMs` is calculated from `totalSamples` before the current chunk is emitted. It is therefore the chunk's start offset, not its end offset.
3. The capture chunk size is 1,600 samples (100 ms) in the current Android adapter.
4. For a chunk containing `N` samples:
   - `chunkStartMs = offsetMs`
   - `chunkEndMs = offsetMs + floor(N * 1000 / 16000)`
   - `chunkEndMs` is the exclusive end boundary of the samples in that chunk.
5. The verifier forwards `TilawaEvent.Position.timeMs` as `VerificationEvent.LiveFeedback.elapsedMs`; the controller passes that value to `RecitationActivityDetector.markSpeechStarted`.

## Why the legacy test fails

CI #601 reports one unit-test failure in `lockedSdkPositionCanStartSessionWhenEnergyGateIsConservative`.

The test seeds the detector with an SDK lock timestamp of 100 ms and supplies 100 ms silent chunks beginning at 200, 300, and 400 ms. The detector computes each chunk's end and compares that end with the stored timestamp. With a 300 ms silence threshold, the chunk beginning at 300 ms reaches the threshold at its end boundary (400 ms). The test instead expects no signal for that chunk and a signal only when the next chunk begins at 400 ms.

That is a one-chunk-boundary disagreement between the test's expected behavior and the implementation's end-of-chunk calculation. The failure alone does not establish which behavior is correct.

## SDK 3.1.0 contract verified against the exact release tag

The official Tilawa repository's `v3.1.0` API documentation and source establish:

- `Position.timeMs` and `Checker.timeMs` use the session audio clock: milliseconds of 16 kHz audio delivered since the first sample. It is not wall-clock time, and inference lag does not change where the event happened in the audio.
- `Position.audioMs` is an audio watermark: how far audio has been decoded; it advances during silence.
- `Position.speechMs` is the end of the latest speech heard; it remains fixed during silence.
- The exact Android `v3.1.0` `TilawaEvent.Position` Kotlin data class does not expose `audioMs` or `speechMs` as typed properties. Its `json` property preserves fields the SDK does not type, so the adapter can read these optional values from the raw event JSON without changing or forking the SDK.

This resolves the ambiguity of `Position.timeMs`: it is an audio-event timestamp, not a callback-arrival time and not a chunk-start/end marker. Do not use `timeMs` as the silence watermark.

## Recommended mainline detector contract

For a final-word-locked position, calculate silence using the same audio clock on both sides:

`silenceMs = currentChunkEndMs - speechMs`

where `currentChunkEndMs = chunkStartMs + floor(sampleCount * 1000 / 16000)`, and `speechMs` is extracted from the latest relevant `Position.json`. The `audioMs` field is useful as a consistency check against the current audio watermark, but the app-owned chunk end is already available from the capture stream. Never substitute `Position.timeMs` for `speechMs`.

Because these fields are optional in the schema, automatic end detection must remain disabled for a session if a valid `speechMs` value is unavailable; the user can still stop manually. Reject negative or regressing timing values. The detector must not infer a successful assessment from silence; Tilawa's terminal assessment remains a separate event and existing product gates still apply.

## Required tests before detector port

- Assert chunk start and exclusive chunk end for 16 kHz chunks, including non-1,600 sample lengths.
- Assert that `Position.timeMs`, `audioMs`, and `speechMs` are read as distinct values from the exact v3.1.0 JSON schema; test absent, null, negative, and regressing `speechMs`.
- Test `currentChunkEndMs - speechMs` at threshold minus one millisecond, exactly at threshold, and threshold plus one millisecond.
- Test the boundary across adjacent 100 ms chunks so the signal's wall-clock emission point is explicit.
- Cover both energy-derived speech start and SDK-locked-word speech start.
- Verify that a non-final locked word never triggers ayah end, and that a final locked word plus sustained silence triggers at most once.
- Reject negative, non-monotonic, overlapping, or discontinuous chunk offsets at the app-owned boundary.

## Current decision

The SDK 3.1.0 event-time semantics are verified from the exact `v3.1.0` source tag. The mainline now parses optional `audioMs` and `speechMs` from preserved `Position.json`, while keeping `timeMs` distinct. `SpeechSilenceBoundary` calculates the exclusive end of a 16 kHz chunk and evaluates `chunkEndMs - speechMs >= thresholdMs`; absent, negative, future, or otherwise invalid speech timestamps fail closed. Unit tests cover the threshold minus one millisecond, exact threshold, threshold plus one millisecond, missing/null/negative values, and chunk duration.

This helper is not yet wired into an automatic end-of-ayah state machine. It does not infer an assessment result and does not terminate sessions. The frozen legacy branch remains unchanged. A green build alone does not close the runtime timing gate.

## Stage 2 validation extension

The app-owned audio boundary now validates contiguous chunk offsets in integer sample units (rather than summing rounded millisecond durations), then converts the exclusive cumulative sample end to the session millisecond clock. This is important for variable chunk lengths because per-chunk millisecond flooring can otherwise accumulate drift.

The app-to-SDK PCM boundary accepts only non-empty, finite, normalized Float32 samples at 16 kHz. Invalid buffers are rejected before SDK ingress.

Position event timing is parsed strictly: optional watermark fields must be non-negative integer JSON numbers. A sequence guard accepts equal timestamps but rejects regressions independently for event time, audio watermark, and speech watermark. It also rejects speech later than the latest known decoded-audio watermark, even if the current event omits one of those fields.

JVM and emulator tests now exercise these contracts with variable chunk lengths and deterministic synthetic silence/tone/silence. These tests validate transport and timing behavior only; they do not claim human speech recognition accuracy and do not enable automatic end-of-ayah behavior.
