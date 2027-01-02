# Tilawa audio and timing validation — Stage 2

## Objective

Validate the app-owned audio ingress and timestamp contracts before introducing microphone capture. Stage 2 uses deterministic synthetic PCM only and does not request microphone permission or use user recordings.

## Audio input contract

The adapter now validates each PCM buffer before passing it to SDK 3.1.0:

- Exactly 16,000 samples/second.
- Non-empty `FloatArray`.
- Every sample is finite.
- Every sample is normalized to the inclusive range [-1.0, 1.0].

Invalid input is rejected locally with an argument validation error; it is not forwarded to the SDK.

## Chunk timeline

`AudioChunkTimeline` tracks offsets in integer samples rather than adding individually rounded millisecond durations. This avoids cumulative rounding drift for chunk lengths that are not multiples of 16 samples.

- Each chunk start must equal the preceding chunk's exclusive end sample.
- Negative offsets, empty chunks, invalid sample rates, gaps, overlaps, repeated starts, out-of-order chunks, and arithmetic overflow are rejected.
- The returned end time is derived from the cumulative sample position on the 16 kHz session clock.
- `SpeechSilenceBoundary.chunkEndMs` remains a separate helper for a chunk whose start is already expressed in milliseconds.

## Position clock contract

The SDK's three timing fields remain distinct:

- `timeMs`: event position on the session audio clock.
- `audioMs`: decoded-audio watermark.
- `speechMs`: end of the latest speech segment.

The JSON parser rejects missing, null, negative, string, non-finite, and fractional optional watermark values. Missing or invalid optional fields remain null and therefore cannot trigger automatic silence behavior.

`PositionTimingSequence` accepts equal timestamps, permits advancing clocks independently, and rejects regressions in event time, audio watermark, or speech watermark. It also rejects a speech watermark later than the latest known decoded-audio watermark, including when one field is omitted from the current event.

## Test coverage

### JVM unit tests

- Adjacent chunks with variable sample lengths, including durations that would drift if per-chunk milliseconds were rounded and accumulated.
- Negative, repeated, overlapping, out-of-order, discontinuous, empty, invalid-rate, and overflow chunk cases.
- Timeline reset between sessions.
- Silence threshold at adjacent 100 ms chunk boundaries.
- PCM acceptance and rejection for empty, wrong-rate, non-finite, and out-of-range samples.
- Position JSON parsing for valid, missing, null, malformed, fractional, string, and negative timestamps.
- Independent monotonicity of event, audio, and speech clocks, including cross-field consistency.

### Android emulator instrumentation

A runtime test sends three local synthetic chunks through a real Tilawa session: silence, a low-amplitude 440 Hz tone, then silence. It checks the app-owned contiguous sample timeline, verifies invalid PCM is rejected before SDK ingress, drains the session, and validates any Position events returned by the SDK.

This is an audio transport and timestamp-contract test only. Synthetic input is not used to claim recognition accuracy or validate human recitation.

## Privacy and feature boundaries

- No `RECORD_AUDIO` permission or microphone capture.
- No network access, telemetry, evidence recording, or report upload.
- No Focus integration, verified progress, production qualification, pronunciation, or tajwid.
- The merged app must continue to have no `INTERNET` permission.

## Acceptance gate

Stage 2 is accepted only when JVM unit tests, debug build, packaged APK permission assertion, and Android emulator instrumentation all pass on the same PR head commit.

## Known limitations

A passing emulator suite does not establish microphone hardware behavior, real-voice recognition quality, acoustic robustness, device compatibility, or production readiness. Those remain separate gates for subsequent stages.
