# ADR-0012: Tilawa v6 Android Offline Asset Loading

- **Status:** PROPOSED — requires product-owner approval before implementation
- **Date:** 31 December 2026
- **Decision owner:** Product owner; Android/ML engineering; privacy/security reviewer
- **Scope:** Quran First AI feasibility branch, Android integration of Tilawa v6
- **Related decisions:** DEC-010 (OPEN), DEC-017 (DECIDED), DEC-026 (DECIDED), DEC-027 (DECIDED)

## Context

The product owner requires Tilawa use to be offline. Quran First's baseline prohibits telemetry and any outbound user-linked or voice-derived data. The audited Tilawa Android SDK 3.1.0 is on-device for inference but defaults to a hosted asset base, declares `INTERNET`, and enables anonymous telemetry. Its Android instrumentation test demonstrates a local asset source by copying the stream model, verifier and Quran reference into a local registry directory, then passing that directory's `file://` URI as `assetBase` with `telemetry = false`.

The upstream source audited for this ADR is repository `yazinsai/tilawa`, branch `main`, commit `1250b002f6dfb47dfa79adadc06a291299e9f13a`. The Android SDK release documented there is `dev.tilawa:tilawa-android:3.1.0` and is marked experimental.

## Decision proposal

Adopt a **local-assets-only Android integration** for the Stage A feasibility candidate, subject to implementation and device verification:

1. Pin the Android SDK/core release and source revision; no dynamic versions.
2. Provision all required model and Quran reference assets locally before Tilawa initialization. For first-install offline operation, bundle the assets in the application (or an explicitly approved offline installation artifact); do not require a first-run network download.
3. Copy the files into an app-private local registry directory with the exact registry-relative layout and pass its `file://` URI through `TilawaOptions.assetBase`.
4. Always set `telemetry = false` and `recordEvidence = false`. Do not expose/invoke Tilawa's report upload API.
5. Remove `android.permission.INTERNET` from the final merged application manifest if no other approved application feature needs it. If another feature does need internet, isolate and test that path; Tilawa must still never require network access.
6. Verify SHA-256 and byte count for bundled/source assets and cached copies before inference. Prefer an upstream/forked SDK fix for cache-hit re-hashing because the audited Android host checks cached file size but returns without re-hashing when the length matches.
7. Keep Tilawa behind Quran First's app-owned verifier/runtime interface. No Tilawa SDK types leak into domain contracts.

This proposal does not approve production model use, automatic qualification, tajwid feedback, or any Focus/progress side effect. DEC-010 remains OPEN.

## Options considered

| Option | Assessment |
|---|---|
| Use SDK defaults (download from tilawa.dev; telemetry on) | Rejected: violates the offline/no-telemetry requirements. |
| Local `file://` asset base, bundled assets, telemetry disabled | Recommended for Stage A: directly follows an upstream Android device-test pattern and supports first-use offline operation if assets are packaged locally. |
| One-time internet download, then cached offline use | Not sufficient for the strict first-install-offline requirement; keep only as a fallback if the owner explicitly relaxes the requirement. |
| Fork/patch SDK with a formal local model-directory API and cache re-hashing | Preferred hardening if upstream does not provide a stable supported API; carries fork maintenance cost. |

## Consequences

**Positive**
- No network dependency for first model initialization or inference when assets are packaged locally.
- No telemetry or report upload path in the product flow.
- App can remove the internet permission if no other feature requires it.
- Model assets remain local and can be hash-checked before inference.

**Costs and limitations**
- Adds about 41.7 MB decimal of raw v6 model/reference assets, before ONNX Runtime and other app assets.
- Android SDK is experimental and has a minimum SDK of 24.
- Local `assetBase` is exercised by upstream instrumentation tests but is not documented as a dedicated `modelDir` Android API; pin and regression-test it.
- Cache-hit SHA-256 behavior needs a fix or app-owned preflight.
- The final Quran First app still requires offline device and network-capture evidence.

## Required acceptance tests

- Clean install and first launch in airplane mode.
- Local model/reference load and recitation inference with no network access.
- Force-stop/reopen and repeat while offline.
- Missing/corrupt local assets fail closed without network fallback.
- Same-length cache corruption is detected.
- Final merged manifest has no `INTERNET` permission unless a separate approved feature requires it.
- Network capture shows zero egress for app startup, Tilawa creation, microphone capture, inference, cancellation, failure and cleanup.
- Representative physical Android performance, memory, package size, battery and thermal measurements.

## Approval

**Product-owner decision:** PENDING.  
Until accepted and tests pass, Tilawa is a feasibility candidate with a proposed offline integration path, not an offline-verified production dependency.
