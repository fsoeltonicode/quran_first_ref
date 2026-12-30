# AI Evaluation — Phase 0: Repository, Architecture, and Experiment Readiness

**Status:** Staged architecture approved; Phase 0 readiness gates remain open; no AI implementation or benchmark is claimed  
**Branch:** `feat/ai-local-evaluation`  
**Date:** 31 December 2026  
**Product direction:** Passage/content evaluation first; pronunciation and tajwid as a separate later capability

## 1. Purpose

Phase 0 establishes a safe, architecture-compliant starting point for the Quran First local AI feasibility experiment. It verifies the repository baseline, records the staged product direction, maps the AI work to the normative architecture, and defines the evidence required before model inference or human-recording evaluation begins.

Phase 0 is preparation. It does not install a model/runtime, collect recordings, create a production verifier, or claim that AI evaluation has passed.

## 2. Verified repository baseline

The following facts were checked against live GitHub branch contents:

| Item | Verified state |
|---|---|
| Repository | `fsoeltonicode/quran_first` |
| AI branch | `feat/ai-local-evaluation` |
| Main baseline at sync | `c0df4b39a4d8a4aaad346a1bafce5db42f91cd94` |
| AI branch before sync | `c9952c5c6055521ed39f0d5c6d704f4757b31fb3` |
| Sync commit | `01a6e8a4a7dd4da8dfbf42d532aa199a602e7149` |
| AI branch tree at sync | `d6687c9420f74f7ac8c441b2ba8ec577867e6adf` |
| Shared baseline documents | AGENTS, README, Document 05, Decision Register, and Document 10 had identical blob SHAs on main and AI branch |
| AI source code | No app source, model assets, or runnable evaluation harness in the AI branch tree at the time of audit |
| AI GitHub Actions | No `.github/workflows` directory or AI-specific workflow on the AI branch |
| AI workflow runs | No push or pull-request workflow runs for the audited AI branch head |
| Open PRs | None at the time of audit |

The merge commit above preserved the AI branch tree and added the current main commit as an ancestor. It did not copy or remove files from the Android Focus branch.

The Android Focus branch is a separate workstream. It currently contains an Android application prototype, tests, and an Android CI workflow. That workflow is configured for `main` and `feat/android-focus-prototype`; it is not an AI evaluation workflow and its results are not evidence of AI model quality. Do not copy its source tree or claim its CI as AI validation.

Re-check all branch heads, PRs, and workflow runs before each later implementation task; this section is a dated audit record, not a permanent live-status guarantee.

## 3. Normative architecture mapping

Follow `AGENTS.md` and `docs/05-technical-architecture.md`:

- One native Android application, modular monolith, one app Gradle module initially.
- Kotlin for the Android prototype.
- Presentation -> application/use cases -> domain; data and platform adapters implement inward-facing interfaces.
- Domain rules are pure Kotlin and cannot import Android, UI, persistence, network, or model-runtime APIs.
- Model inference is behind an app-owned verifier/runtime boundary.
- No microservices, backend, cloud inference, user-data sync, telemetry, remote analytics/crash reporting, advertising SDK, or remote diagnostics.
- Add no library, model runtime, database, Gradle module, permission, network endpoint, or SDK until its relevant ADR is approved.
- Do not assume the UI toolkit, DI framework, persistence technology, audio format, or model/runtime is approved merely because another branch uses it.

### Proposed logical AI boundaries

| Package/area | Responsibility | First implementation rule |
|---|---|---|
| `domain.verification` | Pure Kotlin request/result types, prototype result vocabulary, deterministic assessment rules | Build/test pure rules before platform or model adapters |
| `application.verification` | Orchestrate an attempt and combine verifier evidence | No Focus/timer/progress side effects |
| `platform.android.audio` | Explicit, visible, user-started audio capture and lifecycle-safe stop/cancel | No hidden/background recording |
| `verification.runtime` | Pinned local model loading and inference adapter | Runtime replaceable; no network inference |
| `data.quran` | Canonical passage/content repository adapter | Use only a verified, licensed edition/reference |
| `ai-evaluation` | Non-sensitive manifests, evaluation tooling, metric definitions, reports | Never store raw/private evaluation inputs |

These are package responsibilities, not a mandate to create multiple Gradle modules. The first Android AI harness, if approved, should remain one app module and must not implement Focus behavior.

## 4. Staged capability plan

### Stage 1 — passage/content evaluation (first)

- Candidate Quran-specific ASR model produces an estimated recited sequence.
- Deterministic sequence/passage analysis measures coverage, order, omission, insertion, substitution, repetition, and incomplete attempts.
- Preserve raw model output as evaluation evidence within the controlled environment; do not commit transcripts or recitation-derived private data.
- Treat ASR output, WER/CER, and forced alignment as limited technical evidence, not proof of pronunciation correctness.
- Use only prototype outcomes: `PROTOTYPE_MATCH`, `PROTOTYPE_MISMATCH`, `PROTOTYPE_UNCERTAIN`, `TECHNICAL_FAILURE`.

### Stage 2 — pronunciation and tajwid research (later)

- Define one feature at a time with qualified Quran reviewers and a documented rubric.
- Build a separate, rights-cleared and consent-governed annotation/evaluation set.
- Evaluate per-class precision/recall, false flags on valid recitation, missed errors, uncertainty, calibration, subgroup/device robustness, and confidence intervals.
- Keep each unvalidated category disabled and its output out of user-facing corrections.
- Do not use Stage 1 ASR text matching as evidence that Stage 2 has passed.

### Stage 3 — bounded decision

A positive prototype recommendation can support only limited non-gating shadow evaluation. Production qualification, progress mutation, Focus access release, and public release require separate explicit owner approval and all applicable Decision Register gates.

## 5. Phase 0 work packages

| ID | Work package | Required output | Exit condition |
|---|---|---|---|
| P0-A | Repository and branch audit | Dated branch/head/tree/PR/workflow snapshot | Live state checked; workstream boundaries confirmed |
| P0-B | Architecture mapping | This document and ADR-0011 | Boundaries and dependency direction documented; ADR approved before implementation |
| P0-C | Product capability staging | Stage 1/Stage 2 scope and non-goals | Owner direction recorded; no implication that tajwid is initially enabled |
| P0-D | Model/runtime readiness | Empty pinned-asset manifest template and rights checklist | Exact revisions, checksums, license/provenance and runtime decision identified before Stage A |
| P0-E | Dataset governance readiness | Dataset/split metadata template and consent/retention checklist | No human recording before purpose, consent, access, retention, deletion and reviewer roles are approved |
| P0-F | Evaluation design | Metric and statistical-analysis plan | False-qualified target, challenge-set size, confidence method and subgroup plan pre-registered before final evaluation |
| P0-G | Validation execution plan | CI-safe test scope and controlled-device test plan | Synthetic/cleared fixtures only in CI; private recordings remain outside GitHub/CI |

## 6. Model and runtime guardrails

DEC-010 remains OPEN.

### DEC-026 — Product-owner-approved Stage A candidate shortlist (31 December 2026)

- **Primary feasibility candidate:** Tilawa v6 (Quran-specific streaming recitation tracker/verifier).
- **Independent comparator:** Abdou Quran-ASR Small (Quran-specific ASR transcript baseline).
- This is the owner-approved shortlist recorded in DEC-026 for controlled feasibility evaluation only. It does not approve a production model, exact checkpoint, Android SDK, runtime, dependency, license, dataset, quality threshold, or user-facing capability.
- Tilawa v6 and Abdou must be pinned to exact revisions/artifacts and SHA-256 checksums before any smoke inference. Review model/code/tokenizer/reference licenses and provenance separately.
- Tilawa Android SDK is a privacy-sensitive integration candidate: inspect the exact SDK version, default telemetry, manifest permissions, asset-download endpoints, local cache behavior, and all transitive/native dependencies. Disable telemetry explicitly and verify no outbound user/device-linked data. Prefer an approved inbound-only asset path; no user recitation or derived data may leave device.
- Abdou must be evaluated through a separately reviewed local runtime; sherpa-onnx remains a candidate only, not an approved dependency.
- Do not compare vendor-published metrics as if they were a head-to-head result. Stage B must use the same approved evaluation partitions, task definitions, and target-device conditions.
- Stage A is blocked until Phase 0 gates and any required technology ADR approvals are met. No human recordings until dataset governance is approved.


The approved Stage A shortlist is Tilawa v6 primary and Abdou Quran-ASR Small comparator. Any additional candidate or runtime requires its own review and approval; no Android Focus branch decision is automatically inherited by this branch.

Before Stage A, pin and independently review:

- model checkpoint/revision and SHA-256 for every file;
- tokenizer/vocabulary/decoder and their revisions/hashes;
- preprocessing and feature-extraction implementation/configuration;
- runtime release, Android bindings, native binaries, ABI and dependency inventory;
- conversion/quantization tool versions and output hashes;
- source and training-data provenance where available;
- commercial use, redistribution/bundling, modification/conversion, and notice obligations;
- Quran reference edition/version/checksum and rights for local caching/offline use.

No model weights or native runtime binaries are to be committed in Phase 0.

## 7. Dataset and privacy guardrails

- Begin with synthetic or public fixtures only where rights and suitability are confirmed.
- Human recordings require explicit informed consent, documented purpose, lawful basis review, access controls, retention/deletion owner and date, and a separate no-training/no-secondary-use rule unless separately approved.
- Keep raw audio, transcripts, recognized words, phonemes, embeddings, confidence values, raw tensors, voice-derived diagnostics, speaker identities, and private labels outside GitHub and CI.
- Use speaker-disjoint train/development/calibration/final-test partitions; keep a separately locked critical challenge set.
- Do not tune thresholds or rules on the final held-out test.
- For Tilawa, model and Quran-reference assets are bundled in the app package under DEC-028; do not download them at runtime. Any unrelated approved content/update network flow must be separate and must never transmit user or stable device identifiers.
- Prove offline inference and inspect actual network traffic around startup, download, recording, inference, failure, cancellation and cleanup.

## 8. CI and validation boundary

No AI workflow exists on `feat/ai-local-evaluation` at the time of this audit.

The Android Focus branch's `android-ci.yml` is not a substitute: its branch filters do not include the AI branch, and its job validates Android Focus source/build behavior rather than model quality or private-data handling.

When an AI workflow is designed, it may run:
- formatting/static checks and pure domain tests;
- manifest/schema validation;
- deterministic metric tests using synthetic or explicitly cleared fixtures;
- documentation/link checks.

It must not receive private recordings, restricted datasets, identifiable labels, transcripts, embeddings, or voice-derived diagnostics. Device performance and offline/network tests require a separately approved controlled environment and must be reported separately from CI.

Do not add a workflow until its scope, triggers, permissions, dependencies, artifact retention and privacy boundaries are reviewed.

## 9. DEC-027 and DEC-028 — On-device inference and bundled model distribution

The product owner clarifies that the entire app need not be permanently offline; Tilawa inference must run on-device and must not require a network service. Under DEC-028, the streaming model, verifier and Quran reference are to be bundled in the distributed Android application package, with no runtime model download. Telemetry and report upload remain prohibited.

The source-level integration audit is recorded in [Tilawa v6 Android On-Device Integration Audit](TILAWA-V6-ANDROID-OFFLINE-AUDIT.md). It inspected upstream `yazinsai/tilawa` commit `1250b002f6dfb47dfa79adadc06a291299e9f13a` and Android SDK `3.1.0`. The upstream Android device test demonstrates a local `file://` registry and `telemetry = false`; the published SDK still defaults to a hosted asset base and telemetry on, and has no dedicated Android `modelDir` API. A cache-hit integrity caveat is also recorded.

[ADR-0012](adr/0012-tilawa-v6-android-offline-asset-loading.md) records DEC-028's approved bundled-asset distribution direction. Its specific SDK integration, `file://` `assetBase`, telemetry configuration, cache-integrity and manifest details remain PROPOSED and require technical review before implementation.

The current v6 asset manifest observed upstream is:
- stream model: 25,730,001 bytes, SHA-256 `fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0`;
- verifier: 13,692,713 bytes, SHA-256 `292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a`;
- Hafs reference: 2,274,422 bytes, SHA-256 `09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08`.

These are source-audit observations, not yet a Quran First pinned asset manifest or a license clearance.

## 10. Phase 0 exit checklist


Phase 0 is ready to close only when:

- [ ] Current AI branch is synchronized with the intended shared baseline without force-push or loss of AI-specific files.
- [x] ADR-0011 is explicitly accepted by the product owner on 31 December 2026; model/runtime and production gates remain separate.
- [ ] The staged content-first / pronunciation-later scope is reflected in the active AI handoff and evaluation instructions.
- [x] Stage A candidate shortlist is recorded by owner decision (Tilawa v6 primary; Abdou Quran-ASR Small comparator); exact revisions, runtime/SDK approval, checksums, and license clearance remain outstanding.
- [x] On-device inference and local-data boundary are recorded (DEC-027).
- [x] Model distribution is decided: bundle model, verifier and Quran reference in the Android app package (DEC-028).
- [ ] Release packaging source, exact artifact revisions, checksums, notices and rights are approved; model binaries remain out of the Phase 0 source branch.
- [ ] Technical implementation details in ADR-0012 are reviewed and accepted before SDK integration.
- [ ] Exact SDK/core artifacts, all transitive/native dependencies, licenses and provenance are pinned and reviewed.
- [ ] Bundled assets are loaded locally and their checksums verified by Quran First.
- [ ] On-device inference works with network disabled; merged-manifest, network-capture and cache-tamper tests pass on representative Android devices.
- [ ] Quran reference data and page-map rights gates are acknowledged; no undocumented source is used.
- [ ] Dataset consent, lawful-basis, access, retention, deletion and qualified-review responsibilities are assigned before human data collection.
- [ ] Metric/statistical plan is defined before final challenge-set evaluation.
- [ ] AI CI scope is privacy-safe and separate from controlled device/offline evaluation.
- [ ] All test and benchmark statuses remain NOT_RUN until supported by actual evidence.

## 10. Packaging and commercial redistribution gate

See [Tilawa v6 Packaging and Commercial Redistribution Audit](TILAWA-V6-PACKAGING-LICENSE-AUDIT.md). DEC-028 approves bundled distribution direction only. DEC-029 keeps commercial release BLOCKED until actual AAB/APK size and install-time asset tests, exact hashes, full SBOM, Tanzil derivative permission, training-data consent-chain attestation, attribution notices, and legal/IP sign-off are complete. The present size figures are upstream estimates, not a Quran First build result.

## 11. Next phase after approval

After Phase 0 approval, begin Stage A of `docs/PROTOTYPE-AI-VERIFICATION.md`:

1. Create the exact model/runtime/asset manifest with revisions and checksums.
2. Complete model, tokenizer, runtime, native binary, conversion-tool, training-data and Quran-reference rights review.
3. Prepare only a small synthetic or rights-cleared smoke fixture.
4. Implement a minimal offline load/inference smoke path in the approved harness.
5. Verify repeatability and no inference-time network activity.
6. Record the exact environment, outputs, limitations and evidence in `docs/AI-EVALUATION-LOG.md`.

Do not start human-recording Stage C until the dataset governance gate is approved. Do not start pronunciation/tajwid model work until Stage 2 feature definitions and expert-review requirements are approved.

## 11. References

- `AGENTS.md`
- `README.md`
- `docs/05-technical-architecture.md`
- `docs/07-ai-recitation-verification-specification.md`
- `docs/PROTOTYPE-AI-VERIFICATION.md`
- `docs/09-data-privacy-specification.md`
- `docs/10-testing-release-plan.md`
- `docs/RESEARCH-REFERENCES.md`
- `docs/adr/0011-staged-local-recitation-verification.md`
