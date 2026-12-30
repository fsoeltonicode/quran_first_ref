# AI Evaluation Handoff — Quran First

**Workstream:** Local Quran recitation evaluation feasibility  
**Branch:** `feat/ai-local-evaluation`  
**Repository:** https://github.com/fsoeltonicode/quran_first  
**Purpose:** Persistent handoff for the AI feasibility experiment. Verify the live GitHub state and evidence before continuing.

## 1. Mission and boundary

This branch is an evidence-producing experiment, not the integrated production application.

The product owner's long-term direction is to support both passage/content evaluation and pronunciation/tajwid assistance, built in stages. Stage 1 evaluates passage/content and sequence matching. Stage 2 researches pronunciation/tajwid as a separate capability with its own feature definitions, qualified ground truth, calibration, and release gates. This direction does not enable tajwid in the initial release or change DEC-013's DEFERRED status.

The immediate Phase 0 baseline and ADR are documented in [AI Evaluation Phase 0](AI-EVALUATION-PHASE-0.md) and [ADR-0011](adr/0011-staged-local-recitation-verification.md). ADR-0011 is ACCEPTED as the staged architecture direction; it does not approve unresolved technology choices.

The experiment must not:
- implement or change Android Focus app selection, Usage Access, overlays, foreground detection, or Focus session behavior;
- unlock selected apps, start timers, or change production verified progress;
- claim that an ASR/content model is a tajwid or pronunciation assessor without separate feature-specific validation and qualified approval;
- upload audio, transcripts, phonemes, embeddings, voice-derived diagnostics, verification outcomes, private dataset material, or user-linked metadata.

The verifier's role is limited to returning a structured prototype assessment. Application policy, Focus control, and progress ownership remain outside the verifier.

## 2. Required reading

Read these live branch files before implementation or evaluation:

1. `AGENTS.md` — shared architecture, privacy, Git, and branch rules.
2. `README.md` — product intent and experiment map.
3. `docs/05-technical-architecture.md` — normative architecture and dependency boundaries.
4. `docs/DECISION-REGISTER.md` — current decision status and evidence gates.
5. `docs/07-ai-recitation-verification-specification.md` — task definition, result model, privacy, and qualification constraints.
6. `docs/PROTOTYPE-AI-VERIFICATION.md` — detailed experiment protocol and output artifacts.
7. `docs/10-testing-release-plan.md` — shared QA strategy and AI evidence track.
8. `docs/RESEARCH-REFERENCES.md` — research provenance and candidate references.
9. `docs/AI-EVALUATION-PHASE-0.md` and `docs/adr/0011-staged-local-recitation-verification.md` — staged architecture and readiness gates.
10. `docs/AI-EVALUATION-START-INSTRUCTIONS.md` and `docs/AI-EVALUATION-LOG.md` — branch-specific session and evidence records.

If a file is unavailable, state that fact. Do not reconstruct an absent decision or test result from memory.

## 3. Current decision status

The product owner recorded DEC-027: Tilawa inference must run on-device, and audio/user-derived data must remain local; the entire app need not be permanently offline. DEC-028 selects bundling the stream model, verifier and Quran reference in the Android app package, with no runtime model download. The source audit is in [Tilawa v6 Android On-Device Integration Audit](TILAWA-V6-ANDROID-OFFLINE-AUDIT.md). ADR-0012 records the bundling direction but its SDK integration details remain PROPOSED; do not integrate the SDK until technical review and cache-integrity gates are met.

The product owner approved DEC-026 on 31 December 2026: Tilawa v6 is the primary Stage A feasibility candidate and Abdou Quran-ASR Small is the independent comparator. This is not production selection or approval of exact artifacts, an SDK/runtime, licensing, or feature enablement. DEC-010 remains OPEN. Tilawa SDK telemetry/network behavior and both candidates' exact revisions, hashes, licenses, and provenance must be reviewed before inference.

The current Decision Register is authoritative. The AI-related entries presently state:

| Decision | Current status | Consequence |
|---|---|---|
| DEC-010 — AI model/runtime baseline | OPEN | Compare candidates; do not treat a model or runtime as selected for production |
| DEC-011 — Qualification policy | BLOCKED | No automatic production qualification until qualified Quran reviewers and the product owner approve the rules |
| DEC-012 — AI quality threshold and challenge set | BLOCKED | Pre-register false-qualified risk target, challenge-set size, and statistical method before the final evaluation |
| DEC-013 — Tajwid/pronunciation features | DEFERRED | Keep these features disabled unless separately defined, annotated, evaluated, and approved |
| DEC-017 — Local-data / third-party SDK baseline | DECIDED | No remote analytics, crash reporting, advertising, user-data sync, or transmission of user-generated/user-linked data |

No production model, runtime, numerical threshold, or automatic qualification policy is approved by this handoff. Check the live register before acting because statuses may change.

## 4. Evaluation scope and method

Complete Phase 0 using `docs/AI-EVALUATION-PHASE-0.md` first. After its approval gates are met, follow the staged protocol in `docs/PROTOTYPE-AI-VERIFICATION.md`:

- **Stage A — On-device smoke and packaging:** pin exact model/runtime/asset revisions and checksums; audit rights and provenance; package assets in the app; confirm repeatable local loading and no inference-time network activity.
- **Stage B — Comparative baseline:** compare candidates on the same development and held-out partitions; report content coverage, sequence/error types, uncertainty, latency, memory, and quantization effects.
- **Stage C — Real-world recording validation:** use only recordings collected under the approved consent, governance, access, and retention process; include realistic devices and recording conditions; obtain qualified adjudication where required.
- **Stage D — Calibration and challenge evaluation:** keep speaker-disjoint partitions, lock the final held-out and critical challenge manifests, pre-register thresholds and statistical methods, then report confidence intervals and subgroup limits.
- **Stage E — Decision:** issue the evidence-based outcome defined by the prototype plan. A positive prototype outcome is not production approval.

Keep the task distinction clear:
- passage/content ASR estimates the spoken text sequence and passage coverage;
- sequence analysis evaluates order and completion;
- alignment does not prove pronunciation correctness;
- phoneme/pronunciation/tajwid assessment is a separate workstream requiring its own ground truth and qualified review.

Never let an unconstrained language model rewrite an incorrect utterance into the expected verse and treat the rewritten output as evidence of success.

## 5. Dataset and privacy rules

- Keep raw recordings and any restricted/private dataset outside GitHub, public issues, and CI artifacts.
- Do not commit transcripts, recognized words, phonemes, embeddings, confidence values, raw tensors, voice-derived diagnostics, or passage-linked private diagnostics.
- Commit only approved non-sensitive metadata: exact artifact identifiers, revisions, hashes, license references, split manifests without identity, aggregate counts/metrics, and reviewed reports.
- Maintain train, development, calibration, final held-out, and critical challenge partitions. Keep speakers disjoint between train and final test; also separate sessions/passages where practical.
- Do not tune model, threshold, rules, or prompt logic against the final held-out test.
- Do not use public availability as proof of commercial rights. Audit weights, tokenizer/vocabulary, source code, runtime/native binaries, conversion/quantization tools, training-data provenance, datasets, and derived assets.
- Verify offline inference and inspect network behavior. Inbound model/content downloads are a separate flow and must not transmit user recitations or stable user/device identifiers.
- Follow the approved consent, access, retention, and deletion process for any human recording. Do not create a new recording collection process without authorization.

## 6. Architecture and integration guardrails

- Preserve the shared layered architecture and the proposed staged boundaries in ADR-0011. Keep inference/runtime code behind a narrow interface; domain contracts must not depend on a specific model runtime.
- The verifier returns a bounded structured result such as `PROTOTYPE_MATCH`, `PROTOTYPE_MISMATCH`, `PROTOTYPE_UNCERTAIN`, or `TECHNICAL_FAILURE`.
- The prototype result is evaluation-only. It must not call Focus control, manipulate overlays, create access grants, start timers, or update production progress.
- Do not introduce an SDK, model runtime, database, module, network path, or new permission until the relevant decision/ADR is approved. ADR-0011 is ACCEPTED for staged architecture only; DEC-026 approves only the Stage A candidate shortlist. Any unresolved SDK/runtime/dependency still requires its own approval.
- Do not copy Android Focus prototype source or Focus-specific documents into this branch.

## 7. Evidence and reporting requirements

Every evaluation cycle must record:
- source commit and exact model/runtime/preprocessing/reference versions;
- model, tokenizer, vocabulary, runtime, native binary, and asset checksums;
- license/provenance decision and reviewer/date;
- dataset version and partition-manifest checksum, without raw data or identity;
- sample counts by split, speaker/session/device groups as permitted;
- test environment, device class, OS/API, network state, and measurement method;
- defined metrics, actual results, confidence intervals, calibration and subgroup limitations;
- tests not run, blockers, known defects, and unresolved decisions;
- report owner/reviewer and a recommended next decision.

Do not invent benchmarks, thresholds, approvals, sample sizes, or test outcomes. An incomplete or underpowered test is reported as NOT RUN, BLOCKED, or INCONCLUSIVE.

## 8. Expected outputs

Maintain the non-sensitive evidence in `docs/AI-EVALUATION-LOG.md` and produce the artifacts listed in the prototype plan:

1. Pinned model/runtime/asset manifest with license and checksum inventory.
2. Dataset governance and split manifest (metadata only).
3. Annotation rubric and adjudication record.
4. Model evaluation report with sample sizes, class/subgroup metrics, and confidence intervals.
5. Calibration report and locked challenge-set report.
6. Android device performance report.
7. Local network/privacy test report.
8. Decision record with limitations, evidence references, and owners.

The permitted experiment outcomes are:
- `PASS_FOR_LIMITED_SHADOW_EVALUATION`
- `REVISE_AND_RETEST`
- `NO_GO_FOR_AUTOMATIC_QUALIFICATION`

Even the first outcome does not authorize public release or app-access unlocking.

## 9. GitHub and PR discipline

- Work only on `feat/ai-local-evaluation` for this experiment. Verify the live branch head and compare it with `main` before changes.
- Check the current GitHub Actions workflow files and actual runs before claiming CI evidence. Do not assume the Android Focus workflow exists on this branch.
- If evaluation requires an approved offline device/lab or private dataset, record the controlled environment and keep sensitive inputs outside GitHub/CI.
- Keep commits small and focused. Every PR must say what AI feasibility question it answers, list exact model/data versions, summarize privacy/license impact, report results and evidence gaps, and state what it does not prove.
- Do not merge to `main`, promote a model, or begin integrated production work without explicit product-owner approval.

**End of AI evaluation handoff.**
