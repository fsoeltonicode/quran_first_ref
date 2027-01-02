# Tilawa 3.1.0 offline bootstrap and no-egress gate

**SDK pin:** dev.tilawa:tilawa-android:3.1.0  
**Source of truth:** official yazinsai/tilawa release tag v3.1.0  
**Runtime policy:** local-only; no telemetry, reports, or network access from the installed app.

## Why extra work is required

The Android SDK AAR declares android.permission.INTERNET because its default behavior downloads the model, verifier, and Quran reference on first use. Its TilawaOptions.telemetry also defaults to true. Merely adding the dependency would violate the app's existing no-egress boundary.

The Android wrapper's TilawaOptions does not expose the core JS reference injection option. Its host loads files into noBackupFilesDir/tilawa through cache keys. The SDK checks cached file length before reuse; it does not re-hash a same-length cache hit.

## Exact v3.1.0 assets

The following keys, sizes, and SHA-256 values are taken from the v3.1.0 bundled model registry and reference constants.

| SDK cache key | Bytes | SHA-256 | Licence |
|---|---:|---|---|
| tilawa-v6-lite-int8@2/model.onnx | 25,730,001 | fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0 | MIT |
| tilawa-v6-verifier-int8@2/verifier.onnx | 13,692,713 | 292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a | MIT |
| reference/ref-v6-45.json | 2,274,422 | 09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08 | CC-BY-3.0 text / MIT phonemization |
| **Total** | **41,697,136** | | |

## Required bootstrap sequence

1. At build time, fetch the three pinned files from the official v3 /v6/ asset paths and verify both byte length and SHA-256 before they enter generated APK assets. Do not commit the binary model files to Git.
2. Bundle them under an app asset prefix such as tilawa/v6/, preserving the exact SDK cache-key paths beneath that prefix.
3. Before Tilawa.create, install each file into File(context.noBackupFilesDir, "tilawa") at its exact cache-key path. Stream-copy to a temporary file, check byte length and SHA-256, then atomically replace the destination. Re-hash existing cache files every launch; length-only validation is insufficient.
4. Call Tilawa.create(context, TilawaOptions(tier = "lite", telemetry = false)). Do not call startRecording, report APIs, or sendReport.
5. Remove the SDK library's merged INTERNET permission with an explicit manifest-merger removal directive. Add a CI gate that inspects the final debug and release APK manifests and fails if INTERNET permission remains.
6. Add an instrumentation test that creates the runtime from preinstalled assets with INTERNET permission absent, confirms the pinned model/reference identity, and proves that no asset fetch is attempted. A separate static build gate should verify the asset hashes and cache paths.

## Fail-closed behavior

- If any asset is missing, wrong-sized, or has a wrong digest, abort initialization with a clear local setup error. Do not fall back to a remote download.
- If SDK telemetry cannot be proven disabled by configuration and a test, do not ship the SDK integration.
- The absence of INTERNET permission is the final runtime guard, not a substitute for verified local assets.
- SDK report APIs are out of scope and must not be exposed by the app-owned adapter.
- No audio capture, Focus integration, progress qualification, or pronunciation/tajwid feature is enabled by this bootstrap increment.

## Release gate

The 41.7 MB model set, SDK's experimental Android status, ABI/APK size, offline behavior, license notices, and physical-device performance all require review before any production or distribution claim.