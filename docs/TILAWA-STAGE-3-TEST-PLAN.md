# Tilawa Stage 3 — Android microphone test plan

**Branch:** feat/tilawa-mainline-adapter  
**Scope:** foreground-only microphone capture, PCM pipeline, interruption and privacy gates.  
**Rule:** distinguish source inspection, JVM tests, emulator instrumentation and physical-device evidence. Never infer a physical-device result from an emulator run.

## 1. Unit tests

| Test area | Required cases | Current evidence |
|---|---|---|
| PCM16 conversion | min/max signed values, zero, negative/positive, endian representation, offset/length, finite normalized Float32 | Existing converter tests cover signed extrema, zero, range and offset/length. Byte-endian-specific test not identified. |
| Chunking | partial reads, exact 1,600-sample chunks, incomplete tail, no padding | Existing chunker tests cover partial reads and incomplete tail reset. |
| Timeline | exact order, contiguous sample indices, gap, overlap, discontinuity, overflow | Stage 2 timeline tests exist. |
| Backpressure | slow sink, no unbounded queue, sink exception | Synchronous sink means no intermediate queue; sink failure test exists. Dedicated slow-sink stress test remains open. |
| Coordinator lifecycle | start failure, stop twice, release once, cancellation, read error, sink error, worker exit race | Commit d7e44ff adds repeated stop/release and sink failure coverage. Current CI must validate latest code. |
| Interruption mapping | audio focus loss, route change, silenced capture, input format change | Android callbacks are implemented; dedicated JVM callback adapter tests are not yet present. |

## 2. Android instrumentation — permission and lifecycle

Run on a clean emulator install and record the exact commit and emulator API level.

1. Launch Activity with RECORD_AUDIO not granted. Verify the app does not request permission or open AudioRecord before the user taps Mulai Tilawah.
2. Tap Start; verify the runtime permission dialog appears.
3. Grant permission; verify AudioRecord opens, enters RECORDSTATE_RECORDING and the UI reports active capture.
4. Deny permission; verify no AudioRecord session is created, no audio is read, and the UI reports denial.
5. Deny permanently; verify the next explicit Start action directs the user to app settings. Return from settings and verify the state is refreshed.
6. Tap Berhenti during capture; verify read stops, session closes, focus is abandoned and source release occurs once.
7. Trigger Activity onPause(), onStop() and onDestroy(); verify capture stops and no background read continues.
8. Inject or simulate AudioRecord initialization/read failure; verify fail-closed cleanup.
9. Verify that no chunk is sent after the session is closed and that partial tail samples are not padded or forwarded.
10. Verify the UI exposes permission, active microphone, stopped and failure states.

**Current evidence:** CI #743's instrumentation tests the Tilawa SDK with synthetic PCM, not Android microphone capture or permission UI. Dedicated microphone/permission instrumentation remains pending.

## 3. Interruption tests

For each interruption, verify one terminal stop, no silent resume, no subsequent SDK push, source release, focus abandonment and a user-visible restart instruction.

- Incoming call / telephony interruption.
- Audio focus loss (permanent, transient and ducking loss).
- Input route change.
- Wired headset removal.
- Bluetooth input connect/disconnect or route switch.
- Framework capture silencing.
- Input sample rate/channel/encoding change.
- AudioRecord negative read result / dead object.
- App background, screen off and Activity destruction.

## 4. Privacy and packaged artifact checks

- Source and merged manifest: RECORD_AUDIO declared only as required; INTERNET removed.
- Packaged debug APK: assert no INTERNET and expected RECORD_AUDIO declaration.
- Release variant: repeat merged-manifest and packaged-APK assertions before release.
- Static/source review: no audio file, cache recording, sample logging, evidence recording, telemetry or report upload path.
- SDK options: telemetry=false, recordEvidence=false.
- Runtime: no network client or audio upload path; no background capture.
- Test artifacts and logs must not contain user audio, transcripts, device identifiers or sensitive recitation content.

## 5. Physical-device matrix — mandatory acceptance gate

Use at least:
- One older Android version still within the supported min/target range.
- One newer Android version.

On both devices, record make/model, Android version/build, app commit, test date, input route and observed result for:
- Quiet room and ordinary ambient environment.
- Sustained recitation session.
- Incoming call and other audio interruptions.
- App background, screen off, return to foreground.
- Wired headset and Bluetooth route changes.
- Manual stop and repeated stop.
- Microphone unavailable/permission denied.
- CPU, memory, thermal and battery behavior over a sustained session.
- Confirmation that no recording file or network transfer is created.

Do not record or upload real user recitation as test evidence unless separately approved. Prefer controlled test speech and document only technical measurements.

## 6. Pass/fail rules

Stage 3 remains NOT COMPLETE if any of the following is true:
- Any unit or instrumentation test fails on the latest commit.
- Capture can start before explicit permission action or continue in background.
- A stop/interruption can leave a worker, AudioRecord, SDK session or focus request alive.
- Audio format/timeline is invalid, a chunk is silently dropped, or a closed session receives audio.
- Packaged APK contains INTERNET permission or runtime network/audio persistence is detected.
- Required physical-device matrix is incomplete.

A successful build or synthetic-audio emulator test alone is not a Stage 3 pass.
