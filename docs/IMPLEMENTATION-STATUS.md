# Tilawa mainline implementation status

**Implementation branch:** `feat/tilawa-mainline-adapter`  
**Base:** `main` at `4946b9fdb4ede25edb5be441e5d150c6027a624a`  
**Architecture authority:** ADR-0013 and `TILAWA-SDK-CAPABILITY-MATRIX.md`.

## Current increment — build foundation

This increment establishes the smallest Android application and CI build gate on top of the documentation-only mainline. It intentionally does not import the legacy application tree, Tilawa SDK dependency, model assets, audio capture, Focus prototype, or product UI.

The temporary launch screen is a scaffold only. It is not a product feature or a release candidate.

## Validation completed

- Hosted Android CI run #609 passed: Gradle setup, Android SDK setup, debug APK assembly, and unit tests all completed successfully.
- Replaced the tautological scaffold test with an assertion against generated `BuildConfig.APPLICATION_ID` and `BuildConfig.VERSION_NAME`. This checks the configured application identity rather than comparing two hard-coded strings.

## Legacy evidence review — read-only

The frozen legacy branch remains untouched. Its CI #601 evidence was inspected only to inform the mainline port:

- Unit tests: 160 executed, 1 failed — `RecitationActivityDetectorTest.lockedSdkPositionCanStartSessionWhenEnergyGateIsConservative`, assertion at test line 72.
- The capture source calculates `MicrophoneAudioChunk.offsetMs` from `totalSamples` before emitting the chunk. Therefore `offsetMs` is the start of the chunk; for 16 kHz mono audio, the end is `offsetMs + samples.size * 1000 / 16000`.
- The detector currently compares the current chunk end against the stored speech timestamp. The failing test expects one additional 100 ms chunk before the end signal. This is a start-vs-end boundary expectation mismatch, not proof that either side should be changed blindly.
- The SDK adapter maps `TilawaEvent.Position.timeMs` into `VerificationEvent.LiveFeedback.elapsedMs`. The exact Tilawa 3.1.0 release source now confirms `timeMs` is the session audio event time; optional `audioMs` is the decoded-audio watermark and `speechMs` is the end of latest speech. Android's typed `Position` omits these optional fields but preserves them in `json`. The mainline adapter should parse `speechMs` from JSON and compare it with the current chunk end; missing/invalid `speechMs` must fail closed for automatic end detection.
- Emulator instrumentation: 13 tests executed, 1 failed. The only failure was `MainActivityTest.startsOnTilawaAndKeepsFocusAsSecondaryModule`, timing out after 10 seconds while waiting for the Quran corpus-ready status. The two other `MainActivityTest` cases passed. The isolated bundled-corpus runtime test also passed and logged 647 ms cold load / 4 ms warm cache. Current evidence points to a UI startup/test synchronization issue rather than a demonstrated corpus asset or parser failure; the exact cause is still open.

## Offline SDK adoption gate

`docs/TILAWA-OFFLINE-BOOTSTRAP.md` records the no-egress requirements for SDK 3.1.0. The Android AAR declares INTERNET and telemetry defaults on; the app must preinstall and SHA-256-verify all three pinned assets, explicitly disable telemetry, and remove INTERNET from the merged manifest before the SDK dependency can be considered compliant. No SDK dependency has been added yet.

## Timestamp contract record

`docs/TILAWA-AUDIO-TIMESTAMP-CONTRACT.md` records the established chunk-start offset semantics, the exact CI #601 boundary mismatch, the unresolved Tilawa SDK `timeMs` convention, and the required boundary test matrix. No change was made to the frozen legacy branch.

## Required next gates

1. Replace the initial scaffold test with the generated-identity contract test (done in this increment).
2. Implement the `speechMs` JSON parser and chunk-boundary tests from `docs/TILAWA-AUDIO-TIMESTAMP-CONTRACT.md` before carrying over the detector.
3. Port the first-launch Compose behavior with a regression test: initial chapter load auto-scrolls the LazyColumn to the selected ayah, which can move the corpus status card out of the semantics tree while the test waits for it.
4. Add the pinned Tilawa SDK only behind app-owned contracts, with telemetry explicitly disabled and no report APIs.
5. Add adapter contract tests before audio integration.
6. Keep Focus, qualification, verified progress, and pronunciation/tajwid product enablement outside this increment.

## Privacy and release boundary

The manifest currently declares no microphone, network, usage-stats, overlay, or foreground-service permissions. The first build must remain a minimal local scaffold. SDK/runtime/assets and their license/provenance review are separate gates. No production or distribution claim is made.
