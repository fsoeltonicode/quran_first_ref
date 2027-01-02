# P2.1 Repository & PoC Evidence Audit

**Status:** Audit closeout snapshot — 2 January 2027  
**Repository:** `fsoeltonicode/quran_first_ref`  
**Scope:** `main`, frozen Android Focus prototype, and active Quran + Tilawa integration  
**Purpose:** Establish a traceable technical baseline for product-scope and production-architecture work. This report is not a production-readiness approval.

## 1. Executive conclusion

P2.1 establishes that the repository contains useful, separable technical evidence from two prototypes:

1. **Android Focus prototype** demonstrates a best-effort user-selected-app overlay flow and a single-owner Focus state model. It is a reference implementation, not an operating-system lock, and its device/OEM/policy evidence is too narrow for a production claim.
2. **Quran + Tilawa integration prototype** demonstrates a broad local-first Android integration path: Quran corpus loading, reader/word alignment, microphone/audio processing, a Tilawa SDK adapter, activity orchestration, Focus integration, local storage and tests. It remains experimental. A green hosted CI run proves the tested source/build/test gates for that exact commit; it does not prove recitation qualification quality, legal rights, physical-device compatibility, or release readiness.

**Recommendation:** selectively retain the architectural concepts and tested contracts identified in the reuse matrix. Refactor platform and persistence boundaries where noted. Rebuild production orchestration and qualification policy around approved product decisions. Do not merge either prototype wholesale.

## 2. Evidence snapshot and provenance

| Item | Verified snapshot |
|---|---|
| `main` HEAD | `4946b9fdb4ede25edb5be441e5d150c6027a624a` |
| Focus prototype HEAD | `70d03ebb3ef55b4309e943637613d9b0ccaac468` |
| Frozen Focus reference | `baseline/focus-v1.0.0` at `70d03ebb3ef55b4309e943637613d9b0ccaac468` |
| Tilawa integration HEAD | `31321b1311769375fa49c2a5fb87202b27c61b3e` |
| Latest verified Tilawa CI | Android CI run [#770](https://github.com/fsoeltonicode/quran_first_ref/actions/runs/53264479740), completed **success** on 2 January 2027 |
| CI trigger | Push to `feat/tilawa-quran-integration` |
| CI source commit | `31321b1311769375fa49c2a5fb87202b27c61b3e` |
| Run artifacts | Debug APK and instrumentation test reports; GitHub reported expiry 16 January 2027 |
| Branch governance | Branch protection was reported disabled on the inspected branches at audit time |

Run #770 executed the Android build/lint/unit-test/APK/manifest/privacy/offline-asset validation path and the hosted emulator instrumentation job; both jobs completed successfully. The test-only commit corrected the silence-boundary expectation in `RecitationActivityDetectorTest.kt`: a 1,600-sample chunk at 16 kHz represents 100 ms, so the test now expects the threshold event at the chunk whose end reaches the configured silence threshold. No production algorithm was changed by that correction.

Historical run #601 (commit `c8ed92d000633e53def057cb9dcee910452b0ded`) failed a unit-test boundary expectation and an instrumentation run. Those results apply only to that historical commit. Run #770 supersedes it for the exact current integration HEAD; it does not erase the historical diagnosis or prove behavior outside the executed test matrix.

**Evidence classes must remain separate:** source/unit tests, hosted-emulator instrumentation, physical-device behavior, recitation-quality evaluation, qualified Quran review, licensing, privacy/legal review, and Google Play policy review are different gates. No result in one class substitutes for another.

## 3. Repository and branch findings

- `main` is the shared product, architecture and governance baseline; it does not contain the production Android app implementation.
- `feat/android-focus-prototype` is complete and frozen. `baseline/focus-v1.0.0` is its pinned reference.
- `feat/tilawa-quran-integration` is the active integration experiment and must remain separate until the owner approves the production direction and the relevant gates are satisfied.
- `feat/ai-local-evaluation` is a separate evidence workstream for evaluating the selected Tilawa engine and qualification policy. It is not a competing engine-selection branch.
- `feat/tilawa-mainline-adapter` and open PR #7 are a separate mainline runtime-foundation effort; open PR #6 is a Tilawa main-compliance audit. This P2.1 closeout records the broader Focus + Tilawa PoC audit and must not be treated as replacing those focused reviews.
- Do not cherry-pick or merge complete PoC source trees. Promote approved requirements, contracts, findings and deliberately selected code only.
- Branch protection was disabled on the branches inspected. Treat this as a governance risk; do not enable or alter repository settings without owner approval.

## 4. Focus prototype audit

### 4.1 Demonstrated capabilities

The frozen prototype (reported final version v0.3.2, versionCode 14) contains:

- A scoped launcher/app catalog and explicit multi-select target-app picker.
- Foreground-app observation using `UsageStatsManager`.
- A `TYPE_APPLICATION_OVERLAY` best-effort screen barrier.
- A single Focus state engine/controller responsible for focus transitions.
- Encrypted Room/SQLCipher active-session checkpoint concepts and Android Keystore key wrapping.
- Same-boot and best-effort post-unlock reboot recovery concepts.
- Explicit-stop, Force Stop and Task Manager Stop suppression/recovery handling.
- Minimized local diagnostics.

The prototype's device report identifies Samsung Galaxy A52 / SM-A525F on Android 14 (API 34). Manual checks reported target picker behavior, Instagram/TikTok overlay behavior, overlay disappearance after leaving a target, and session/reboot recovery.

### 4.2 Evidence limitations

- The device evidence is one model/OS combination, not an OEM compatibility matrix.
- The JSON evidence records five attach/draw-confirmed/not-attached cycles and a normal stop. It marks `foregroundProbeOutcome` and `pickerOutcome` as `NOT_TESTED`; package identities are omitted.
- Recovery success is owner-reported in the evidence context, not machine-verified by the JSON record.
- An overlay is not package suspension and cannot prevent system navigation, Settings, permission revocation, force stop, uninstall, or other OS-level escape paths.
- Consumer Play distribution and policy acceptability have not been established.

### 4.3 Focus audit conclusion

Retain the state-ownership and best-effort overlay concepts. Rework the controller contract and persistence/recovery design against the normative architecture and open decisions. Treat the overlay host, foreground monitor, launcher discovery, lifecycle service and boot handling as platform adapters requiring fresh acceptance tests. Do not reuse prototype UI/debug controls as production UI.

## 5. Tilawa integration prototype audit

### 5.1 Demonstrated capabilities

The integration branch includes:

- Native Android/Kotlin app structure with presentation, application, domain, data, Android platform and diagnostics boundaries.
- Bundled MSI Usmani Arabic text and Kemenag translation snapshots, with corpus validation for chapter count, explicit chapter/ayah keys, 6,236 ayahs and contiguous verse numbering.
- Quran Reader and `QuranWordAligner`, aligning Tilawa word positions to displayed MSI text through normalized characters/edit-distance. Unmappable positions fail closed rather than highlighting an arbitrary word.
- Microphone capture and activity detection.
- Tilawa Android SDK integration pinned to `dev.tilawa:tilawa-android:3.1.0`, Tilawa v6 Lite, verifier and `ref-v6-45`.
- App-owned adapter/orchestration, provisional live feedback, terminal assessment handling, Focus module integration, local persistence and tests.
- Offline/local asset handling, telemetry disabled, and merged-manifest validation that no `INTERNET` permission is present in the tested artifact.

### 5.2 Adapter and event-contract requirements

The adapter must preserve the following semantics and test them explicitly:

- Map activity/session types without conflating free recitation and declared memorization passages.
- Validate one-surah passage constraints; cross-surah journeys are app orchestration across sequential sessions.
- Preserve raw JSON and unknown event types; map unknown semantics to uncertainty rather than success.
- Handle terminal event semantics and deduplicate overlapping stream/end results.
- Subscribe to the event stream before pushing audio.
- Push ordered, suspendable mono 16 kHz Float32 audio chunks.
- Distinguish normal stream end, explicit stop, interruption, cancellation and technical failure.
- Keep cancellation as cancellation; do not turn SDK exceptions into a successful assessment.
- Never infer a matched passage from an empty event stream or from the absence of reported mistakes.
- Keep provisional live feedback distinct from terminal assessment.

The current prototype intentionally leaves `matchedAyahs` empty and does not emit a positive MATCHED completion without positive completion evidence. This is the correct fail-closed direction, not a missing success state to be filled by assumption.

### 5.3 Technical gaps observed

- Asset identity must cover the complete model, verifier, reference, SDK/runtime and configuration set, not just one asset.
- Audio flow needs an explicit end reason and deterministic drain/cancel semantics.
- SDK event stream and return values may overlap; terminal-event deduplication must be deterministic.
- The presence of Room/database/key classes alone does not prove that the active application composition root wires durable Focus checkpoint storage and recovery. The audited composition path used an in-memory Focus state store; durable recovery must be proven behaviorally.
- MSI display coordinates and Tilawa reference coordinates require a complete, versioned, checksummed mapping and rights review.
- SDK adoption does not itself establish legal distribution rights, public-release approval, automatic qualification or tajwid judgments. Distribution-rights follow-up is assigned to the designated release owner; engineering may continue technical integration without representing rights as verified.

## 6. Privacy and offline boundary

**AI execution boundary:** Quran recitation inference must run on-device. Raw audio, temporary audio buffers, transcripts, phoneme/embedding representations and user-linked inference inputs must not be sent to a cloud AI service. The product does not require every app function to be offline: internet access may be used for non-AI functions such as approved content or model-asset downloads, subject to a documented data-flow and privacy/security review. Network availability must never trigger cloud inference or a paid remote AI API as a fallback.

The existing privacy baseline remains in force for user-generated/user-linked data and prohibits remote analytics, telemetry, remote crash reporting, advertising and unapproved data uploads. For the tested Tilawa CI artifact, the workflow checks the merged manifest for absence of `INTERNET` and validates pinned offline assets. This is useful source/build evidence, but it does not prove that every future non-AI network path is safe. Any permitted network path must be explicit, limited to its approved purpose and tested; dependency/SBOM review and runtime network observation remain necessary. Do not include recordings, private evaluation data, personal identifiers or selected-app package identities in repository files or CI artifacts.

## 7. Product decisions and gates carried forward

The Decision Register remains authoritative. In particular:

| Decision | Current status | P2.1 consequence |
|---|---|---|
| DEC-001 Focus feasibility/distribution | BLOCKED | Focus is not approved as a production enforcement promise |
| DEC-002 package visibility/app picker | OPEN | Select the narrowest compliant discovery mechanism |
| DEC-003 foreground/background execution | BLOCKED | No persistent monitor design is approved |
| DEC-004 overlay evidence | OPEN | Preserve best-effort and unknown states |
| DEC-005 timer semantics/recovery | OPEN | Do not freeze timer/reboot behavior yet |
| DEC-006 Quran source rights | BLOCKED | No public/commercial content distribution clearance |
| DEC-007 page-to-ayah map | BLOCKED | Page selection remains gated |
| DEC-008 sequential journey cursor | OPEN | Define product rules before implementation |
| DEC-010 Tilawa engine | DECIDED for architecture; release gate OPEN | SDK 3.1.0 is fixed behind a thin app-owned adapter; verify asset identity/integrity, on-device execution and device performance. Distribution-rights clearance is assigned to the designated release owner, not the engineering selection workstream |
| DEC-011 qualification policy | BLOCKED | AI cannot grant Focus access or verified progress |
| DEC-012 quality threshold/challenge set | BLOCKED | No production accuracy/qualification claim |
| DEC-013 pronunciation/tajwid | DEFERRED | Keep product feature disabled |
| DEC-014 local store/encryption | OPEN | Do not finalize production persistence choice |
| DEC-015 backup/retention/deletion/export | OPEN | Must be approved before production |
| DEC-016 Indonesian privacy/legal review | BLOCKED | No beta/public release approval |
| DEC-017 privacy / no-telemetry baseline | DECIDED | No cloud AI inference, user-data upload, remote analytics, telemetry, remote crash reporting or advertising; approved non-AI network paths may be considered explicitly |
| DEC-018 minimum OS/device support | OPEN | No final device floor |


The current authoritative Decision Register does not contain a separate DEC-029 entry. Asset/runtime distribution rights are therefore recorded here as an evidence requirement within DEC-010's release gate, not as a new or separately approved decision.

## 8. P2.1 exit assessment

| Exit criterion | Result | Notes |
|---|---|---|
| Repository and branch roles inventoried | PASS | Current roles and exact refs recorded |
| Focus PoC evidence reviewed | PASS WITH LIMITATIONS | One-device/manual evidence; no OEM or policy clearance |
| Tilawa PoC architecture/capabilities reviewed | PASS WITH LIMITATIONS | Broad integration exists; experimental/release gates remain |
| Latest integration CI verified | PASS | Run #770, exact HEAD, both build and instrumentation jobs succeeded |
| Reuse/refactor/rebuild recommendations produced | PASS | See `PRODUCTION-REUSE-MATRIX.md` |
| Technical gaps and blockers registered | PASS | See `TECHNICAL-GAP-REGISTER.md` |
| Next-phase work sequenced | PASS | See `PHASE-2-DEVELOPMENT-BACKLOG.md` |
| Production architecture/product scope approved | NOT IN P2.1 | P2.2/P2.3 and owner approvals required |
| Production branch/implementation authorized | NO | No production branch created |

**P2.1 status: DOCUMENTATION CLOSEOUT COMPLETE; PRODUCTION READINESS NOT ESTABLISHED.**

## 9. Audit exclusions

This closeout did not:

- Merge, rebase, cherry-pick, reset or otherwise modify either PoC branch.
- Change application source, Android manifest, dependencies, assets, Gradle workflows or CI configuration.
- Run a new Android build, unit test, emulator test or physical-device test from this documentation branch.
- Approve Quran content rights, SDK/model/runtime rights, Play policy, legal/privacy compliance, religious review, or model qualification.
- Create a production implementation branch or authorize production code.

Re-check live refs and matching Actions runs before using this point-in-time snapshot for a later release decision.
