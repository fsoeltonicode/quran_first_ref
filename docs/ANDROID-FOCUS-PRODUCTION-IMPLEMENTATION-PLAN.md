# Android Focus — Production Implementation Plan

**Status:** PROPOSED — phased implementation and acceptance criteria; not production-code authorization.  
**Planning basis:** `docs/ANDROID-FOCUS-PRODUCTION-INTEGRATION-DESIGN.md` and `docs/ANDROID-FOCUS-DECISION-RECONCILIATION.md`.  
**Current workstream:** `feat/android-focus-prototype` (documentation-only follow-up).  
**Implementation destination:** a new, explicitly authorized integration branch created from the approved `main` baseline; do not turn the prototype branch into the production branch.

## 1. Executive rule

The Android Focus prototype is complete at v0.3.2 / versionCode 14 and remains a feasibility reference. Production implementation must be built by promoting reviewed contracts, state rules, platform boundaries and tests—not by copying the prototype tree wholesale.

This plan does not authorize:
- production Kotlin/Android implementation;
- merging `feat/android-focus-prototype` or `feat/ai-local-evaluation`;
- changing `main`, release versions, dependencies, manifests, or model assets;
- enabling AI-based qualification or access release;
- publishing or distributing an APK/AAB.

Each phase has explicit entry conditions, deliverables, acceptance criteria and stop conditions. A blocked gate stops dependent work; it is not bypassed with a mock presented as production evidence.

## 2. Workstream separation and ownership

| Area | Owns | Must not own |
|---|---|---|
| Quran Reading / Activity | Activity type, selected passage, capture lifecycle, attempt state, cancellation and handoff | Android overlay, Focus deadline, AI model internals |
| Quran Content | Edition, canonical surah/ayah IDs, authorized text/reference assets and verified page mapping | Focus state, inferred qualification |
| Local Recitation Verifier | Local inference and structured technical/assessment outcome | Progress writes, Focus transitions, permission/overlay control |
| Qualification Policy | Approved interpretation of verifier evidence for tilawah or memorization | Model execution, Android platform operations |
| Application Orchestrator | Coordinates activity result, qualification, progress and a request for access release | Direct overlay/window APIs or model-specific implementation |
| Focus Session Controller | Focus lifecycle, selected targets, foreground evidence, overlay operations, access permit validation, grant/deadline/restriction restore | Quran/AI domain types, model confidence, passage correctness |
| Repositories | Local persistence and transaction boundaries | Business-policy decisions |
| Android adapters | Android APIs, lifecycle, foreground observations, overlays, capabilities and scheduling | Quran correctness or qualification decisions |

The verifier must not import or call the Focus Controller. Focus receives only an app-owned, opaque access-release permit/reference; it must not import Quran or AI model classes.

## 3. Phased implementation sequence

### Phase 0 — Governance and source reconciliation

**Purpose:** establish a collision-free decision baseline and an explicit branch-safe implementation plan before production implementation.

**Entry conditions**
- Review `docs/ANDROID-FOCUS-PHASE-0A-REVIEW.md` and `docs/ANDROID-FOCUS-DECISION-RECONCILIATION.md`.
- Confirm the current `main` baseline and source branch revisions at the time of the next approval.
- Product owner selects the canonical Decision Register baseline and explicitly approves or revises the provisional DEC-030–DEC-034 crosswalk. The mapping is not approved merely because this review document recommends it.
- Record the owner's planning assumption that required permissions/rights are available for planning and controlled non-public technical work. This is not legal clearance.

**Deliverables**
- A reviewed crosswalk identifying branch-local IDs and their proposed canonical IDs.
- A source-commit manifest for Focus and AI workstreams.
- A canonical-register migration proposal for a separately authorized integration branch.
- A reviewed implementation branch strategy and architecture checklist.

**Acceptance criteria**
- Every decision identifier resolves to exactly one canonical decision or is clearly marked historical/branch-local.
- The live audit finding is addressed: DEC-021 is shared with identical wording; Focus DEC-023–DEC-025 must be preserved; Focus and AI meanings collide at DEC-022 and DEC-026–DEC-029.
- If the owner selects the Focus register as the baseline, Focus DEC-021–DEC-029 are deliberately carried forward to the future integration baseline before AI-specific decisions are appended. The current `main` register ends at DEC-020; do not assume the later Focus decisions are already present there.
- Owners, dates, rationale, evidence links, status and gates are preserved exactly. Do not promote OPEN, RECOMMENDED, BLOCKED or DEFERRED to DECIDED.
- Provisional DEC-030–DEC-034 remain provisional until the owner approves the baseline and mapping. The AI source DEC-029 commercial/public distribution gate remains BLOCKED under its source meaning.
- The permissions assumption may support planning and controlled non-public technical work; it does not waive exact-artifact, privacy, security, attribution, legal/IP or release evidence.
- No bulk register replacement, blind text substitution, feature-branch merge, or production-code change is included in this phase.

**Stop condition:** unresolved ID ambiguity, no owner selection of the canonical baseline, or a technical/privacy condition that prevents the planned work. Pending legal verification alone does not stop documentation planning under the owner assumption, but it continues to block public/commercial distribution.

### Phase 1 — Production domain contracts and architecture skeleton

**Purpose:** establish stable, app-owned contracts and dependency direction without binding them to prototype classes or an unapproved AI runtime.

**Deliverables**
- Domain/application contracts for:
  - `QuranActivity`, `ActivityAttempt`, and stable `PassageReference`;
  - `LocalRecitationVerifier` and structured verifier outcomes;
  - `QualificationPolicy` with separate tilawah and memorization decisions;
  - `AccessReleasePermit` as an opaque app-owned reference;
  - `FocusSessionController`, `ForegroundObservation`, `FocusCapabilitySnapshot`, `OverlayCommand`, and `OverlayOperationResult`;
  - `ActivityRepository`, `ProgressRepository`, `QuranContentRepository`, and `FocusSessionRepository`.
- Dependency rules and composition-root wiring plan.
- Pure-domain tests for contracts and state transitions.

**Acceptance criteria**
- Domain/application modules compile without Android framework, model SDK, Room, or UI imports.
- Focus has no dependency on Quran/AI types; verifier has no dependency on Focus.
- All asynchronous platform operations have stable operation IDs and explicit success/failure/unknown outcomes.
- Foreground observations include freshness and explicit UNKNOWN; stale or unavailable observations cannot authorize access.
- Permit validation is idempotent and cannot create a new grant on retry/recovery.
- No production permit issuer is wired while qualification policy remains blocked.

**Stop condition:** a contract requires importing Android/model classes into domain, or silently treats UNKNOWN as success.

### Phase 2 — Quran Reading, content identity and progress

**Purpose:** build the independently testable Quran activity model before AI can affect qualification.

**Dependencies / gates**
- DEC-006: authoritative content source and commercial/offline/caching terms — BLOCKED.
- DEC-007: page-to-ayah map and rights — BLOCKED.

The owner planning assumption allows architecture, UI scaffolding and controlled non-public planning to proceed without waiting solely for legal paperwork. It does not change DEC-006/DEC-007 source-register statuses or authorize public distribution of Quran text/reference assets before the applicable terms and rights are verified.
- DEC-008: sequential journey/cursor rules — OPEN.
- DEC-009: progress metrics and calendar rules — OPEN.

**Deliverables**
- Quran activity lifecycle for tilawah and memorization.
- Stable surah/ayah passage identity and edition/version identity.
- Separate last-qualified passage and sequential-journey cursor for tilawah and memorization.
- Attempt states that distinguish submitted, cancelled, failed, uncertain, and qualified outcomes.
- Content adapter only after provider terms and content version are approved.

**Acceptance criteria**
- Manual passage selection does not silently advance a sequential cursor.
- Tilawah and memorization positions remain independent.
- Failed, cancelled, uncertain and technical-failure attempts never advance verified progress.
- Content records identify the exact edition/reference revision; page selection is disabled without an authorized, verified map.
- Content, activity and progress repositories are independently testable.
- No source text, page map or audio reference is scraped or redistributed without documented rights.

**Stop condition:** source rights or stable passage identity are unresolved. UI scaffolding may be tested with clearly marked synthetic fixtures, but no production Quran content is shipped.

### Phase 3 — Local AI Stage A feasibility and verifier adapter

**Purpose:** evaluate local passage/content matching without allowing it to grant access.

**Dependencies / gates**
- Provisional future DEC-030 (AI source DEC-022): staged architecture direction only; not yet a canonical ID.
- Provisional future DEC-031 (AI source DEC-026): Tilawa v6 / Abdou Quran-ASR Small feasibility shortlist only; not a production model/runtime choice.
- Provisional future DEC-032 (AI source DEC-027): local inference and local user/voice-data boundary.
- Provisional future DEC-033 (AI source DEC-028): bundled distribution direction only.
- Provisional future DEC-034 (AI source DEC-029): commercial/public distribution gate remains BLOCKED; the owner planning assumption does not convert it to cleared.
- DEC-010: exact model/runtime baseline — OPEN.
- DEC-017: no telemetry / third-party SDK policy — DECIDED baseline.

**Deliverables**
- Exact pinned model, tokenizer/reference and runtime artifact inventory with SHA-256.
- Exact artifact identity, provenance, dependency/SBOM and package-size inventory for controlled technical work; separately record the later rights/notice/legal review required for public distribution.
- Local-only inference adapter implementing the app-owned verifier contract.
- Reproducible evaluation harness and held-out challenge-set report.
- Device measurements for latency, memory, thermal behavior, install/download size and offline operation.
- Network audit proving raw audio and voice-derived data do not leave the device.

**Acceptance criteria**
- The exact pinned artifact is loaded from approved local assets; runtime model download is not required.
- Inference runs with network disabled.
- Telemetry, report-upload and hosted inference paths are absent/disabled and verified at the pinned revision.
- Evaluation separates speakers and sessions between development and held-out sets; reports uncertainty and confidence intervals.
- Model output is represented as a structured assessment, not a Quran correctness guarantee or tajwid judgement.
- No automatic access permit or production progress update is issued by the verifier.
- The owner planning assumption may support controlled non-public technical work, but it does not establish legal clearance. Commercial/public distribution remains blocked until the exact shipped artifacts, rights, notices, SBOM, package evidence and legal/IP approval are recorded.
- This production plan does not modify or waive the separate `feat/ai-local-evaluation` Phase 0 execution gates and does not authorize Stage A inference on that branch.

**Stop condition:** exact artifact identity/hash, provenance, local-only behavior, network audit or reproducible evaluation cannot be established. Keep the verifier behind a disabled/test-only adapter. Pending legal verification alone is not a reason to halt planning under the owner assumption, but it remains a hard stop for public/commercial distribution. Any AI-branch Stage A execution remains subject to that branch's own approved Phase 0 gates.

### Phase 4 — Qualification policy and human review

**Purpose:** define when an activity can count as qualified; do not equate model similarity with religious correctness.

**Dependencies / gates**
- DEC-011 — BLOCKED until a qualified Quran reviewer approves separate tilawah and memorization rubrics.
- DEC-012 — BLOCKED until Product/ML/reviewers pre-register false-qualified risk target, challenge-set size and statistical method, then approve held-out evidence.
- DEC-013 — DEFERRED; tajwid/pronunciation judgement is not part of Stage A.

**Deliverables**
- Written qualification rubric per activity type.
- Explicit handling for partial recitation, accepted variants, waqf/resumption, retries, user correction and uncertainty.
- Pre-registered false-qualified risk target and statistical analysis protocol.
- Reviewer sign-off and a versioned qualification-policy implementation.
- User-facing explanation for QUALIFIED, NOT_QUALIFIED, UNCERTAIN, TECHNICAL_FAILURE and CANCELLED.

**Acceptance criteria**
- UNCERTAIN, TECHNICAL_FAILURE and CANCELLED never qualify.
- The rubric is approved by named qualified Quran reviewers and Product owner.
- The held-out challenge set and statistical method are frozen before final evaluation.
- False-qualified rate and confidence interval satisfy the approved target across required subgroups.
- Policy is versioned; every qualification decision can be tied to the exact policy and verifier versions without storing unnecessary voice data.
- Stage A content matching is not presented as pronunciation/tajwid evaluation.
- Until both DEC-011 and DEC-012 close, production automatic qualification and AI-triggered access release remain disabled.

**Stop condition:** either decision remains blocked or the evidence fails its pre-registered target.

### Phase 5 — Focus production controller and Android adapters

**Purpose:** implement a production-owned Focus controller based on reviewed invariants, not prototype UI/service wiring.

**Dependencies / gates**
- DEC-001 / DEC-003 / DEC-004: Focus feasibility, foreground execution, overlay evidence and policy gates.
- DEC-014 / DEC-015: encryption, key lifecycle, backup, retention and deletion controls.
- DEC-018: minimum OS/device floor.
- Written Android/Google Play policy assessment for package visibility, special permissions, foreground service type, notification and boot behavior.

**Deliverables**
- Pure Focus state machine and injected clock.
- Transactional repository with stable session/grant/operation identifiers.
- Android foreground observation, capability and overlay adapters.
- Permission explanation and recovery UX.
- Reconciliation after process death, reboot, permission revocation, overlay failure and unknown foreground state.
- Device/OEM test matrix and test evidence.

**Acceptance criteria**
- The timer starts only after the documented release condition is established; task submission or verifier success alone never starts it.
- When a selected app is foregrounded, the required overlay-visible-then-removed evidence for the current pending-focus cycle is confirmed; absence without prior confirmed visibility is not treated as a successful release.
- When no selected app is foregrounded, the controller confirms no overlay is attached or scheduled and required capabilities remain ready.
- Failed, stale or UNKNOWN evidence does not issue a grant.
- Grant ID and original deadline persist atomically before TEMP_ACCESS_ACTIVE is published.
- Same-boot recovery uses the original monotonic deadline and boot identity; reboot recovery uses the original wall-clock deadline as best-effort, never resets duration or issues a new grant.
- Force Stop, Android Task Manager stop, explicit Stop and permission revocation are respected; no attempt is made to evade system controls.
- Overlay statuses are app-level observations, never OS attestation.
- The approved target-app catalog is scoped; no QUERY_ALL_PACKAGES shortcut or full installed-app history is introduced.
- Android/OEM and Play-policy evidence is reviewed before enabling production distribution.

**Stop condition:** platform behavior cannot be confirmed, policy assessment is adverse/unknown, or privacy/security gates remain open.

### Phase 6 — Application orchestration and end-to-end integration

**Purpose:** connect independently validated Quran activity, verifier, qualification policy, progress and Focus without coupling their internals.

**Deliverables**
- Application orchestrator that receives a completed activity attempt, invokes verifier, applies the approved policy, commits qualified progress, and requests an opaque access-release permit.
- Focus controller independently validates current session, capabilities, foreground evidence, overlay operations and permit idempotency.
- Local transaction/outbox or equivalent recovery design for activity/progress and permit handoff.
- End-to-end tests using deterministic verifier and platform fakes before real-device integration.

**Acceptance criteria**
- Verifier cannot write progress or call Focus directly.
- Orchestrator cannot bypass Qualification Policy.
- Focus does not accept a raw verifier outcome or model confidence value.
- Progress commits only after approved qualification and follows idempotent activity IDs.
- Duplicate callbacks/retries cannot create duplicate progress or grants.
- A crash between verification, progress persistence and permit request recovers without duplicate grant or lost/duplicated progress.
- Any missing, invalid, stale or unknown evidence leaves Focus in LIMITED/UNKNOWN and does not create access.
- User cancellation and technical failures are recorded distinctly and never treated as qualification.
- With AI disabled or unavailable, the app does not fabricate a qualified result; it follows an explicitly approved non-AI/manual product path or reports the feature unavailable.

**Stop condition:** any end-to-end test can obtain temporary access without a policy-approved qualification and Focus-side release validation.

### Phase 7 — Security, privacy, distribution and release readiness

**Purpose:** prove the integrated product is safe, supportable and eligible for the intended distribution channel.

**Deliverables**
- Threat model, data-flow inventory, independent security/privacy review.
- Encryption/key-loss, backup exclusion, deletion, retention, migration and corruption evidence.
- SBOM, licenses/notices, exact asset hashes and package-size report.
- Indonesian legal/privacy review and approved user notice/consent flows.
- Android/OEM/API matrix, accessibility/RTL, battery, thermal and long-duration tests.
- Written Google Play review for package visibility, special permissions, FGS subtype, notification and boot behavior.
- Release runbook, rollback plan and signed product-owner release approval.

**Acceptance criteria**
- No raw audio, transcripts, phoneme/embedding data, verification outcomes, selected-app identifiers or user-linked diagnostics leave the device.
- No remote analytics, crash reporting, ads, cloud inference, user-data sync or unapproved SDK egress.
- Database and key lifecycle pass the approved security tests; key loss/corruption fails safely with documented recovery UX.
- Data deletion and reset are complete and verifiable; backup/transfer behavior matches the approved policy.
- Commercial redistribution rights for all model/reference assets are documented.
- Legal/privacy and Play-policy reviews are closed for the actual release build.
- Release build is reproducible, signed, versioned and accompanied by test evidence.
- Product owner explicitly approves release.

**Stop condition:** any security, privacy, legal, model-rights, platform-policy or release evidence remains unresolved.

## 4. Cross-phase end-to-end acceptance scenarios

The integrated test suite must include at least the following scenarios:

| Scenario | Expected result |
|---|---|
| Quran content source unavailable or not authorized | No production content package or page mapping is enabled |
| User cancels an activity | Attempt is CANCELLED; no progress advancement; no access permit |
| Audio capture/inference technical failure | TECHNICAL_FAILURE; no qualification; no access permit |
| Verifier returns UNCERTAIN | No qualification; no access permit |
| Verifier returns NOT_QUALIFIED | No progress advancement; no access permit |
| Verifier returns candidate QUALIFIED while DEC-011/012 remain blocked | Test/evaluation record only; no production qualification or Focus release |
| Approved qualification, but Focus capability missing | Progress may follow the approved activity policy; Focus remains LIMITED/UNKNOWN; no access grant |
| Selected target foregrounded, overlay never confirmed visible in the current pending cycle | No grant; LIMITED/UNKNOWN |
| Selected target foregrounded, overlay draw then removal confirmed | Grant only after all current capability/foreground/permit checks pass |
| No selected target foregrounded | Grant only after no overlay is attached/scheduled and required capabilities are ready |
| Duplicate qualification callback or retry | One activity result, at most one permit and one grant |
| Process death during grant transition | Reconcile operation and persisted intent; never create a second grant or reset deadline |
| Reboot during temporary access | Restore only the same grant and original deadline; expire if deadline passed |
| Force Stop / Task Manager stop / explicit Stop | Respect interruption; no automatic bypass or old-grant resurrection |
| Permission revoked / foreground observation stale or unknown | No new grant; state is LIMITED/UNKNOWN |
| AI runtime absent or network disabled | No cloud fallback; verifier unavailable or local-only behavior as specified |
| App data reset/deletion | Focus session and selected target IDs are removed according to approved deletion semantics |

## 5. Shared definition of done for every implementation PR

Every production implementation PR must include:

- [ ] Target branch and scope explicitly stated; no prototype branch or unrelated workstream changed.
- [ ] Relevant canonical decision IDs and statuses referenced.
- [ ] Architecture dependency direction checked against Document 05.
- [ ] Domain logic has deterministic unit tests.
- [ ] Failure, cancellation, retry, stale observation and UNKNOWN paths tested.
- [ ] Data minimization, local-only behavior, retention and deletion impact documented.
- [ ] No secrets, raw audio, transcripts, package history or unnecessary diagnostics in logs.
- [ ] Android manifest, package visibility, permissions and FGS impact reviewed where applicable.
- [ ] CI lint, unit tests, architecture/privacy gates and required instrumentation tests pass.
- [ ] Evidence is labeled accurately as automated, owner-reported, or independently reviewed.
- [ ] No production readiness or Play approval is claimed without corresponding evidence.

## 6. Branch and repository safety protocol

1. Keep `feat/android-focus-prototype` as the read-only reference for v0.3.2 application code and device evidence; allow only explicitly authorized documentation/planning updates on this branch.
2. Keep `feat/ai-local-evaluation` as its own evaluation workstream. Do not cherry-pick its implementation or register wholesale.
3. Do not rebase, reset, force-push, rename or merge either feature branch as part of this plan.
4. After Phase 0 approval, create a new integration branch from the explicitly approved `main` SHA. Record that SHA and the owner approval in the branch's first planning commit.
5. Promote contracts and tests first; port only the reviewed Focus behavior behind production-owned interfaces.
6. Keep AI inference disabled from access-release decisions until DEC-011 and DEC-012 are closed.
7. Use separate PRs for domain contracts, Quran Reading/content, AI verifier adapter, Focus controller/adapters, orchestration and release hardening.
8. Merge only after review and explicit product-owner authorization.

## 7. Immediate next action

The immediate next action is **owner review of the Phase 0A audit, selection of the canonical register baseline, and approval or revision of the provisional DEC-030–DEC-034 mapping**. Until those decisions are explicit, continue documentation-only work on the Focus branch. Do not begin production application code, change either source Decision Register, or alter `main`.
