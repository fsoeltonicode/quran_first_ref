# ADR-0013: Adopt Tilawa Android SDK as Quran First's canonical recitation engine

- **Status:** ACCEPTED for product architecture and Android integration; production release remains gated.
- **Decision date:** 1 January 2027
- **Decision owner:** Product owner
- **Scope:** Android recitation tracking and local assessment.
- **Pinned dependency:** `dev.tilawa:tilawa-android:3.1.0` (Tilawa v6 Lite).
- **Supersedes:** Undecided primary engine/model choice and generic tiny-vs-small Quran-ASR comparison as the main engine decision.

## Context

Quran First needs local recitation tracking and assessment for Tilawah and memorization/setoran. The previous shared baseline kept the primary model/runtime open and documented a separate tiny/small Quran-ASR comparison. The product owner now directs that all undecided primary recitation-engine design on main be based on Tilawa, with complete plug-and-play coverage for relevant SDK capabilities.

The pinned Android SDK exposes free recitation, declared-passage sessions, live position and checker events, pronunciation mode, model/capability metadata, session policy, audio push, lifecycle, mistake summaries and typed errors. It is experimental, and optional reporting/telemetry conflicts with Quran First's local-only data policy unless explicitly disabled/excluded.

## Decision

1. Adopt Tilawa Android SDK 3.1.0 as canonical Android recitation engine.
2. Build a complete app-owned adapter/capability registry. Only this adapter may depend on SDK types.
3. Preserve raw event JSON and unknown event types.
4. Support free recitation, declared passage, live tracking, checker classes, session policy, model/capability info, audio push, lifecycle, errors and mistake summaries through app-owned contracts.
5. Represent pronunciation/tajwid capability, but keep product enablement off until DEC-013 evidence and qualified approval.
6. Initially use Quran First's app-owned 16 kHz mono microphone pipeline. SDK microphone capture is an alternate only after parity tests.
7. Use locally packaged or approved inbound-only assets with exact size/SHA-256 verification and local file URI. Explicitly disable telemetry. Do not use SDK report upload/evidence recording in product baseline.
8. Keep qualification policy, verified progress and Focus control outside SDK adapter. SDK evidence alone cannot qualify an activity or release app access.
9. Treat one-surah passage as SDK contract. Compose multi-surah journeys from sequential sessions with app-owned cursor.
10. Keep Tilawa Hafs/Uthmani reference distinct from displayed MSI edition and require versioned verified word-coordinate mapping.

## Why

Tilawa provides product-relevant local recitation tracking and acoustic verification. Its typed events expose position, candidate alignment, ambiguity, checker decisions and pronunciation categories. The app can preserve inward architecture by isolating the vendor SDK. Local assets, telemetry disablement and app-owned audio capture can align with no-egress policy, subject to actual runtime/network verification. A complete adapter avoids coupling the product to one narrow prototype.

## Consequences and limitations

- SDK is experimental. This is not a claim of commercial suitability, accuracy, religious authority, device coverage or production readiness.
- Model/verifier/reference assets total 41,697,136 bytes before native runtime/APK overhead. Native ONNX Runtime ABI size and device resource costs require measurement.
- SDK docs specify minSdk 24; current prototype minSdk 26 is above this, but final device support remains open.
- SDK reference is Hafs/Uthmani ref-v6-45, not Quran First's MSI display/page layout. Mapping is a separate integrity requirement.
- Declared passage is one surah. Cross-surah activity requires app-owned orchestration.
- Telemetry is enabled by default unless disabled. Set false explicitly and verify network behavior. Do not call report APIs.
- Pronunciation/tajwid requires per-class ground truth, calibration, false-flag/miss-rate evidence and qualified reviewer approval.
- Automatic qualification remains blocked by DEC-011/012. SDK match is not religious ruling or automatic Focus grant.
- Commercial use, redistribution, bundling and component licenses/provenance must be confirmed before public release.

## Required follow-up

- Implement capability matrix and app-owned adapter.
- Add contract tests for every public SDK capability and unknown-event preservation.
- Complete asset, offline, manifest and network verification.
- Benchmark CPU/XNNPACK/NNAPI on representative physical devices.
- Complete reference-to-MSI word mapping and coverage tests.
- Close DEC-011/012 before automatic qualification; close DEC-013 per class before enabling pronunciation.
- Obtain legal/license and distribution review for SDK code, native dependencies, models, verifier, reference and data provenance.

## Revisit triggers

Reopen if SDK becomes unsupported, license prohibits intended distribution, privacy/network behavior cannot meet local-only requirements, device performance fails approved budgets, a critical quality gate fails or public API changes incompatibly.
