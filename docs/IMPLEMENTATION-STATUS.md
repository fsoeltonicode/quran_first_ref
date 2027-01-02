# Tilawa mainline implementation status

**Implementation branch:** `feat/tilawa-mainline-adapter`  
**Base:** `main` at `4946b9fdb4ede25edb5be441e5d150c6027a624a`  
**Code commit:** `7d9a8bd52e9bf8ebf5bad6fc42229edcdf9372ba`  
**PR:** #7 — Open / Draft; not merged.  
**Architecture authority:** ADR-0013 and `TILAWA-SDK-CAPABILITY-MATRIX.md`.

## Stage 3 status — implemented in code; acceptance NOT COMPLETE

The foreground-only Android microphone path is present on this branch. It requests `RECORD_AUDIO` only after the user taps **Mulai Tilawah**, creates an app-owned Tilawa session, opens mono PCM16 at 16 kHz, converts to normalized Float32, forwards complete 1,600-sample chunks synchronously, and exposes a manual stop control.

The latest lifecycle hardening adds:
- One coordinator-owned capture worker, with its worker reference published before thread start.
- Non-blocking stop requests from lifecycle/UI callbacks; blocking `AudioRecord.stop()`, join and release run on a background cleanup thread.
- Atomic exactly-once source stop/release gates shared by the worker and cleanup path.
- Explicit interruption stop for audio-focus loss, input route changes, capture silencing and input-format changes. The session does not auto-resume.
- A transient-exclusive audio-focus request while capturing; focus is abandoned during release.
- A permanent-denial path that directs the user to app settings.
- Visible reporting when a final partial chunk is not submitted; incomplete chunks are never padded or sent.
- No intermediate audio queue: the synchronous sink bounds in-flight audio to the current chunk.

## Evidence classification

### Implemented (source inspection)
- Runtime microphone permission is requested only from the explicit Start button path.
- Permission denial prevents capture and reports a retry/settings state.
- AudioRecord is configured for 16,000 Hz, mono, signed PCM16.
- PCM16 is converted to finite Float32 values in [-1, 1].
- Complete chunks contain 1,600 samples (100 ms); the final incomplete tail is not sent.
- Chunk timeline is tracked in cumulative samples and rejects discontinuity.
- The synchronous sink provides bounded backpressure; sink/read errors fail closed.
- Manual stop and Activity `onPause()`, `onStop()`, and `onDestroy()` request coordinated shutdown.
- Audio focus loss, recording silencing/format change and route change request explicit stop; no silent recovery.
- The application code does not persist microphone samples or call SDK evidence/report APIs.
- SDK creation explicitly sets `telemetry = false` and `recordEvidence = false`.

### Unit-tested
- PCM16 min/max, signed values, zero, normalization and offset/length conversion.
- Partial reads combined into complete chunks; incomplete tail reset.
- Coordinator forwards complete chunks, stops/releases on sink failure, and repeated stop/release requests are idempotent.
- Timeline, PCM contract and Position timing tests from Stage 2 remain in the suite.

The expanded unit tests above are included in commit `d7e44ff`; their result must be read from Android CI run #750 / #751 (not inferred from the earlier run).

### Emulator-tested
- CI run #743 passed on predecessor commit `4c184a9`: debug build, JVM unit tests, packaged debug APK permission assertion and the existing Tilawa synthetic-audio/runtime instrumentation suite.
- That instrumentation suite tests SDK audio ingress using synthetic silence/tone/silence. It does **not** start the microphone or prove runtime permission UI, AudioRecord interruption behavior or real input hardware.
- CI run #750 (push) and #751 (PR) validate current code commit `7d9a8bd`; both were in progress when this document was last updated.

### Physical-device-tested
- **NOT TESTED.** No physical Android device test evidence is available in this repository session.
- Required: one older supported Android device and one newer device; quiet and ordinary environments; sustained session; incoming call/interruption; app background; screen off; headset/Bluetooth route change; manual stop; resource stability.

### Not tested / blocked
- Runtime permission dialog behavior and permanent-denial/settings return path are not yet covered by dedicated Activity instrumentation.
- Actual AudioRecord start/read/stop/release under all listed interruption scenarios is not yet covered by dedicated microphone instrumentation.
- Audio focus, route callback and recording-silencing callback behavior require emulator and physical-device confirmation.
- No physical-device CPU, memory, thermal, battery or long-session measurements.
- Release APK manifest has not been inspected; current CI permission assertion targets the debug APK.
- A CI pass cannot establish physical microphone compatibility or recitation accuracy.

## CI and permission evidence

- CI #743 passed on `4c184a9cd956a411e773cb3c5f7477c05b76a5e4` before the latest lifecycle-hardening changes.
- CI #750 (push) and #751 (PR) were in progress for `7d9a8bd52e9bf8ebf5bad6fc42229edcdf9372ba`. CI #749 failed on the earlier `565138d` commit due to an unresolved `AudioFocusRequest` import; that import was corrected in `7d9a8bd`. Do not mark current CI passed until the completed runs are inspected.
- The workflow builds the debug APK, runs JVM tests, asserts the packaged debug APK has no `INTERNET` permission and does have `RECORD_AUDIO`, then runs Android emulator instrumentation.
- The source manifest declares `RECORD_AUDIO` and removes the SDK's `INTERNET` permission. Runtime permission is requested only after explicit user action; manifest declaration is not runtime grant.
- No release APK or signed production artifact is claimed.

## Privacy and prohibited features

- Microphone PCM exists only in process memory for the active foreground session; the app pipeline has no audio-file or evidence-recording write path.
- `telemetry = false`; `recordEvidence = false`; SDK report APIs are not exposed by the app-owned adapter.
- The app manifest removes `INTERNET`; the packaged debug APK assertion is part of CI.
- No cloud audio processing, report upload, Focus integration/unlock, verified memorization progress, qualification, pronunciation/tajwid assessment or automatic end-of-ayah is enabled.
- Asset retrieval is a build-time inbound dependency flow, not runtime microphone/audio upload.

## Remaining acceptance gates

1. Inspect CI #745 on the exact current commit; repair any failure and re-run.
2. Add dedicated permission-flow and microphone lifecycle/interruption instrumentation where testable without claiming emulator equivalence to hardware.
3. Inspect the merged debug manifest and final packaged APK on the current commit; add release-variant assertion before release.
4. Complete and document physical-device testing on the required OS/device range and interruption matrix.
5. Confirm sustained-session resource behavior and no audio persistence/network egress.
6. Keep Stage 3 **NOT COMPLETE** until every acceptance gate, including physical-device testing, is evidenced.

Stage 1 and Stage 2 are not being re-run unless regression evidence requires it.
