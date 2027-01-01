# Tilawa mainline implementation status

**Implementation branch:** `feat/tilawa-mainline-adapter`  
**Base:** `main` at `4946b9fdb4ede25edb5be441e5d150c6027a624a`  
**Architecture authority:** ADR-0013 and `TILAWA-SDK-CAPABILITY-MATRIX.md`.

## Current increment — offline SDK adapter foundation

The mainline now has a minimal Android application, a pinned Tilawa Android 3.1.0 dependency, build-time asset acquisition with SHA-256/size verification, an app-owned cache installer, a narrow app-owned adapter, and unit tests for asset integrity and audio timing.

The runtime adapter deliberately does not expose microphone capture, evidence recording, report creation/upload, Focus integration, verified progress, or pronunciation mode. This is an integration foundation, not a production release.

## Validation completed

- Hosted Android CI run #609 passed the original Android foundation.
- Hosted Android CI run #627 passed the generated BuildConfig contract test and verified the first explicit BuildConfig feature configuration.
- Hosted Android CI runs #653 and #654 passed on the current integration increment: SDK/asset integration compiled, unit tests passed, and the packaged debug APK passed the no-INTERNET-permission assertion.
- The SDK is pinned to `dev.tilawa:tilawa-android:3.1.0`.
- Build task `prepareTilawaAssets` fetches three exact v3.1.0 assets and rejects size or SHA-256 mismatches. Assets are generated under the app's build directory; binary model files are not committed to Git.
- `TilawaAssetBootstrap` re-hashes existing cache files on every initialization and installs verified files under the SDK's exact `noBackupFilesDir/tilawa` cache keys. A same-length corrupt file is replaced.
- `TilawaSdkAdapter` initializes with `tier = lite`, `telemetry = false`, and `recordEvidence = false`. It exposes only the app-owned recitation facade and does not expose report or microphone APIs.
- `SpeechSilenceBoundary` and its tests use `speechMs` and exclusive chunk end, with fail-closed handling for missing/invalid timestamps.
- The app manifest removes the SDK's INTERNET permission; CI inspects the packaged debug APK permissions and fails if INTERNET remains. This gate passed in CI #653 and #654.

## Legacy evidence review — read-only

The frozen legacy branch remains untouched. Its CI #601 evidence was inspected only to inform the mainline port:

- Unit tests: 160 executed, 1 failed — `RecitationActivityDetectorTest.lockedSdkPositionCanStartSessionWhenEnergyGateIsConservative`, assertion at test line 72.
- The capture source calculates `MicrophoneAudioChunk.offsetMs` from `totalSamples` before emitting the chunk. Therefore `offsetMs` is the start of the chunk; for 16 kHz mono audio, the end is `offsetMs + samples.size * 1000 / 16000`.
- The exact Tilawa 3.1.0 release source confirms `Position.timeMs` is the session audio event time; optional `audioMs` is the decoded-audio watermark and `speechMs` is the end of latest speech. Android's typed `Position` omits these optional fields but preserves them in `json`.
- Emulator instrumentation: 13 tests executed, 1 failed — `MainActivityTest.startsOnTilawaAndKeepsFocusAsSecondaryModule` timed out waiting for the corpus-ready status. Source inspection indicates initial auto-scroll can move the status card out of the composed list; confirm with a focused regression test before changing product scrolling behavior.
- The isolated bundled-corpus runtime test passed and logged 647 ms cold load / 4 ms warm cache.

## Required next gates

1. CI #653 and #654 compile the SDK adapter, download/verify pinned assets, pass unit tests, and verify that the packaged debug APK has no INTERNET permission.
2. Added `TilawaOfflineRuntimeTest` and an emulator CI step. It initializes the SDK from bundled assets, checks the app has no INTERNET permission, and asserts the loaded model, tier, and Quran reference identity. CI #661 and #662 failed before emulator launch because the selected `Pixel_6` AVD profile was unavailable (`avdmanager`: no device found). The workflow now uses the standard `Nexus 6` profile; emulator execution remains pending.
3. Telemetry is explicitly disabled in `TilawaSdkAdapter.create` (`telemetry = false`); the no-INTERNET runtime boundary is also checked by the instrumentation test. A separate SDK-internal telemetry assertion is not exposed by the Android wrapper and is not claimed.
4. Add a session-level adapter test that distinguishes `timeMs`, `audioMs`, and `speechMs`; test missing/null/negative/regressing values.
5. Diagnose the legacy first-launch Compose instrumentation timeout with a regression test before porting product UI.
6. Only after the offline/runtime gates pass, proceed to audio capture integration and physical-device profiling.

## Privacy and release boundary

The app must remain local-only. No microphone permission is currently declared or requested. SDK reporting APIs remain inaccessible through the app-owned adapter. No production qualification, verified progress, Focus unlock, or pronunciation/tajwid feature is enabled. The SDK is experimental; model size, ABI packaging, licenses, offline behavior, and physical-device performance remain release gates.
