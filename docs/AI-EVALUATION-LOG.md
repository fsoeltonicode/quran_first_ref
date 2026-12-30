# AI Evaluation Log — Quran First

**Workstream:** Local Quran recitation/content evaluation feasibility  
**Branch:** `feat/ai-local-evaluation`  
**Purpose:** Record non-sensitive project-level evidence for model/runtime evaluation. This file is not a storage location for audio, transcripts, private datasets, or user diagnostics.

## 1. Evidence and privacy rules

- Do not commit raw recordings, audio buffers, transcripts, recognized words, phonemes, embeddings, confidence values tied to speakers, raw model tensors, voice-derived diagnostics, or private labels.
- Keep private or consent-controlled datasets in the approved access-controlled environment with documented purpose, access, retention, and deletion.
- Repository records may contain non-identifying aggregate counts, dataset/split manifest identifiers and checksums, model/runtime revisions and checksums, license references, metrics, confidence intervals, and evidence links approved for sharing.
- Do not upload private evaluation inputs to GitHub Actions. Use CI only with synthetic/public/cleared fixtures and compatible runners. Device/offline tests must name their controlled environment.
- Do not report an evaluation as PASS when the model, dataset, reviewer, or required test is absent. Use NOT_RUN, BLOCKED, INCONCLUSIVE, or FAIL as appropriate.
- This log records evidence, not approval. Decision Register status and explicit product-owner decisions remain authoritative.

## 2. Current checkpoint

### Phase 0 architecture audit — 31 December 2026

- Repository and normative documents reviewed: `AGENTS.md`, `README.md`, Documents 01–10 as relevant, `DECISION-REGISTER.md`, AI prototype plan, AI handoff/start instructions, research references, and ADR-0004 on the separate Android Focus branch.
- AI branch synchronized with the current `main` ancestry by merge commit `01a6e8a4a7dd4da8dfbf42d532aa199a602e7149`; the AI-specific tree was preserved and shared baseline file blobs were already identical.
- AI branch tree at audit: documentation only; no Android source, model assets, runnable evaluation harness, or AI workflow.
- Android Focus branch has a separate Android prototype and CI workflow. It is not copied into this branch and its build results are not AI model-evaluation evidence.
- Product owner selected the staged direction: passage/content matching first; pronunciation/tajwid as a separate later capability. ADR-0011 is ACCEPTED for architecture direction only.
- No model was downloaded, no recording was collected, no inference was run, and no benchmark or privacy/network test was performed.

| Area | Required evidence | Current status | Notes |
|---|---|---|---|
| Evaluation harness | Reproducible offline runner and versioned run output | NOT_RUN | No verified benchmark result recorded in this log |
| Candidate model | Exact revision, artifact hashes, tokenizer/vocabulary, output contract | NOT_RUN | DEC-026 shortlist: Tilawa v6 primary; Abdou Quran-ASR Small comparator. No production model selected |
| Runtime and native assets | Exact version/ABI, binaries, dependencies, build provenance, checksum | NOT_RUN | DEC-010 remains OPEN |
| Licensing and provenance | Model, code, tokenizer, runtime, data, conversion, and derived-asset rights | NOT_RUN | Public availability is not commercial clearance |
| Dataset governance | Consent/rights, purpose, access, retention, deletion owner | NOT_RUN | Keep recordings outside GitHub |
| Data partitions | Speaker-disjoint train/dev/calibration/final test and locked challenge manifest | NOT_RUN | Do not tune on final test |
| Ground truth | Rubric, qualified reviewers, adjudication, disagreement handling | NOT_RUN | Required for qualification-related claims |
| Content/sequence quality | Coverage, order, omissions, insertions, substitutions, repetitions, incomplete passages | NOT_RUN | WER/CER are supporting diagnostics only |
| Safety-critical metrics | False-qualified, false-not-qualified, uncertain, technical failure, confidence intervals | NOT_RUN | DEC-012 remains BLOCKED |
| Calibration | Calibration method, reliability report, frozen thresholds | NOT_RUN | No numeric threshold approved |
| Pronunciation/tajwid | Separate annotated data and class-specific expert approval | NOT_RUN | DEC-013 is DEFERRED |
| Device performance | Load time, p50/p90/p95 latency, memory, size, battery, thermal behavior | NOT_RUN | Test low/mid/high device classes |
| Offline and privacy | Network-disabled inference and network inspection | NOT_RUN | No outbound user or voice-derived data |
| Decision review | ML/Android, qualified Quran reviewer, privacy/licensing, product-owner review as applicable | NOT_RUN | No production approval |

## 3. Decision Register snapshot

Re-check `docs/DECISION-REGISTER.md` before each evaluation cycle.

| Decision | Recorded status | Evidence still required |
|---|---|---|
| DEC-010 — AI model/runtime baseline | OPEN | Exact revisions/checksums, model/code/runtime/tokenizer rights and provenance, offline test, device benchmark |
| DEC-011 — Qualification policy | BLOCKED | Product rules and qualified Quran reviewer approval for completion, accepted variants, waqf/resumption, retries, and feedback |
| DEC-012 — Quality threshold/challenge set | BLOCKED | Pre-registered false-qualified risk target, challenge-set size, statistical method, held-out results, confidence intervals |
| DEC-013 — Tajwid/pronunciation | DEFERRED | Separate feature definitions, annotated ground truth, class metrics, accepted variants, qualified approval |
| DEC-017 — Local-data/SDK baseline | DECIDED | Preserve no remote analytics/crash/ads and no outbound user-linked data; verify every release/build |

This table is a checkpoint, not a substitute for the live register. Update it only when the authoritative Decision Register changes.

## 4. Candidate model and runtime manifest

Do not treat a candidate as selected until exact revisions and rights have been reviewed.

| Item | Candidate / exact revision | SHA-256 | License/provenance review | Status |
|---|---|---|---|---|
| Tilawa v6 primary candidate | Android SDK 3.1.0; upstream source commit `1250b002f6dfb47dfa79adadc06a291299e9f13a`; stream/verifier v2; ref-v6-45 (Quran First pin pending) | Stream `fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0`; verifier `292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a`; reference `09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08` | NOT_REVIEWED; source-level audit only, commercial and bundling rights still need review | NOT_RUN |
| Abdou Quran-ASR Small comparator | Exact checkpoint TBD | TBD | NOT_REVIEWED | NOT_RUN |
| Android local runtime / SDK | Tilawa Android SDK 3.1.0; transitive/native dependency inventory and cache-integrity hardening pending | TBD | NOT_REVIEWED | NOT_RUN |
| Tokenizer / vocabulary / preprocessing | Tilawa v6 inventory and exact engine/config hashes pending | TBD | NOT_REVIEWED | NOT_RUN |
| Conversion / quantization tools | TBD | TBD | NOT_REVIEWED | NOT_RUN |
| Quran reference and passage mapping | Tilawa `ref-v6-45` source observed; Quran First rights/edition approval pending | `09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08` | NOT_REVIEWED | NOT_RUN |

Record source URL, exact revision/commit, file hashes, artifact provenance, commercial-use and redistribution terms, ABI/build details, and reviewer/date in the controlled manifest. Do not infer rights from a model-card badge.

## 5. Dataset and evaluation manifest

Metadata only. Never add audio files, speaker names, contact details, or identifiable annotations to this table.

| Dataset/split ID | Purpose | Speaker/session separation | Sample count | Manifest checksum | Rights/consent status |
|---|---|---|---:|---|---|
| TRAIN | Model training or adaptation | TBD | TBD | TBD | NOT_REVIEWED |
| DEV | Development and error analysis | TBD | TBD | TBD | NOT_REVIEWED |
| CALIBRATION | Calibration and threshold selection | TBD | TBD | TBD | NOT_REVIEWED |
| HELD_OUT_TEST | Final generalization estimate | Speaker-disjoint | TBD | TBD | NOT_REVIEWED |
| CRITICAL_CHALLENGE | False-qualified risk challenge set | Locked; no tuning | TBD | TBD | NOT_REVIEWED |

Required controls:
- Define task and label rubric before collection/annotation.
- Record consent, purpose, rights, access group, retention, and deletion plan in the approved governance record.
- Keep speakers disjoint between train and final test; separate sessions/passages where feasible.
- Maintain adjudication and disagreement records without exposing identities.
- Lock the final test and challenge manifests/checksums before the final evaluation.
- Pre-register statistical analysis and thresholds before observing final test results.

## 6. Evaluation cycle record

Duplicate for each cycle. Do not include raw audio, transcript, speaker identity, or other personal data.

### Cycle — [cycle ID]

- Date / responsible owner: [date, role]
- Branch / source commit: [branch, SHA]
- Model / runtime / preprocessing / reference revisions: [exact versions]
- Artifact manifest/checksum: [approved manifest reference]
- Dataset and split manifest version/checksum: [metadata only]
- Environment: [device class, model, OS/API, ABI, power/thermal conditions]
- Network condition: [disabled / controlled / other with reason]
- Test stage: [A / B / C / D / E]
- Test scope and pre-registered criteria: [criteria]
- Sample counts: [by partition, error type, and approved grouping]
- Results: [metrics, confidence intervals, calibration, uncertainty]
- Resource measurements: [load time, latency percentiles, peak memory, package size, battery, thermal]
- Privacy/network result: [method and evidence reference]
- License/provenance review: [status, reviewer, date]
- Tests NOT_RUN / BLOCKED / INCONCLUSIVE: [items and reasons]
- Known limitations / defects: [summary]
- Reviewer/adjudication: [role, decision, date]
- Recommended outcome: [PASS_FOR_LIMITED_SHADOW_EVALUATION / REVISE_AND_RETEST / NO_GO_FOR_AUTOMATIC_QUALIFICATION]

## 7. Metric reporting requirements

For every comparable run, report as applicable:
- false-qualified count/rate with numerator, denominator, and confidence interval;
- false-not-qualified count/rate;
- uncertain and technical-failure counts/rates with reason categories;
- passage coverage and sequence results, including omissions, insertions, substitutions, repetitions, and incomplete attempts;
- class-wise precision/recall and false-flag/missed-error rates for any separately approved pronunciation feature;
- calibration method and calibration metrics;
- sample counts, speaker/session/device distribution, subgroup limitations, and any partition overlap;
- latency percentiles, model load time, memory, model/package size, battery, thermal behavior, and quantization impact.

Do not report aggregate accuracy alone. Do not equate WER/CER with religious or pronunciation correctness. If the critical test sample is too small for the intended risk bound, state that risk remains unproven.

## 8. Exit decision

Use the outcomes defined in `docs/PROTOTYPE-AI-VERIFICATION.md`:

- **PASS_FOR_LIMITED_SHADOW_EVALUATION:** evidence supports only a bounded non-gating shadow evaluation within the tested scope.
- **REVISE_AND_RETEST:** a plausible approach remains, but defined defects or evidence gaps must be addressed.
- **NO_GO_FOR_AUTOMATIC_QUALIFICATION:** current evidence does not support automatic qualification; do not enable access release based on this model.

Any outcome must identify evidence, versions, test scope, limitations, owners, and date. A positive prototype outcome is not production approval and does not enable Focus control or verified progress.


## 9. Owner decision update — 31 December 2026 (DEC-026)

- Approved Stage A shortlist: **Tilawa v6 primary**; **Abdou Quran-ASR Small independent comparator**.
- Approval scope: candidate selection for feasibility planning only. DEC-010 remains OPEN; no production model/runtime, exact artifact, SDK, license, dataset, threshold, or feature is approved.
- Tilawa-specific blockers: pin the exact v6/Android SDK revision; review experimental SDK status, telemetry defaults and opt-out behavior, INTERNET permission, asset hosting/downloads, transitive/native dependencies, local cache and backup behavior; then verify network traffic at the exact build. Telemetry must be disabled and no user/device-linked egress is permitted.
- Abdou-specific blockers: pin exact checkpoint/tokenizer/preprocessing artifacts and hashes; review code, model, training-data provenance, license, conversion terms and runtime compatibility.
- No inference, download, build, benchmark, dataset collection, device measurement, or network test was performed as part of this decision update. All such evidence remains NOT_RUN.
- Stage A remains gated by Phase 0 exit requirements and separate approval for any unresolved SDK/runtime/dependency choice. Human recordings remain blocked pending dataset governance.


## 10. Tilawa v6 Android on-device source audit — 31 December 2026

**Audit status:** SOURCE_AUDIT_COMPLETE; Quran First on-device runtime verification NOT_RUN.  
**Upstream source:** `yazinsai/tilawa`, main commit `1250b002f6dfb47dfa79adadc06a291299e9f13a`; Android SDK documented as `dev.tilawa:tilawa-android:3.1.0`.

Findings:
- Android SDK is documented as experimental, with minSdk 24 and ONNX Runtime Android + embedded QuickJS.
- Default asset base is hosted at `https://tilawa.dev/v6/`; SDK manifest declares `INTERNET`; telemetry defaults on.
- Explicit `TilawaOptions(telemetry = false)` is supported.
- Upstream Android instrumentation test copies the stream model, verifier and Quran reference into a local registry and uses the local `file://` URI as `assetBase` with telemetry disabled. This proves a source-level feasible local asset-loading path; it is not Quran First's test evidence.
- The SDK caches assets in `noBackupFilesDir/tilawa`. On a cache hit, the audited Android host returns when byte length matches; it does not recompute SHA-256 on every cache hit. Cache-integrity hardening is required.
- The Android SDK has no dedicated documented `modelDir` option; local-file `assetBase` is the evidenced path.
- Three observed v6 assets total 41,697,136 bytes: stream 25,730,001; verifier 13,692,713; reference 2,274,422. Hashes are recorded in `docs/TILAWA-V6-ANDROID-OFFLINE-AUDIT.md`.

Product-owner direction DEC-027: Tilawa inference must execute on-device and raw audio/user-derived data must remain local; the entire app need not be permanently offline.

Product-owner direction DEC-028: bundle the streaming model, verifier and Quran reference in the distributed Android app package; no runtime model download. Telemetry and report upload remain disabled.

Bundled distribution is approved by DEC-028. The remaining technical integration is in ADR-0012 (PROPOSED): load packaged assets through a local `file://` `assetBase`, disable telemetry and report APIs, review the merged `INTERNET` permission, and add cache integrity verification.

**Not performed:** no SDK was added to Quran First; no bundled model package was assembled; no app build or inference; no network-disabled device test; no merged-manifest inspection; no network capture; no cache-tamper test; no commercial license clearance. All remain NOT_RUN/BLOCKED pending ADR technical approval and Stage A gates.
