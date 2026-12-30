# ADR-0012: Tilawa v6 Android On-Device Asset Packaging and Loading

- **Status:** PROPOSED — bundled distribution direction approved by DEC-028; technical integration requires separate review and approval
- **Date:** 31 December 2026
- **Decision owner:** Product owner; Android/ML engineering; privacy/security reviewer
- **Scope:** Quran First AI feasibility branch, Android integration of Tilawa v6
- **Related decisions:** DEC-010 (OPEN), DEC-017 (DECIDED), DEC-026 (DECIDED), DEC-027 (DECIDED), DEC-028 (DECIDED)

## Context

The product owner clarifies that the entire application need not be permanently offline. The non-negotiable requirement is on-device inference: recitation audio and user/voice-derived data remain local, and inference must not depend on a network service. The owner selected option B for distribution: include the Tilawa streaming model, verifier, and Quran reference in the distributed Android application package, rather than downloading them at runtime. Telemetry and report upload remain disabled under Quran First's local-data baseline. The audited Tilawa Android SDK 3.1.0 defaults to a hosted asset base, declares `INTERNET`, and enables anonymous telemetry. Its Android instrumentation test demonstrates a local asset source by copying the stream model, verifier and Quran reference into a local registry directory, then passing that directory's `file://` URI as `assetBase` with `telemetry = false`.

The upstream source audited for this ADR is repository `yazinsai/tilawa`, branch `main`, commit `1250b002f6dfb47dfa79adadc06a291299e9f13a`. The Android SDK release documented there is `dev.tilawa:tilawa-android:3.1.0` and is marked experimental.

## Decision proposal

The product owner has approved **bundling model assets with the Android application** (DEC-028). The following technical integration remains proposed and requires implementation and device verification:

1. Pin the Android SDK/core release and source revision; no dynamic versions.
2. Bundle all required model and Quran reference assets in the distributed application package. Do not download model weights or the Quran reference at runtime. Do not commit model binaries to the Phase 0 source branch; use a controlled, rights-cleared release packaging input and verify hashes before assembly.
3. Copy the files into an app-private local registry directory with the exact registry-relative layout and pass its `file://` URI through `TilawaOptions.assetBase`.
4. Always set `telemetry = false` and `recordEvidence = false`. Do not expose/invoke Tilawa's report upload API.
5. Remove `android.permission.INTERNET` from the final merged application manifest if no other approved application feature needs it. If another feature does need internet, isolate and test that path; Tilawa must still never require network access.
6. Verify SHA-256 and byte count for bundled/source assets and cached copies before inference. Prefer an upstream/forked SDK fix for cache-hit re-hashing because the audited Android host checks cached file size but returns without re-hashing when the length matches.
7. Keep Tilawa behind Quran First's app-owned verifier/runtime interface. No Tilawa SDK types leak into domain contracts.

DEC-028 approves only the distribution direction (bundled model assets). This ADR's implementation details remain PROPOSED. Neither DEC-028 nor this ADR approves production model use, automatic qualification, tajwid feedback, or any Focus/progress side effect. DEC-010 remains OPEN.

## Options considered

| Option | Assessment |
|---|---|
| Use SDK defaults (download from tilawa.dev; telemetry on) | Rejected: runtime model download conflicts with the owner's bundled-asset choice, and telemetry conflicts with the local-data baseline. |
| Local `file://` asset base, bundled assets, telemetry disabled | Recommended technical path: follows an upstream Android device-test pattern; assets are included in the app package and loaded locally. |
| One-time internet download, then cached local use | Not selected: the owner chose bundled assets, so runtime model downloads are unnecessary and should not be implemented. |
| Fork/patch SDK with a formal local model-directory API and cache re-hashing | Preferred hardening if upstream does not provide a stable supported API; carries fork maintenance cost. |

## Consequences

**Positive**
- Model initialization and inference can run without a runtime network dependency when bundled assets are loaded locally.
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

- Install the distributed app package, disable network, and verify bundled model initialization.
- Local model/reference load and recitation inference with no network access.
- Force-stop/reopen and repeat while offline.
- Missing/corrupt local assets fail closed without network fallback.
- Same-length cache corruption is detected.
- Inspect the final merged manifest. Retain `INTERNET` only if another approved app feature needs it; Tilawa inference and asset loading must not use network.
- Network capture shows no Tilawa asset download, telemetry, report upload, or user/voice-derived data egress. Other separately approved app network features are assessed independently.
- Representative physical Android performance, memory, package size, battery and thermal measurements.

## Packaging, licensing and commercial release gate

The source-level rights and packaging audit is in [Tilawa v6 Packaging and Commercial Redistribution Audit](../TILAWA-V6-PACKAGING-LICENSE-AUDIT.md). DEC-028 approves the bundled distribution direction only. DEC-029 remains BLOCKED: do not ship or commercially distribute the assets until actual AAB/APK size and install-time asset tests, exact hashes, full SBOM/notices, Tanzil derivative permission, training-data consent-chain evidence and legal/IP sign-off are complete.

## Approval

**Product-owner decision:** DEC-028 ACCEPTED for bundled model distribution only. **ADR technical implementation:** PROPOSED.  
The bundled-asset direction is approved; exact SDK integration, dependency/rights review, cache hardening, package-size measurement and on-device inference tests remain open. Tilawa is not an offline-verified or production-approved dependency.
