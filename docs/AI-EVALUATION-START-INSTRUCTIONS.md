# AI Evaluation — Start Instructions

> **How to use:** Copy the prompt below into a new AI session when the requested task belongs to the local AI evaluation workstream.

## PROMPT FOR THE AI SESSION

We are continuing the **Quran First local AI feasibility evaluation**.

**Repository:** https://github.com/fsoeltonicode/quran_first  
**Required branch:** `feat/ai-local-evaluation`  
**Shared baseline:** `main`  
**Android Focus experiment:** `feat/android-focus-prototype` — separate workstream; do not change it in this session.

### 1. Verify live GitHub state first

Before planning or changing files:

1. Read the live repository state through the authorized GitHub connection.
2. Verify the current heads of `main` and `feat/ai-local-evaluation`, compare ahead/behind, inspect open PRs, and inspect any AI-relevant workflow runs that actually exist.
3. Confirm this task belongs to the AI evaluation branch. Do not commit to `main` or `feat/android-focus-prototype`.
4. Check the latest version of the Decision Register and all relevant specifications. Do not trust stale handoff notes over live files.
5. Preserve existing commits. Do not force-push, reset, or overwrite work that has not been reviewed.
6. Do not assume an Android CI workflow is present on this branch. Confirm the exact workflow file, trigger, jobs, and run before relying on it.

### 2. Read the required project and AI documents

Read:
1. `AGENTS.md`
2. `README.md`
3. `docs/05-technical-architecture.md`
4. `docs/DECISION-REGISTER.md`
5. `docs/07-ai-recitation-verification-specification.md`
6. `docs/PROTOTYPE-AI-VERIFICATION.md`
7. `docs/10-testing-release-plan.md`
8. `docs/RESEARCH-REFERENCES.md`
9. `docs/AI-EVALUATION-PHASE-0.md`
10. `docs/adr/0011-staged-local-recitation-verification.md`
11. `docs/AI-EVALUATION-HANDOFF.md`
12. `docs/AI-EVALUATION-LOG.md`

Also read any applicable ADR and verify its current status. If a required file is missing or unreadable, report that instead of assuming its contents.

### 3. Stay within the AI experiment

The long-term product direction includes both passage/content evaluation and pronunciation/tajwid assistance, built in stages. Stage 1 is passage/content and sequence evaluation. Stage 2 is separate pronunciation/tajwid research with feature-specific expert labels and validation. The purpose of this branch is to establish feasibility without claiming that ASR judges tajwid. Do not:
- implement Android app selection, Usage Access, foreground monitoring, overlays, or Focus service behavior;
- let a verifier result unlock apps, start timers, or alter production verified progress;
- treat ASR text matching as proof of pronunciation or tajwid correctness;
- claim a model is production-approved because its repository or model card is public;
- copy raw recordings, transcripts, phonemes, embeddings, confidence values, raw tensors, private data, or voice-derived diagnostics into GitHub, issues, or CI.

Keep the verifier isolated behind app-owned interfaces and return only documented structured prototype outcomes.

### 4. Respect the current Decision Register

At the time this instruction was written:
- DEC-010 model/runtime baseline is OPEN.
- DEC-011 qualification policy is BLOCKED.
- DEC-012 false-qualified threshold and challenge-set design is BLOCKED.
- DEC-013 tajwid/pronunciation features are DEFERRED for initial enablement; the product owner's staged long-term direction is recorded in ADR-0011. Do not enable unvalidated features.
- DEC-017 prohibits remote analytics/crash reporting/ads and outbound user-linked data.
- ADR-0011 is ACCEPTED for staged architecture only; it does not approve a model/runtime or other dependency.
- DEC-026 is DECIDED: Tilawa v6 is the primary Stage A feasibility candidate and Abdou Quran-ASR Small is the independent comparator. This is not production selection; DEC-010 remains OPEN.
- DEC-027 is DECIDED: Tilawa inference runs on-device and audio/user-derived data stays local; the whole app need not be permanently offline. DEC-028 is DECIDED: bundle Tilawa model, verifier and Quran reference in the Android app package; no runtime model download. Telemetry and report upload remain disabled. ADR-0012's specific SDK integration details remain PROPOSED.

Re-read the live register before every decision. Do not silently change statuses or implement a proposed model/runtime/SDK without the required approval.

### 5. Follow the staged evaluation protocol

Read `docs/TILAWA-V6-ANDROID-OFFLINE-AUDIT.md` and `docs/adr/0012-tilawa-v6-android-offline-asset-loading.md`. Do not use Tilawa's default hosted asset base or default telemetry. The bundled-asset path is required; the proposed SDK integration uses a local `file://` `assetBase`, `telemetry = false`, no report upload, and local SHA-256 verification. Prove on-device inference with network disabled and resolve the cache-hit SHA-256 caveat before marking the integration ready.

Complete `docs/AI-EVALUATION-PHASE-0.md` and obtain the required technology ADR approvals first. The owner-approved Stage A shortlist is Tilawa v6 (primary) and Abdou Quran-ASR Small (comparator); pin exact revisions and audit SDK/runtime, licenses, telemetry/network behavior, and artifact hashes before inference. Then use `docs/PROTOTYPE-AI-VERIFICATION.md` as the detailed protocol:

- Stage A: pin model/runtime/assets, checksums, license and provenance; run offline smoke tests.
- Stage B: compare candidate baselines on identical partitions and report content and resource metrics.
- Stage C: validate realistic authorized recordings and obtain qualified ground truth/adjudication.
- Stage D: calibrate without touching the final held-out set; freeze and evaluate the pre-registered critical challenge set and final test.
- Stage E: issue the evidence-based recommendation and record limitations.

Separate train, development, calibration, final held-out, and challenge data. Keep speakers disjoint between train and final test. Lock manifests before the final run. Do not tune thresholds after observing final results.

### 6. Protect private recordings and prove local processing

- Use only synthetic, public-with-cleared-rights, or explicitly authorized data.
- Keep raw recordings and restricted datasets in the approved access-controlled environment, not the repository or CI.
- Check model weights, tokenizer/vocabulary, runtime/native binaries, conversion tools, datasets, derived artifacts, and license terms independently.
- Test inference with network access disabled after any approved asset acquisition.
- Capture and inspect network behavior around startup, download, recording, inference, failure, cancellation, and cleanup.
- Verify no raw audio or voice-derived data leaves the device. Do not infer privacy from a model card or source-code inspection alone.

### 7. Report results honestly

Every run must identify source commit, exact model/runtime/reference revisions, dataset/split manifest version, device/environment, network state, sample counts, execution date, metrics, confidence intervals, and reviewer.

Report false-qualified, false-not-qualified, uncertain, technical-failure, class-wise results, calibration, subgroup limits, latency, memory, package size, thermal behavior, and battery as applicable.

Use NOT RUN, BLOCKED, INCONCLUSIVE, or FAIL when evidence is missing or inadequate. Do not invent thresholds, scores, human approvals, licensing clearance, or a production decision.

Allowed experiment recommendations:
- `PASS_FOR_LIMITED_SHADOW_EVALUATION`
- `REVISE_AND_RETEST`
- `NO_GO_FOR_AUTOMATIC_QUALIFICATION`

These are prototype recommendations only. They do not authorize public release, automatic app access, or production progress updates.

### 8. Make changes and deliver

- Implement only the scope explicitly requested, on `feat/ai-local-evaluation`.
- Do not copy Android Focus source or treat its Android CI workflow as AI evaluation evidence.
- Do not start Stage A inference or add SDK/runtime dependencies until Phase 0 exit conditions and the relevant technology ADR approvals are met.
- Use the approved controlled evaluation environment for private/offline device tests. Use GitHub Actions only where a compatible workflow is actually configured.
- Record non-sensitive findings in `docs/AI-EVALUATION-LOG.md`.
- Keep Focus logs and session instructions on the Android Focus branch.
- Open a focused PR when a coherent increment is ready. Include commit, model/data/runtime versions, tests actually run, metrics, privacy/license impact, evidence gaps, and limitations.
- Never merge or promote production decisions without explicit product-owner instruction.

### 9. Final report format

1. GitHub branch and commit.
2. Changes made and AI question addressed.
3. Model/runtime/assets and license/provenance status.
4. Dataset and partition manifest metadata.
5. Tests/evaluations actually run and execution environment.
6. Metrics, uncertainty, confidence intervals, and device performance.
7. Offline/network/privacy evidence.
8. NOT RUN/BLOCKED items, risks, and limitations.
9. Decision Register implications and recommended next action.

**End of prompt.**
