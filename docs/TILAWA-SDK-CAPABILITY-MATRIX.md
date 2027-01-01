# Tilawa SDK Capability Matrix — Quran First

**Status:** Binding integration target selected by product owner on 1 January 2027.  
**Pinned baseline:** `dev.tilawa:tilawa-android:3.1.0` / Tilawa v6 Lite.  
**SDK status:** Experimental. This matrix is not production license or accuracy approval.

## 1. Product decision

Tilawa is the canonical Android recitation-tracking and local assessment engine. Cover every public Android SDK capability relevant and permitted by Quran First's local-only policy. Isolate vendor types behind app-owned ports. Do not select another primary ASR engine for the same scope unless the product owner reopens this decision.

"100% plug-and-play" means complete, testable capability integration and forward-compatible event handling. It does not mean 100% recognition accuracy, universal device support, automatic qualification or production readiness.

## 2. Capability inventory

| SDK capability | Public surface | Quran First contract | Product state |
|---|---|---|---|
| Runtime lifecycle | Tilawa.create/dispose | Managed engine lifecycle port | Required |
| Model identity | model / ModelInfo | Expose id, version, SHA-256, tier, backend | Required |
| Capabilities | Capabilities event | Expose model/reference version, supported/unsupported classes, SDK version/checksum/backend | Required |
| Free recitation | startFreeRecitation | Start without passage; position nullable until locked | Required |
| Declared passage | startMemorization(Passage) | One-surah ayah range, validated before call | Required |
| Multi-surah journey | Not one SDK passage | Sequential sessions and app-owned cursor | Required app orchestration |
| Event stream | session.events | Map typed events; preserve raw JSON/type/version and unknown events | Required |
| Position tracking | Position | Map acquiring/locked/ambiguous/lost, expected/observed candidates, hypotheses, relocation, hold and withdrawn words | Required |
| Checker | Checker | Map id/time/class/location/expected/observed/confidence/occurrence/due/state | Required |
| Memorization errors | wrong_word, omitted_word, added_word, skipped_passage | Preserve provisional and terminal transitions | Required |
| Pronunciation mode | SessionPolicy.Pronunciation | Capability registry and opt-in surface | Supported, disabled pending approval |
| Pronunciation classes | short_vowel, long_vowel, vowel_length, consonant_* variants, consonant_other, missing_shadda, madd_natural, tafkheem, ghunna, qalqalah | Preserve exact class; per-class UI/evaluation | Supported, disabled pending approval |
| Session policy | confirm, minConfidence, countSelfCorrections, evidenceMs, pronunciation | App-owned policy model with validated defaults | Required |
| Audio push | pushAudio(FloatArray, sampleRate) | App-owned 16 kHz mono Float32 chunks, ordered coroutine push | Required |
| SDK microphone | session.listen() | Alternate adapter input after lifecycle/privacy parity tests | Supported, not initial path |
| Session completion | end/isEnded/dispose | Explicit stop drains; interruption cancels without fake terminal result | Required |
| Mistake summary | mistakes() | Reconcile with event history; no mistakes alone is not proof of correctness | Required |
| Loading progress | onProgress | UI progress by model/reference and cache state | Required |
| Runtime providers | cpu/xnnpack/nnapi | Capability-checked options and physical-device benchmark | Evaluate |
| Thread options | threads | Controlled config; no unsupported device assumptions | Evaluate |
| Future options | extra JSON | Versioned extension map; validate before use | Optional |
| SDK errors | TilawaException | Map to app-owned typed failures | Required |
| Evidence recording | recordEvidence/session recording | Off for normal sessions; research-only if separately approved | Disabled |
| Reports | startRecording/report/sendReport | Do not expose while no-egress policy applies | Prohibited in product baseline |
| Telemetry | enabled by default unless telemetry=false | Explicit false on every creation path | Prohibited |
| Model/reference cache | private no-backup cache | Verify assets and cache integrity | Required |
| Schema evolution | Other(type,json), raw json | Unknown events inspectable and non-fatal | Required |

## 3. Exact SDK and asset baseline

- Exact dependency: `dev.tilawa:tilawa-android:3.1.0`.
- SDK documentation specifies minSdk 24; current Quran First prototype minSdk 26 is above it. Final device floor remains open.
- Stream model: 25,730,001 bytes; SHA-256 `fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0`.
- Mandatory verifier: 13,692,713 bytes; SHA-256 `292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a`.
- Reference `ref-v6-45.json`: 2,274,422 bytes; SHA-256 `09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08`.
- Combined pinned assets: 41,697,136 bytes before APK/native runtime overhead.
- Verify exact sizes/hashes before use, keep asset base local (`file://`), disable telemetry, do not call report APIs, and prove offline operation.
- SDK README labels Android SDK experimental. Confirm rights for SDK code, QuickJS, ONNX Runtime, model, verifier, reference and data provenance before commercial bundling/distribution.

## 4. Canonical adapter model

Only Android data adapter imports `dev.tilawa.*`. Expose app-owned contracts equivalent to:
- `RecitationEngine`: initialize, capabilities, model identity, create session, dispose.
- `RecitationSession`: events, pushAudio, end, mistakes, dispose, isEnded.
- `RecitationRequest`: FreeRecitation or DeclaredPassage(surah, fromAyah, toAyah).
- `RecitationPolicy`: confirmation, minimum confidence, self-correction, evidence window, pronunciation.
- `RecitationEvent`: Capabilities, Position, Checker, Other(rawJson), TechnicalFailure.
- `RecitationCapability`: sdkSupported, deviceAvailable, assetsReady, productEnabled, qualificationEligible.
- `RecitationFailure`: permission, microphone, asset/model integrity, unsupported passage, session ended, inference, cancellation, unknown.

Preserve raw SDK event JSON and unknown types. SDK event-channel events and pushAudio/end return values can overlap; de-duplicate deterministically without losing terminal events. Subscribe before first audio push. Never block a real-time audio callback.

## 5. Product capability surfaces

### Tilawah
Free recitation without preselecting passage; live position when locked; candidate/ambiguous/lost feedback otherwise; bounded passage option; honest completion/coverage; stop, review and history.

### Setoran / memorization
Select surah/ayah range; live expected/observed position; provisional checker feedback and later confirmed/resolved/uncertain state; handle omissions/skips confirmed later. Multi-surah journeys use sequential sessions, never one cross-surah passage.

### Pronunciation / tajwid learning
Build future per-class UI using exact SDK classes. Runtime capability discovery may show supported classes. Product enablement remains off until per-class ground truth, qualified Quran review, false-flag/miss-rate and subgroup evidence are approved. Do not advertise complete tajwid grading.

### Progress and Focus
Keep tilawah/memorization policies and progress separate. SDK events are evidence only. App qualification policy decides whether activity qualifies. Focus controller independently decides overlay/access state. No SDK callback directly releases access or changes timer.

## 6. Quran reference/display mapping

Tilawa uses Hafs/Uthmani reference coordinates and 1-based word positions. Keep this separate from Quran First displayed text/page edition (MSI). Build a versioned, checksummed mapping for every supported word coordinate. Include basmala, orthographic variants, repeated words, ayah boundaries and page-map rights. Fail closed when no unique display mapping exists.

## 7. Acceptance test matrix

1. Runtime create/dispose, repeated initialization, cold/cached load and asset corruption recovery.
2. Exact model/verifier/reference sizes and SHA-256.
3. Offline first use after local assets installed; no network egress; telemetry disabled; merged manifest review.
4. Free recitation, declared passage and invalid/empty/reversed passage handling.
5. All position states and candidate/hypothesis mapping; unknown event preservation.
6. All checker classes and state transitions, including late omitted/skipped confirmation and self-correction.
7. Audio order, 16 kHz input, chunk boundaries, silence/noise, microphone failure, cancellation, stop/drain and buffer cleanup.
8. Session policy serialization/defaults, including pronunciation class filters.
9. Pronunciation class tests in research builds; product flag remains disabled until DEC-013 approval.
10. mistakes() reconciliation with event stream.
11. Cross-surah cursor/session transitions and process interruption.
12. CPU/XNNPACK/NNAPI benchmarks on representative low/mid/high devices.
13. MSI display mapping, word/page mapping, basmala, repeated text and unmapped coordinates.
14. Qualification false-pass challenge set, uncertainty, accepted variants, waqf/resumption and qualified reviewer adjudication.
15. No report/telemetry call; no raw audio/transcript/phoneme/embedding/position/confidence/assessment egress.

Source-level or emulator pass is not physical-device, model-quality, religious-review, legal or Play-policy pass.

## 8. Gates that remain mandatory

- **DEC-010:** Tilawa 3.1.0 selected; licensing, provenance, exact assets/runtime and offline/network evidence remain required before release.
- **DEC-011:** separate tilawah/memorization qualification policies and qualified reviewer approval remain BLOCKED.
- **DEC-012:** false-qualified target, held-out challenge set, calibration and confidence intervals remain BLOCKED.
- **DEC-013:** pronunciation/tajwid enablement remains DEFERRED until per-class evidence and approval.
- **DEC-016/017:** Indonesian privacy obligations and no-telemetry/no-egress baseline remain binding.
- **DEC-018:** final minimum OS/device floor and performance profile remain OPEN.

## 9. Upstream references

- [Android SDK README at pinned source revision](https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android/README.md)
- [Android public API at pinned source revision](https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android/tilawa/src/main/kotlin/dev/tilawa/Tilawa.kt)
- [Android event schema at pinned source revision](https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android/tilawa/src/main/kotlin/dev/tilawa/Events.kt)
- [API reference at pinned source revision](https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/docs/api.md)
