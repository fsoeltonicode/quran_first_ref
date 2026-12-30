# ADR-0011: Staged Local Quran Recitation Verification Architecture

- **Status:** ACCEPTED — staged architecture direction approved by the product owner on 31 December 2026; not production approval
- **Date:** 31 December 2026
- **Decision owner:** Product owner; ML/Android engineering; qualified Quran reviewers for pronunciation and tajwid scope
- **Scope:** `feat/ai-local-evaluation` feasibility architecture
- **Related decisions:** DEC-010 (OPEN), DEC-011 (BLOCKED), DEC-012 (BLOCKED), DEC-013 (DEFERRED), DEC-017 (DECIDED), DEC-021 (DECIDED)

## Context

Quran First's approved AI specification distinguishes passage/content matching, sequence/completion analysis, pronunciation signals, and tajwid-related features. These are not interchangeable tasks. ASR estimates a spoken sequence; it does not establish accurate articulation, vowel length, shadda, ghunnah, qalqalah, tafkhim, or religious validity. Forced alignment also does not prove that the supplied reference was spoken correctly.

The product owner selected the long-term direction that Quran First should eventually support both passage/content evaluation and pronunciation/tajwid assistance, developed in stages. The first feasibility stage is passage/content matching. Pronunciation and tajwid remain a separate later research and validation stage. This direction does not lift DEC-013's restriction on enabling unvalidated features in an initial release.

The AI branch currently contains specifications and evaluation records, but no application source, model assets, evaluation harness, or AI-specific GitHub Actions workflow. The Android Focus branch contains a separate Android prototype and CI workflow. Its source tree and workflow are not to be copied wholesale into this AI experiment.

## Decision

Adopt the following **staged architecture** as the approved product direction. This acceptance does not approve unresolved technology choices, model/runtime dependencies, production qualification, or feature enablement.

### 1. Stage capabilities independently

**Stage 1 — passage/content evaluation**

- Use a local ASR model to estimate the recited content.
- Compare the observed output with the canonical passage supplied by the Quran content repository.
- Evaluate passage coverage, order, omissions, insertions, substitutions, repetitions, and incomplete attempts using explicit, testable rules.
- Preserve the original model output and evidence. Do not use an unconstrained language model to rewrite or autocomplete a learner's utterance into the expected verse.
- Treat WER/CER as supporting diagnostics only, not as qualification policy or religious correctness.

**Stage 2 — pronunciation and tajwid research**

- Treat phonetic/pronunciation assessment as a separate capability with its own model or acoustic feature detector, data, labels, calibration, and evaluation report.
- Define each enabled feature and its phonetic context with qualified Quran reviewers before collecting labels or showing feedback.
- Evaluate per-class precision, recall, false flags on correct recitation, missed errors, uncertainty, subgroup limitations, and confidence intervals.
- Keep all unvalidated features disabled. A Stage 1 ASR result must never be represented as a Stage 2 pronunciation or tajwid judgement.

**Stage 3 — evidence-based product decision**

- Consider a bounded shadow evaluation only after the applicable model, rights, privacy, dataset, quality, and device gates pass.
- Production qualification, progress updates, and Focus access remain outside this prototype ADR and require the approvals and evidence in Documents 5, 7, 9, 10 and the Decision Register.

### 2. Keep one verifier boundary and separate internal capabilities

The application-facing verifier is an app-owned contract. Its implementation may orchestrate independent capabilities, but no model/runtime class may leak into the domain contract.

Logical responsibilities:

| Boundary | Responsibility | Constraint |
|---|---|---|
| `domain.verification` | Pure Kotlin request/result types and prototype assessment semantics | No Android, UI, persistence, network, or ML-runtime imports |
| `application.verification` | Coordinates a verification attempt and combines bounded assessment evidence | Does not own Focus transitions, access grants, or progress mutation |
| `platform.android.audio` | Explicit user-initiated microphone capture, lifecycle stop/cancel, audio format adaptation | No hidden/background recording; no qualification policy |
| `verification.runtime` | Loads pinned local assets and invokes the selected local inference runtime | No remote inference, telemetry, Focus dependency, or product policy |
| `data.quran` | Supplies canonical edition/passage references through app-owned repository contracts | Must not substitute an unknown or unlicensed reference |
| `ai-evaluation` | Non-sensitive manifests, evaluation tooling, metric definitions, and reviewed reports | Private audio, labels, transcripts, and voice-derived data stay outside GitHub/CI |

This is a logical package boundary, not a requirement to create one Gradle module per component. Follow Document 5: one native Android app, one app Gradle module initially, and inward dependency direction. Add modules only with an evidence-based ADR.

### 3. Preserve prototype-only outcomes

The isolated feasibility experiment may emit only:

- `PROTOTYPE_MATCH`
- `PROTOTYPE_MISMATCH`
- `PROTOTYPE_UNCERTAIN`
- `TECHNICAL_FAILURE`

User cancellation is an activity/application event, not a model judgement. These prototype values must never be mapped to production `QUALIFIED`, persisted as production activity outcomes, advance verified progress, release an overlay, or start a timer.

### 4. Preserve local-only processing

- Audio capture, preprocessing, inference, alignment, and assessment are intended to remain on-device.
- No audio, transcript, recognized words, phonemes, embeddings, confidence values, scores, passage-linked diagnostics, or user-linked evaluation data may leave the device.
- Model/content asset acquisition is a separate inbound-only flow. It must not include user or stable device identifiers.
- Raw recordings and restricted datasets must not be committed to GitHub, issues, or CI artifacts.
- A model card, source-code inspection, or lack of a backend does not prove zero egress; test the exact pinned binary and dependencies.

### 5. Do not select a model or runtime in this ADR

DEC-010 remains OPEN. Quran-ASR Tiny and Small are candidates for Stage 1 comparison, not selected production models. sherpa-onnx is a candidate runtime, not an approved dependency.

A separate runtime evaluation must pin exact model, tokenizer/vocabulary, preprocessing, runtime release, native binaries, ABI, and artifact checksums; audit each license and provenance separately; test offline inference; and measure device performance. The sherpa-onnx evaluation proposal in the Android Focus branch's ADR-0004 is a research input only; it remains PROPOSED and is not an approved AI-branch dependency.

## Options considered

| Option | Assessment |
|---|---|
| One end-to-end model that claims to judge content, pronunciation, and tajwid | Rejected for the initial architecture. It conflates distinct tasks and cannot be accepted without feature-specific evidence and qualified ground truth. |
| ASR/content matching as the only permanent capability | Rejected as the long-term product direction because the product owner selected both capability areas as the intended end state. |
| Staged pipeline: content/sequence first, separate pronunciation/tajwid capability later | Recommended. It makes the first feasibility question measurable while preserving a path to the longer-term product goal. |
| Cloud speech/LLM inference | Rejected under the approved local-only user-data baseline. |

## Consequences

**Positive**
- The first experiment has a bounded, measurable target.
- Content matching cannot silently become a tajwid claim.
- Runtime and model choices remain replaceable behind app-owned contracts.
- Domain tests can run without Android or native inference dependencies.
- Future pronunciation work can use its own labels, calibration, reviewer approval, and release gate.

**Costs and limitations**
- The system may need multiple model/analysis components and separate evaluation cycles.
- Stage 1 results cannot provide fine-grained pronunciation feedback.
- Stage 2 requires qualified reviewers, a separate governed dataset, and substantially more annotation and validation.
- No model, runtime, qualification threshold, or production behavior is approved by this ADR.

## Approval and implementation gates

Before implementation of a technology choice, obtain explicit approval of this ADR and the relevant runtime/model ADR. Before Stage 1 can be evaluated, complete exact artifact and license review, Quran reference rights review, dataset governance, and an offline test plan. Before any pronunciation/tajwid feature is enabled, require feature-specific definitions, qualified ground truth, class-wise metrics, calibration, confidence intervals, device robustness, and approved user-facing language.

Before any production qualification, close DEC-011 and DEC-012 and satisfy all applicable privacy, rights, Android, and release gates. DEC-013 remains DEFERRED until its separate evidence and approval requirements are met.

## Related documents

- [Technical Architecture](../05-technical-architecture.md)
- [AI Recitation Verification Specification](../07-ai-recitation-verification-specification.md)
- [AI Verification Prototype Plan](../PROTOTYPE-AI-VERIFICATION.md)
- [AI Evaluation Phase 0 Plan](../AI-EVALUATION-PHASE-0.md)
- [Decision Register](../DECISION-REGISTER.md)
- [AI Evaluation Handoff](../AI-EVALUATION-HANDOFF.md)
