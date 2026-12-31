# Android Focus — Production Integration Design

**Status:** PROPOSED — architecture and contract design only; no production implementation approval  
**Workstream:** Android Focus  
**Design branch:** `feat/android-focus-prototype`  
**Product baseline reviewed:** `main` at `c0df4b39a4d8a4aaad346a1bafce5db42f91cd94`  
**Focus prototype baseline:** v0.3.2 / versionCode 14, implementation commit `4949cc483cacf29fbe7bb1d8db850def10663ba8`  
**Focus branch reviewed:** `60473462827f047ea0d2773bb8aa6b658919abbf`  
**AI branch reviewed:** `feat/ai-local-evaluation` at `d541764fd60034d380d6a6485045ef0674b7bba8`

## 1. Purpose and decision boundary

This document maps how the accepted Android Focus feasibility findings can become part of the integrated Quran First application. It identifies prototype components to retain, adapt, or exclude; proposes app-owned contracts; and defines the interaction with Quran Reading, Local Recitation Verification, qualification policy, and Progress.

This is a design proposal, not an implementation authorization. It does not merge branches, change `main`, select unresolved production dependencies, approve a Google Play distribution path, or authorize automatic qualification. The Android Focus prototype remains final at v0.3.2. Its source tree must not be copied wholesale into production.

## 2. Evidence and readiness

### 2.1 Android Focus

The Focus branch contains a Kotlin Android prototype with:
- scoped in-app launcher catalog and multi-select target selection;
- UsageStatsManager foreground observation for selected targets;
- TYPE_APPLICATION_OVERLAY host with operation IDs and app-observable attach/draw/remove states;
- Focus state engine and a single Focus Session Controller for focus/timer transitions;
- encrypted Room/SQLCipher active-session checkpoint implementation with Android Keystore key wrapping;
- same-boot and best-effort post-unlock reboot recovery paths;
- explicit-stop / Force Stop / Task Manager Stop recovery suppression;
- local minimized diagnostics and device-test export.

CI #412 passed architecture/privacy checks, lint, JVM unit tests, debug APK build and artifact upload for implementation commit `4949cc4`. Optional Compose instrumentation was skipped. The product owner reports hands-on behavior on Samsung Galaxy A52 / Android 14, including selected-app overlay and recovery scenarios. The sanitized JSON supports overlay lifecycle observations but does not independently identify Instagram/TikTok; recovery outcomes are owner-reported. This evidence is one reference-device result, not an OEM/API compatibility matrix or Play approval.

### 2.2 AI Verification

The AI branch is documentation/evaluation planning only; its latest handoff/log state that no Quran First inference, benchmark, dataset collection, model package, or AI CI workflow has run.

Current AI direction:
- ADR-0011 is ACCEPTED for staged architecture direction: Stage 1 passage/content and sequence evaluation; Stage 2 separate pronunciation/tajwid research.
- Stage A shortlist: Tilawa v6 primary and Abdou Quran-ASR Small comparator. This is not production model/runtime selection.
- On-device inference and local-only user/voice data are product-owner directions.
- Bundled Tilawa model/reference assets are the approved distribution direction, but ADR-0012 technical integration remains PROPOSED.
- Tilawa SDK source audit identifies telemetry defaults, a hosted default asset base, cache-hit hash-integrity caveat and experimental SDK status. Quran First has not integrated or verified it.
- Commercial bundling remains blocked pending rights/provenance, package-size, SBOM/notices and legal/IP evidence.
- Qualification policy and false-qualified threshold/challenge-set decisions remain blocked. Tajwid/pronunciation enablement remains deferred.

Consequently, the production Focus design can define a verifier boundary, but must not depend on Tilawa types, SDK callbacks, model scores, or prototype outcomes.

## 3. Target application architecture

Preserve the shared modular-monolith and inward dependency rules from Document 05. The following is a logical boundary map, not a request to create a Gradle module for every box.

~~~mermaid
flowchart TB
    UI[Presentation] --> App[Application Orchestrator]
    App --> Quran[Quran Activity Controller]
    Quran --> Content[Quran Content Repository]
    Quran --> Capture[Explicit Audio Capture]
    Quran --> Verify[Verification Use Case]
    Verify --> Port[LocalRecitationVerifier contract]
    Port --> Runtime[Local Runtime Adapter]
    Runtime --> Assets[Bundled / verified local assets]
    App --> Policy[Qualification Policy]
    Policy --> Activity[Activity Repository]
    Policy --> Progress[Progress Repository]
    App --> Permit[Access Release Permit]
    Permit --> Focus[Focus Session Controller]
    Focus --> FocusRepo[Focus Session Repository]
    Focus --> Platform[Android Focus Ports]
    Platform --> Monitor[Foreground Monitor]
    Platform --> Overlay[Overlay Host]
    Platform --> Capability[Capability Provider]
    Platform --> Service[Runtime / lifecycle adapter]
~~~

### Ownership rules

- **Quran Activity Controller** owns tilawah/memorization task lifecycle, selected passage, attempt status, cancellation and handoff to verification.
- **Local Recitation Verifier** evaluates the submitted content and returns a structured assessment. It never controls Focus, overlays, timers, permissions or progress.
- **Qualification Policy** is the only application policy that may interpret verifier evidence for a Quran task. It remains unavailable for production automatic qualification until DEC-011/012 are closed.
- **Application Orchestrator** coordinates task completion, recording, qualification, progress recording and a request to release access. It does not implement Android APIs.
- **Focus Session Controller** owns Focus state, platform reconciliation, access-release checks, grants, deadlines, expiry and re-restriction. It does not call the verifier or determine whether a recitation is correct.
- **Progress** advances only from an approved qualified activity. Focus overlay success/failure is recorded separately and never changes Quran correctness.
- **Android platform adapters** contain UsageStatsManager, WindowManager, special-access checks, foreground-service and boot/lifecycle APIs.
- **Repositories** are the only persistence path. Domain types must not depend on Room, SQLCipher, Android, Compose or model-runtime classes.

## 4. Prototype component disposition

| Prototype component | Disposition | Production integration guidance |
|---|---|---|
| `domain.focus.FocusAccessTimer` | RETAIN CONCEPT / REFACTOR | Preserve pure deadline arithmetic, supported-duration validation, expiry and restore semantics. Inject clock values; keep scheduling, persistence and Android APIs outside the domain. Revalidate rounding/overflow and expiry edge cases. |
| `domain.focus.FocusEngine` | RETAIN CONCEPT / REFACTOR | Preserve explicit focus phases, selected-target classification, idempotent transitions and fail-closed LIMITED state. Align its state model with Document 05 and avoid leaking package identities beyond the platform boundary. |
| `application.focus.FocusSessionController` | RETAIN RESPONSIBILITY / REWORK CONTRACT | Keep it as the sole grant and transition owner. Separate platform commands/results and repository ports; replace prototype synchronous/thread-constrained assumptions with the approved application execution model. Keep operation IDs and release guards. |
| `FocusSessionCheckpoint` / `FocusSessionRepository` | RETAIN CONCEPT / REDEFINE SCHEMA | Persist only the active session, selected target IDs needed for that session, original grant/deadline and recovery-suppression state. Use typed states and transactional/idempotent updates. Storage and encryption remain subject to canonical production decisions. |
| `AndroidLaunchableTargetAppCatalog` | ADAPT | Preserve scoped ACTION_MAIN + CATEGORY_LAUNCHER lookup, package deduplication, Quran First exclusion and transient label/icon metadata. Recheck package-visibility and Play policy before release. Never use QUERY_ALL_PACKAGES or full installed-package enumeration as a shortcut. |
| `BlockingOverlayHost` | ADAPT AS PLATFORM ADAPTER | Preserve attach/draw/remove distinction, operation identity, stale-callback rejection and truthful UNKNOWN/FAILED results. Do not treat addView success as visible pixels or an OS attestation. |
| Foreground monitor / `ForegroundRecoveryReconciler` | ADAPT AS PLATFORM ADAPTER | Preserve fresh selected-target / non-target / unknown classification, monotonic timestamps and fail-closed handling for stale, incomplete or unordered UsageEvents. Do not retain unselected package history. |
| Capability checks / permission UX | ADAPT | Keep current permission re-check on resume and honest ready/denied/restricted/unknown states. Final permission inventory and onboarding remain subject to Android and distribution review. |
| `FocusSessionService` / `FocusBootReceiver` | GATED ADAPTATION | They are prototype lifecycle mechanisms, not a production entitlement. Reassess whether an FGS and its exact type are justified, whether boot recovery is permitted, notification requirements, Android API behavior and Play declarations. Never promise guaranteed restart. |
| Room + SQLCipher + Keystore adapter | CANDIDATE, NOT AUTOMATICALLY PROMOTED | Prototype ADRs support the feasibility implementation. Reconcile the product-wide storage decision, threat model, migration/corruption/key-loss behavior, backup/transfer exclusion, retention and deletion before production adoption. |
| DataStore duration preference | ADAPT IF STORAGE ADR ACCEPTED | Keep only non-sensitive preferences there; never place active-session target IDs or relational activity state in Preferences DataStore. |
| Diagnostic journal, JSON exporter, device-test report Activity | EXCLUDE FROM USER PRODUCTION FLOW | Keep only a separately reviewed, minimized support/debug mechanism if a future product need is approved. Never export package identities, app usage timelines, audio, transcripts or voice-derived data. |
| Manual overlay host and debug timer simulation | EXCLUDE FROM PRODUCTION | Test-only tools must remain debug/test source-set or developer-only variant. They cannot create production qualification, grants or progress. |
| Prototype Compose screen / MainActivity wiring | REBUILD / ADAPT | Reuse interaction findings, not prototype screen composition or prototype-specific state ownership. Production UI observes application state and sends user actions inward. |

## 5. Proposed app-owned contracts

These are conceptual Kotlin contracts, not final signatures. Exact naming and data types should be settled through pure-domain tests and an ADR before implementation.

### 5.1 Focus domain and platform boundary

| Contract | Minimum information | Important rule |
|---|---|---|
| `FocusSessionController` | Start, stop, observe foreground classification, reconcile, request access release, expire/restrict | Sole owner of Focus transitions and temporary-access grants |
| `ForegroundObservation` | TARGET / NON_TARGET / UNKNOWN, observed-at elapsed time, source/freshness | Do not expose/store arbitrary foreground package history; UNKNOWN is not NON_TARGET |
| `FocusCapabilitySnapshot` | Usage Access, overlay permission, runtime/service readiness, status + checked-at | Re-check current platform state; a prior grant is not current proof |
| `OverlayCommand` | SHOW/HIDE, selected target context when needed, monotonic operation ID | Commands are idempotent and stale callbacks cannot complete a newer operation |
| `OverlayOperationResult` | operation ID, ATTACHED / DRAW_CONFIRMED / REMOVED / FAILED / UNKNOWN, reason | DRAW_CONFIRMED is app-observable frame evidence, not compositor attestation |
| `AccessReleasePermit` | opaque activity/decision reference, policy version, issue time | Created only by application orchestration after an approved qualification decision; Focus does not import Quran/AI types |
| `FocusSessionRepository` | save/load/delete active checkpoint, transactional result | App-owned interface; no Room/SQLCipher types escape the data adapter |
| `FocusClock` | monotonic time, wall time and boot identity | Platform implementation supplies values; domain owns no Android clock calls |

The Focus controller must independently enforce the access-release condition even when it receives an application-issued permit:

1. Focus session is active and not LIMITED/UNKNOWN.
2. Required capabilities are currently ready.
3. Foreground evidence is fresh and sufficient for the current case.
4. No overlay command is pending.
5. If a selected target is foregrounded and a gate was required in this pending-focus cycle, an overlay draw must first have been confirmed for that cycle and its removal must then be confirmed.
6. If no selected target is foregrounded, confirm that no overlay is attached or scheduled to cover a selected target.
7. Persist one idempotent grant ID and the original deadline before publishing TEMP_ACCESS_ACTIVE.
8. If any required evidence or persistence step is missing/unknown/failed, do not create a grant; report LIMITED/UNKNOWN.

At expiry, reconcile against the original deadline and attempt restriction restoration. A late callback must not extend access. Same-boot recovery uses the original monotonic deadline and boot identity. Cross-reboot recovery uses the original wall-clock deadline as best effort, never creates a fresh grant, and respects Force Stop, Task Manager Stop, explicit Stop and permission revocation.

### 5.2 Quran Reading and verification boundary

| Contract | Conceptual request | Conceptual result |
|---|---|---|
| `QuranContentRepository` | Stable edition + passage reference (surah/ayah; page only with verified authorized map) | Canonical passage data/version or unavailable/mismatched reference |
| `QuranActivityController` | Activity type (tilawah/memorization), passage, explicit user task action | Attempt lifecycle and cancellation |
| `AudioCapturePort` | Explicit user-started capture configuration | Ephemeral local audio submission or capture failure/cancel |
| `LocalRecitationVerifier` | Attempt ID, passage/reference version, activity context, ephemeral audio handle | Structured assessment with task stage, status, bounded evidence and model/runtime version |
| `QualificationPolicy` | Assessment + task context + approved policy version | QUALIFIED / NOT_QUALIFIED / UNCERTAIN / TECHNICAL_FAILURE |
| `ActivityRepository` | Attempt, outcome and minimal approved summary | Persisted activity attempt |
| `ProgressRepository` | Approved qualified activity | Independent tilawah or memorization progress update |

The AI feasibility branch's `PROTOTYPE_MATCH`, `PROTOTYPE_MISMATCH`, `PROTOTYPE_UNCERTAIN` and `TECHNICAL_FAILURE` are evaluation-only outputs. They must not be cast or mapped directly to production `QUALIFIED`. Stage 1 content/sequence evidence is not a pronunciation/tajwid judgement. User cancellation is an activity event, not a verifier score.

No raw audio, transcript, phoneme, embedding, confidence value, model tensor or user-linked verification data may be logged, exported, uploaded or sent to Focus. The verifier interface must not expose runtime-specific types.

## 6. End-to-end interaction

~~~mermaid
sequenceDiagram
    actor User
    participant UI as Quran First UI
    participant App as Application Orchestrator
    participant Quran as Quran Activity
    participant Verify as Local Verifier
    participant Policy as Qualification Policy
    participant Activity as Activity / Progress Repositories
    participant Focus as Focus Session Controller
    participant Android as Android Focus Adapters

    User->>UI: Start tilawah or memorization
    UI->>App: Begin activity + passage
    App->>Quran: Create attempt and load canonical passage
    User->>Quran: Explicitly start recitation
    Quran->>Verify: Verify local audio submission
    Verify-->>Quran: Structured assessment / uncertain / technical failure
    Quran->>App: Attempt result
    App->>Policy: Evaluate against approved task policy
    Policy-->>App: Qualification decision
    App->>Activity: Record attempt; advance progress only if qualified
    alt Approved QUALIFIED
        App->>Focus: Request access release with opaque permit
        Focus->>Android: Reconcile capabilities, foreground and overlay state
        Android-->>Focus: Fresh platform evidence
        alt Release condition established
            Focus->>Activity: Persist grant/deadline through Focus repository
            Focus-->>App: Temporary access active
        else Platform state unknown or failed
            Focus-->>App: LIMITED / release not established
        end
    else Not qualified, uncertain, failed or cancelled
        App-->>UI: Show task outcome; no access grant
    end
    Note over Focus,Android: Deadline expiry triggers restriction reconciliation
~~~

Important separation: a Quran attempt may be recorded as qualified and its progress may advance even if Focus release fails. The activity result and the platform access result are separate facts. UI must show that distinction; it must not tell the user that access is active unless Focus confirms the grant and release condition.

## 7. Failure and state semantics

| Situation | Quran / verification | Focus / access | Progress |
|---|---|---|---|
| Verifier returns mismatch | Record NOT_QUALIFIED attempt | Remain pending focus; no grant | No advance |
| Verifier returns uncertain | Record UNCERTAIN attempt and reason category | No grant | No advance |
| Audio/model/reference unavailable | Record technical failure or unavailable state | No grant | No advance |
| User cancels before result | Record CANCELLED attempt | No grant | No advance |
| Qualified under approved policy; overlay release succeeds | Record qualified attempt | Persist same grant and deadline; show access active | Advance relevant activity only |
| Qualified under approved policy; overlay/capability/persistence fails | Keep qualified activity record | LIMITED/UNKNOWN; no active grant claim | Qualified progress may advance independently |
| Deadline expires | No new Quran judgement | Reconcile and request re-restriction; report actual result | Unchanged |
| Process death/reboot | Preserve attempt state according to Quran persistence policy | Reconcile checkpoint and actual OS state; never create a fresh grant | No duplicate progress |
| Force Stop / Task Manager Stop / explicit Stop | No implied task qualification | Suppress recovery; require fresh explicit Focus start | Unchanged |

## 8. Decisions and conflicts to resolve before production integration

### 8.1 Canonical Decision Register conflict

The feature branches currently reuse decision numbers for different decisions:
- Focus branch DEC-026: active-session selected target package persistence and app-selection behavior; DEC-027 app metadata; DEC-028 Focus session recovery.
- AI branch DEC-026: Tilawa v6 / Abdou Quran-ASR Small Stage A shortlist; DEC-027 local inference; DEC-028 bundled model assets; DEC-029 commercial packaging/licensing gate.
- The current `main` Decision Register predates these branch-specific additions.

Do not merge either branch's Decision Register wholesale. Before a production PR, reconcile owner-approved decisions into one canonical main register with unique IDs, explicit source/date/status, and evidence links. Preserve branch-specific technical records separately.

### 8.2 Production decisions still open or gated

| Area | Current position | Required closure |
|---|---|---|
| Focus method / Android distribution | One owner-tested reference device; not a universal lock or Play approval | Representative OEM/API matrix, touch/navigation and failure behavior, written Play policy review for package visibility, special permissions and FGS type |
| Focus background execution | Prototype `specialUse` FGS and boot recovery only | Confirm necessity, valid service type/subtype, visible notification, Android version limits, OEM behavior and Play declaration |
| Local persistence | Room direction approved in Focus prototype ADRs; SQLCipher/Keystore accepted for prototype only. Main DEC-014/015 remain OPEN at reviewed main head. | Canonical product-wide storage ADR, threat model, migration/key-loss/corruption tests, backup/transfer exclusion, deletion/retention/export rules |
| Quran content | MSI Usmani / Hafs direction; exact source and rights not closed | LPMQ/Tanzil edition, page map, reference rights, versioning and checksum |
| AI model/runtime | Stage A candidates shortlisted; DEC-010 OPEN | Exact artifacts, hashes, runtime and dependency approval, license/provenance, bundled package and cache-integrity tests |
| AI commercial distribution | DEC-029 BLOCKED on AI branch | Written rights/legal/IP clearance, SBOM/notices, actual AAB/APK size and device/offline evidence |
| Automatic qualification | DEC-011 and DEC-012 BLOCKED | Qualified Quran reviewer rubric, accepted variants/waqf/resumption, false-qualified target, locked challenge set, confidence intervals and owner approval |
| Tajwid/pronunciation | DEC-013 DEFERRED | Separate feature-specific data, labels, calibration, qualified review and approval |
| Privacy/legal | Local-only user data is product direction, not legal sign-off | Security/privacy review, Indonesian legal review, data retention/deletion and release notice |

## 9. Recommended implementation sequence

1. **Governance reconciliation:** resolve the duplicate decision IDs and promote relevant product-owner decisions into the canonical main register without merging feature branches wholesale.
2. **Domain contracts first:** define pure Kotlin Focus state, deadline, observation, overlay-result and release-permit types; write deterministic state/transition tests.
3. **Application orchestration:** define Quran attempt lifecycle, verifier port, qualification-policy boundary, activity/progress transactions and the access-release orchestration. Keep production qualification disabled while DEC-011/012 remain blocked.
4. **Focus persistence and platform ports:** approve the production storage/security ADR; then implement repository and Android adapters with truthful capability/overlay states.
5. **Android policy/device gate:** validate picker, Usage Access, overlay, FGS, notification, boot/process recovery and OEM matrix; complete written Play assessment before distribution.
6. **AI adapter in its own workstream:** complete Stage A technical, rights, local/offline and device gates on `feat/ai-local-evaluation`. Integrate only through `LocalRecitationVerifier`; keep its SDK/model types behind the adapter. Do not mix AI implementation into the Focus branch.
7. **End-to-end integration:** after the relevant owner decisions, build contract, repository, app-flow and device tests for mismatch/uncertain/failure/cancel, qualified + Focus success, qualified + Focus failure, expiry and recovery.
8. **Production release review:** reconcile all gates, privacy/security/legal review, release artifact and current Play policy. Prototype success alone is not a release criterion.

## 10. Explicit exclusions

This design does not authorize:
- merging `feat/android-focus-prototype` or `feat/ai-local-evaluation` into `main`;
- copying prototype implementation classes or debug UI wholesale into production;
- adding Tilawa, Abdou, ONNX Runtime, QuickJS, sherpa-onnx or another model/runtime dependency to the Android app;
- mapping any AI prototype output directly to `QUALIFIED`;
- enabling automatic access release before DEC-011/012 approval;
- enabling tajwid/pronunciation feedback while DEC-013 is DEFERRED;
- adding a permanent background monitor, accessibility service, device-owner requirement or hidden restart workaround;
- changing data retention, backup, telemetry, analytics, networking or user-data sync policy.

## 11. Review checklist

- [ ] Product owner approves this integration design and its scope.
- [ ] Canonical Decision Register reconciles duplicate branch-local decision IDs.
- [ ] Production storage/security/backup/deletion ADR is accepted.
- [ ] Focus state and release-permit contracts have pure-domain tests.
- [ ] Android foreground/overlay/capability adapters pass the agreed device/API matrix.
- [ ] FGS and package-visibility policy review is documented.
- [ ] Quran content edition/reference rights and stable passage IDs are approved.
- [ ] AI Stage A artifact/runtime/rights/offline/device gates are complete.
- [ ] Qualification rubric and false-qualified threshold are approved; DEC-011/012 closed.
- [ ] Stage 2 tajwid remains disabled until its own evidence and approval gates pass.
- [ ] Privacy/security and Indonesian legal review are complete.
- [ ] Separate implementation PRs are reviewed; no branch is merged without explicit product-owner authorization.
