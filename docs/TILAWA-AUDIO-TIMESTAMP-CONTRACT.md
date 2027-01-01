# Tilawa audio timestamp contract — investigation record

**Status:** decision pending SDK timestamp verification  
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

## Unresolved SDK contract

The repository proves that `offsetMs` is a chunk-start offset. It does not establish whether Tilawa SDK `Position.timeMs` is:
- the start of the audio frame/chunk that produced the event,
- the end of that frame/chunk, or
- a model/event-time estimate with another documented convention.

Do not assume these timestamps are interchangeable. Confirm the SDK 3.1.0 contract from authoritative SDK documentation or a reproducible adapter-level trace before choosing a conversion.

## Required tests before detector port

- Assert chunk start and exclusive chunk end for 16 kHz chunks, including non-1,600 sample lengths.
- Assert the timestamp convention for SDK position events independently of detector behavior.
- Test silence at threshold minus one millisecond, exactly at threshold, and threshold plus one millisecond.
- Test the boundary across adjacent 100 ms chunks so the signal's wall-clock emission point is explicit.
- Cover both energy-derived speech start and SDK-locked-word speech start.
- Verify that a non-final locked word never triggers ayah end, and that a final locked word plus sustained silence triggers at most once.
- Reject negative, non-monotonic, overlapping, or discontinuous chunk offsets at the app-owned boundary.

## Current decision

No detector implementation or test on the frozen legacy branch is changed. The mainline recovery must define and test this timestamp boundary before importing or adapting the detector. A green build alone does not close this gate.
