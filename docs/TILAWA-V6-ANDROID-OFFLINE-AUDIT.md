# Tilawa v6 Android On-Device Integration Audit

**Date:** 31 December 2026  
**Workstream:** `feat/ai-local-evaluation`  
**Status:** Source audit complete; Quran First on-device runtime NOT YET VERIFIED  
**Candidate:** Tilawa Android SDK 3.1.0  
**Audited upstream repository:** https://github.com/yazinsai/tilawa  
**Audited upstream main commit:** `1250b002f6dfb47dfa79adadc06a291299e9f13a`

## Executive finding

Tilawa v6's inference engine is designed to run on-device. The product owner has selected bundled model distribution (DEC-028): the streaming model, verifier and Quran reference will be included in the distributed Android app package, so inference does not depend on runtime asset downloads. The SDK defaults still need to be overridden: its default `assetBase` is `https://tilawa.dev/v6/`, the Android library declares `INTERNET`, and telemetry is enabled by default.

**Positive feasibility evidence:** the upstream Android instrumentation test itself copies the v6 stream model, verifier and Quran reference into a local directory, passes that directory's `file://` URI as `assetBase`, and sets `telemetry = false`. The Android host uses `URL(...).openConnection()` for asset loading, which supports the local-file path exercised by that test. This is a concrete implementation pattern for Quran First, not merely a claim in a model card.

**Decision:** package model/reference assets in the app (DEC-028). Do not use the SDK's default hosted asset path or default telemetry. The proposed integration is to copy packaged assets to app-private storage, point `assetBase` to the local `file://` registry, set telemetry off, and review the merged manifest. The exact integration remains PROPOSED pending technical approval and Quran First device tests. The whole app may use internet for separately approved functions; Tilawa inference and user audio must not depend on or use it.

## 1. Pinned source facts observed

| Item | Observed value | Meaning |
|---|---|---|
| Android SDK | `dev.tilawa:tilawa-android:3.1.0` | Pin exact version; Android package is documented as experimental |
| Android floor | `minSdk 24` | Android 7.0+ is required by ONNX Runtime Android |
| Engine | QuickJS embedded in app + ONNX Runtime Android | Model inference can execute locally |
| Default asset base | `https://tilawa.dev/v6/` | Must be overridden for offline-only use |
| Permission | Library manifest declares `android.permission.INTERNET` | Must be reviewed/removed at app manifest merge if the app has no network use |
| Telemetry | Enabled by default | Must pass `TilawaOptions(telemetry = false)` |
| SDK cache | `noBackupFilesDir/tilawa` | App-private and excluded from Android backup |
| Microphone | App declares/request `RECORD_AUDIO` if using `session.listen()` | Separate from network permission |
| Audio input | Mono float, recommended 16 kHz | Use native 16 kHz capture/resampling; avoid JS resampling of 44.1 kHz |

## 2. Local assets and integrity manifest

The audited v6 registry identifies these assets:

| Asset | Relative local path under registry root | Size (bytes) | SHA-256 |
|---|---|---:|---|
| Streaming model `tilawa-v6-lite-int8@2` | `models/tilawa-v6-lite-int8/2/model.onnx` | 25,730,001 | `fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0` |
| Acoustic verifier `tilawa-v6-verifier-int8@2` | `models/tilawa-v6-verifier-int8/2/verifier.onnx` | 13,692,713 | `292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a` |
| Hafs reference `ref-v6-45` | `reference/ref-v6-45.json` | 2,274,422 | `09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08` |
| **Total** | | **41,697,136** | |

The total is about 41.7 MB decimal (39.76 MiB), before the Android native runtime and the rest of the application. Final AAB/APK download and installed sizes must be measured; do not infer them from the raw model sizes.

The gate/calibration configuration and engine bundle are part of the pinned SDK/core package. Their exact versions and hashes must be included in the final software/asset manifest.

## 3. What the upstream Android implementation proves

The Android SDK's own device test:
1. Copies the streaming model, verifier and `ref-v6-45.json` into a local registry directory.
2. Deletes the SDK cache to force a first load.
3. Constructs `TilawaOptions(assetBase = localRegistry.toURI().toString(), telemetry = false)`.
4. Calls `Tilawa.create()` and then exercises the engine on-device.

The Android host loads missing assets from the supplied URL and verifies their byte count and SHA-256 before caching them in `noBackupFilesDir/tilawa`. This test demonstrates a local-file asset source. It does **not** by itself prove that the Quran First package loads the bundled assets correctly, that the app has no other network egress, or that every supported device passes on-device inference.

## 4. Telemetry and network findings

- The SDK telemetry default is `true`. The Android implementation explicitly maps `telemetry = false` into the embedded engine options; the core telemetry implementation returns a no-op telemetry object when false.
- The telemetry endpoint is `https://tilawa.dev/api/v1/telemetry`. Its documented payload includes an install ID, app/package identifier, SDK/model version, session start/end counts and errors. It says audio, recognized text and Quran positions are not sent. This still violates Quran First's no-telemetry baseline, so opt-out is mandatory.
- The SDK report feature can transmit a short audio clip and report JSON after explicit consent. Quran First must not expose or invoke `Tilawa.sendReport` in this workstream.
- The Android library declares `INTERNET` because its default asset acquisition and telemetry use HTTP. A local `file://` asset base and telemetry opt-out remove the expected runtime need for internet, but the final merged manifest must be inspected. If no other approved feature needs internet, remove the merged permission and prove the app still loads and runs.
- No outbound audio, transcript, phoneme, embedding, confidence, verification result, passage, progress, or user-linked data is permitted.

## 5. Important cache-integrity caveat

In the audited Android host, `ensure(file)` returns a cached file immediately when its length equals the expected byte count. SHA-256 is calculated when the SDK copies/downloads an asset, but not on every cache hit. A same-length corrupted cached file may therefore bypass the SDK's cache-hit hash check.

Before integration approval, choose one:
- contribute/fork a small SDK fix that re-hashes cached files before ONNX loading; or
- implement a controlled preflight that verifies the three cached files and removes/rebuilds any mismatch before `Tilawa.create()`.

Prefer the SDK-level fix because it avoids depending on a private cache directory layout. Until resolved, cache integrity is an explicit risk, not a PASS.

## 6. Recommended Quran First integration pattern (PROPOSED)

1. Pin SDK 3.1.0 and its exact upstream source commit; do not use a dynamic dependency.
2. Provision the three exact, rights-cleared assets locally. Bundle them in the distributed Android application package as required by DEC-028; do not rely on runtime HTTP downloads.
3. Copy bundled assets into an app-private, non-shared directory while preserving the exact registry-relative paths. Do not put them in external/shared storage or automatic backup.
4. Construct `assetBase` from the local registry directory's `File.toURI().toString()`, following the upstream Android instrumentation-test pattern.
5. Call `Tilawa.create(context, TilawaOptions(assetBase = localAssetBase, telemetry = false, recordEvidence = false))`.
6. Do not call the report API. Keep microphone capture explicit and visible; use mono float 16 kHz samples.
7. Remove `INTERNET` from the final merged app manifest only after auditing every other dependency and app feature. If internet is required by another approved feature, enforce a network policy and test that Tilawa itself never uses it.
8. Keep Tilawa behind the app-owned `verification.runtime` adapter. Domain contracts must not import Tilawa, QuickJS, ONNX Runtime or Android classes.

## 7. Required proof before marking ON-DEVICE INFERENCE PASS

Run on a clean install and at least one low-/mid-tier physical Android device:
- Install the distributed app package, then disable network before initializing Tilawa.
- Load the model and reference from packaged/local assets; Tilawa initialization and inference must not attempt network access.
- Complete a recitation inference session with network disabled.
- Force-stop/reopen and repeat inference with network still disabled.
- Verify missing/corrupt assets fail closed with a technical failure; no network fallback.
- Corrupt a cached asset without changing its length and verify the integrity preflight detects and repairs/rejects it.
- Inspect the final merged manifest and APK/AAB permissions; retain `INTERNET` only if a separately approved app function needs it.
- Capture network traffic and confirm no Tilawa asset download, telemetry, report upload, or user/voice-derived data egress.
- Confirm no telemetry, report, crash, analytics or diagnostics endpoint is contacted.
- Measure first load, subsequent load, p50/p90/p95 latency, memory, package size, battery and thermal behavior.

**Current evidence status:** SOURCE_AUDIT_COMPLETE; QURAN_FIRST_BUILD_NOT_RUN; DEVICE_ON_DEVICE_INFERENCE_TEST_NOT_RUN; NETWORK_CAPTURE_NOT_RUN; MERGED_MANIFEST_NOT_RUN; CACHE_TAMPER_TEST_NOT_RUN. Do not call Tilawa on-device verified until these tests pass.

## 8. Upstream references

- Android SDK README: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android/README.md
- Android SDK options and loader: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android/tilawa/src/main/kotlin/dev/tilawa/Tilawa.kt
- Android host and local-file loader: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android/tilawa/src/main/kotlin/dev/tilawa/Engine.kt
- Android device test using a local `file://` registry: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android/tilawa/src/androidTest/kotlin/dev/tilawa/TilawaDeviceTest.kt
- v6 asset registry: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-core/src/models-v6.json
- Telemetry behavior: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/docs/telemetry.md
