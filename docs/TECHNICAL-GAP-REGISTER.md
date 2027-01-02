# P2.1 Technical Gap & Risk Register

**Status:** Open work register established at P2.1 closeout  
**Snapshot date:** 2 January 2027  
**Rule:** A green CI run does not close product, model-quality, physical-device, licensing, legal or release risks.

## 1. Severity and status

- **P0 — release blocker:** must be resolved before beta/public release or before the affected capability is enabled.
- **P1 — production implementation blocker:** must be resolved before the relevant production vertical slice is accepted.
- **P2 — hardening:** required before broad device rollout or operational maturity.
- **OPEN:** work not completed.
- **BLOCKED:** cannot proceed until an external decision/evidence gate is satisfied.
- **IN PROGRESS:** active work with verifiable evidence.
- **CLOSED:** evidence and acceptance condition reviewed and satisfied.
- **NEEDS VERIFICATION:** a historical or suspected issue has not yet been checked against the current target branch/HEAD; do not treat it as a confirmed gap until verified.

## 2. Register

| ID | Severity | Gap / risk | Evidence and impact | Closure evidence | Owner / dependency | Status |
|---|---|---|---|---|---|---|
| GAP-001 | P1 | Focus behavior is best-effort, not OS enforcement | v0.3.2 demonstrated the overlay on one owner-tested Galaxy A52 / Android 14. Overlay does not suspend target packages; system navigation, Settings, force stop, uninstall and permission revocation remain available. | Preserve truthful product wording; representative OEM/API and touch/system-navigation validation before broader rollout. | Android + Product; DEC-001/004 | OPEN — production matrix only |
| GAP-002 | P1 | Focus foreground observation and background execution are not production-qualified | Scoped picker, UsageStats foreground observation, user-started FGS and guarded reboot recovery are implemented in v0.3.2; owner reports reference-device success. OEM/API and Play policy constraints remain. | Supported Android/OEM matrix, lifecycle/power-management tests, FGS type/declaration and written policy assessment, plus documented failure UX. | Android + Policy; DEC-002/003 | BLOCKED — production/distribution only |
| GAP-003 | P1 | Focus overlay state needs stronger production confirmation | v0.3.2 records five ATTACHED / DRAW_CONFIRMED / NOT_ATTACHED cycles and owner reports Instagram/TikTok behavior. The sanitized JSON's foregroundProbeOutcome and pickerOutcome remain NOT_TESTED and target identities are intentionally omitted. | Retain app-level requested/attached/draw-confirmed/removed/unknown contract; obtain deterministic foreground/picker evidence and permission-loss/touch/system-navigation/OEM tests for production. | Android; DEC-004 | OPEN — production evidence incomplete |
| GAP-004 | P1 | Timer and recovery semantics are defined and implemented in the prototype; production lifecycle evidence remains incomplete | ADR-0009/0010 define same-boot elapsedRealtime deadlines, same-grant reboot recovery from the original wall-clock deadline, fail-closed behavior for detectable rollback/inconsistent state, and explicit-stop suppression. Timer/recovery unit and integration tests exist; owner reports same-session and reboot recovery on Galaxy A52 / Android 14. | Carry the contract into the integrated controller; retain exact-deadline, clock-change/rollback, corrupted checkpoint, Force Stop/Task Manager/notification Stop, OEM and boot-service validation; no fresh grant or duration reset. | Product + Android; DEC-005 | IN PROGRESS — prototype contract and implementation evidenced; production/device validation open |
| GAP-005 | P1 | Durable Focus checkpoint is proven in the prototype but not yet in the integrated production composition | The separate v0.3.2 branch wires Room/SQLCipher repository, controller and service for active Focus checkpoints; P2.3/main does not yet integrate that composition. | Rebuild the production composition behind app-owned ports; verify durable save/restore, process death, deadline preservation, fail-closed recovery, security review and DEC-014/015 closure. | Android; DEC-014/015 | OPEN — integration/security gate |
| GAP-006 | P0 | Quran content source and redistribution rights unresolved | Bundled MSI/Kemenag data is technically present; technical availability is not permission for commercial caching/redistribution. | Written source terms, commercial/offline/cache/attribution/update permission and approved content provenance. | Product + Quran content owner + Legal; DEC-006 | BLOCKED |
| GAP-007 | P0 | Page-to-ayah map rights and correctness are not yet evidenced | Product direction for page selection is approved; the designated external owner handles rights clearance. Exact map provenance, layout fit and correctness still require evidence. | External rights sign-off plus exact-edition/layout identity, checksum, completeness tests and qualified content confirmation. | Designated content/rights owner + Quran content; DEC-007 | RIGHTS OWNER DELEGATED; TECHNICAL VALIDATION OPEN |
| GAP-008 | P1 | Quran reference/display mapping is not yet a release-grade exhaustive mapping | Current aligner uses normalization/edit-distance and fails closed on unmappable word; edge cases need full coverage. | Versioned map and test corpus for orthographic variants, repeated words, basmala, ayah boundaries and ambiguous coordinates. | Quran content + Android; DEC-006/007 | OPEN |
| GAP-009 | P1 | Session completion UX and advisory feedback contract need specification | Product direction is to complete a user-started Tilawah/Hafalan session and show any simple SDK check as advisory feedback only; no AI judgement gates completion or Focus access. | Specify explicit completion action/state, neutral feedback labels, unavailable/error handling and tests proving feedback cannot block completion or be called a correctness verdict. | Product + Android; DEC-011 | OPEN — product direction decided; UX/contract detail pending |
| GAP-010 | P2 | Statistical quality threshold is not required for advisory-only SDK feedback | SDK output has no authority over Focus access, session completion or verified progress in the approved flow. | Reopen only if a future proposal makes AI/SDK output authoritative; then require a held-out challenge set, subgroup analysis, confidence intervals and owner approval. | Product + ML + Quran reviewers; DEC-012 | DEFERRED — NOT A CURRENT MVP GATE |
| GAP-011 | P1 | Audio stream lifecycle contract incomplete | Need explicit end reason, ordered suspendable pushes, bounded buffers and stop/drain/cancel semantics. | Contract tests for format, order, backpressure, silence, interruption, cancellation, end and cleanup. | Android + ML | OPEN |
| GAP-012 | P1 | Tilawa event semantics need exhaustive contract tests | Event stream and return values may overlap; terminal events, unknown events, SDK exceptions and cancellation must be mapped safely. | Contract test suite; subscribe-before-push; deterministic dedupe; unknown -> uncertainty; technical error never becomes success. | Android + ML | IN PROGRESS |
| GAP-013 | P1 | Complete runtime/model asset identity and integrity not closed | SDK, stream model, verifier, reference and runtime need exact provenance and checksum/size manifest; on-device execution and compatibility must be demonstrated. | Full SBOM/asset manifest, pinned versions/checksums, on-device inference test and no-audio/user-data-egress evidence. | Android + ML; DEC-010 | OPEN |
| GAP-014 | P1 | Physical-device performance and compatibility unmeasured broadly | Hosted emulator pass does not prove microphone/runtime performance on real low/mid/high devices. | Agreed device matrix, CPU/RAM/latency/thermal/battery results and microphone routing/interruption tests. | Android + ML; DEC-018 | OPEN |
| GAP-015 | P0 | Indonesian privacy/legal sign-off is assigned externally and remains outstanding | Product owner delegated the legal/privacy assessment to a designated external owner; engineering direction remains local-first with no telemetry/user-data egress. | External owner signs off controller, lawful basis, notices, rights, DPIA decision and breach obligations; engineering supplies accurate data-flow and storage evidence. | Designated external Legal/Privacy owner; DEC-016 | BLOCKED — EXTERNAL RELEASE GATE |
| GAP-016 | P1 | Storage lifecycle/security details remain open | Owner prefers the simplest reliable local-first direction: Room for relational records, DataStore for small non-sensitive preferences, no cloud sync, no raw audio by default and sensitive data excluded from automatic backup pending policy. | Threat model/security review; finalize encryption/key strategy if required, backup/transfer, retention, deletion/reset and migration/corruption tests. | Android + Security + external Privacy owner; DEC-014/015/016 | OPEN — STORAGE DIRECTION APPROVED; DETAILS PENDING |
| GAP-017 | P1 | Final minimum OS/device floor remains open | Prototype minSdk does not equal a product support commitment; Tilawa SDK compatibility is only one constraint. | Approved min OS/hardware floor and tested representative device matrix. | Product + Android; DEC-018 | OPEN |
| GAP-018 | P2 | Branch protection and review enforcement are weak | Branch protection reported disabled on inspected branches. | Owner-approved rulesets/required checks and documented exception policy. | Repository admin + Product | OPEN |
| GAP-019 | P2 | Gradle build reproducibility needs review | A historical integration audit noted possible missing committed Gradle Wrapper and use of system Gradle in CI; this has not been confirmed against the current target HEAD. | Inspect current target HEAD; if confirmed, pin trusted wrapper scripts/JAR/properties and checksum, or document an approved alternative. | Android / CI | NEEDS VERIFICATION |
| GAP-020 | P1 | Production composition/orchestration needs clean ownership | Prototype integration must not let verifier callbacks control Focus or directly update verified progress. | App-owned orchestration and architecture tests proving controller/policy ownership. | Android + Product; DEC-011/012 | OPEN |
| GAP-021 | P1 | Progress model and journey cursor need product rules | History, verified progress, last-qualified passage and sequential cursor are distinct concepts. | Approved metrics, transition rules and acceptance examples for tilawah and memorization separately. | Product + Quran content; DEC-008/009 | OPEN |
| GAP-022 | P2 | UI/UX and accessibility have not been locked against production journey | Prototype screens do not replace approved onboarding, permissions, reader, result and history flows. | P2.2 journey, wireflow, accessibility acceptance and product approval. | Product + Design | OPEN |

## 3. Explicit non-gaps / evidence already established

These items are not treated as unresolved merely because the overall product is not ready:

- The active Tilawa integration branch has a green hosted CI run #770 for exact commit `31321b1311769375fa49c2a5fb87202b27c61b3e`.
- Run #770 build/lint/unit/APK/manifest/offline-asset checks and emulator instrumentation job completed successfully.
- The silence-boundary test correction was test-only; no production detector algorithm was changed by that commit.
- The Focus prototype has a frozen baseline pointer.
- The repository has an approved on-device inference direction, a no-telemetry baseline and a canonical Tilawa SDK architecture selection.
- The product architecture already requires verifier/Focus/progress ownership separation.

These facts close only their specific evidence items. They do not close related GAPs unless the stated closure evidence is met.

## 4. Gate summary

### Must remain blocked before any AI-driven access release or verified progress

- GAP-009 / DEC-011 — explicit session-completion UX and advisory-feedback contract.
- GAP-010 / DEC-012 — deferred unless SDK output is proposed as an authority for access or verified progress.
- GAP-020 — app orchestration and policy ownership.
- Until those close, AI results must remain non-authoritative: no Focus access grant and no verified progress update.

### Must remain blocked before beta/public or commercial distribution

- GAP-006 / GAP-007 — Quran source/page-map rights.
- GAP-013 — SDK/model/verifier/reference/runtime identity, integrity and on-device execution evidence.
- Distribution-rights clearance is assigned to the designated release owner. It remains a public/commercial release sign-off, but is not an engineering team's engine-selection or integration task.
- GAP-015 — external Indonesian privacy/legal sign-off (release gate).
- GAP-014 / GAP-017 — real-device performance and supported device floor.
- GAP-001 / GAP-002 / GAP-003 — Focus capability and policy evidence if Focus is included in the release.

## 5. Change-control rule

Update a row only when evidence is available. Record the exact commit, workflow run, document/ADR, device, reviewer or written permission that supports closure. Do not close a risk based solely on a successful compilation, emulator pass, prototype demo, AI-generated assessment or informal verbal assumption.
