# Phase 2 Development Backlog — Quran First

**Status:** Sequenced plan after P2.1 audit closeout  
**Baseline date:** 2 January 2027  
**Purpose:** Turn the P2.1 evidence and gap register into a gated, reviewable Phase 2 plan. This backlog is not an authorization to start production implementation.

## 1. Product direction and non-negotiable boundaries

- One native Android application / modular monolith.
- Tilawa is the canonical local recitation engine, behind an app-owned adapter and capability registry.
- Quran reading/tilawah and memorization are distinct journeys and progress domains.
- Focus is the primary product capability and remains a best-effort Android overlay, not an unbypassable lock. The product loop requires a qualifying Tilawah or Hafalan activity before temporary access to selected apps.
- AI inference must run on-device; raw audio and user-linked inference data must not be uploaded for cloud processing. The app need not be fully offline: approved non-AI network functions (for example, content or model-asset downloads) may be used after an explicit data-flow/privacy/security review. No cloud AI inference, remote analytics, telemetry, remote crash reporting or advertising.
- UI does not call the SDK directly.
- The verifier returns evidence/assessment; it cannot control Focus.
- Only the Focus Session Controller owns overlay, access-grant and timer transitions.
- Verified progress changes only through an approved qualification policy.
- DEC-011/012 remain blocked; therefore AI cannot grant Focus access or update verified progress until approved.
- No Quran content, SDK/model/runtime commercial redistribution, legal/privacy or Play-policy clearance is implied.

## 2. Phase 2 workstreams and exit criteria

### P2.2 — Product Scope & User Journey Lock

**Objective:** Freeze the user-visible MVP journey before production architecture is finalized.

Deliverables:
- Mandatory Focus-first onboarding and first-run setup (selected apps + duration template).
- Permission education/request/re-check flows for microphone, Usage Access and overlay, with graceful paths when denied/revoked.
- Primary navigation: Focus-first home; Tilawah and Hafalan are the qualifying Quran actions.
- Reader journey: surah/ayah selection, continuous reading, display preferences and audio entry.
- Tilawah journey: free recitation and declared passage behavior, recording state, provisional feedback, stop/review and history.
- Memorization/setoran journey: surah/ayah range, sequential sessions, error/uncertainty feedback and review.
- Separate last-qualified passage and sequential journey cursor for tilawah and memorization.
- Result states: qualified, partial, uncertain, cancelled, technical failure and not assessed; do not invent automatic qualification while DEC-011/012 are blocked.
- Progress/history terminology, including attempts, qualified sessions, ayah coverage, activity duration, streaks, percentages, SDK-native assessment summaries (only when supported) and empty states.
- Accessibility, large text, touch targets and truthful Focus wording.

Exit gate:
- Product owner approves scope, screen map, journeys, edge cases and MVP exclusions.
- DEC-008/009 metric scope and DEC-022 product direction are recorded; DEC-005 choices are 5/15/30/45/60 minutes with a 15-minute default; per-activity/timer semantics remain open.
- No unresolved behavior is silently filled with assumptions.

### P2.3 — Production Architecture Blueprint

**Objective:** Define production package/component contracts and dependency direction against Document 05.

Proposed logical areas:
1. App Shell & Navigation.
2. Quran Reader and Content Repository.
3. Tilawa Adapter, Audio Capture, Event Collector and Session Orchestrator.
4. Assessment/Qualification Policy boundary (disabled until DEC-011/012 approval).
5. Focus Domain, Session Controller and Android platform adapters.
6. Progress & Activity History.
7. Local Storage, Privacy and Security.
8. Diagnostics and Settings.

Deliverables:
- Component diagram and package ownership.
- App-owned interfaces, state machines, typed failure/uncertainty states and data-flow diagrams.
- ADRs for unresolved framework/storage choices.
- Test seams and architecture-quality rules.
- Dependency/SBOM and asset boundary.
- Explicit mapping from P2.1 reuse matrix to proposed production components.

Exit gate:
- [x] Document 05 and Decision Register alignment reviewed.
- [x] No vendor SDK or Android platform types leak into domain/presentation.
- [x] Focus, verifier and progress ownership tests are specified.
- [x] Product owner approved ADR-0014 and ADR-0015 architecture directions on 2 January 2027.
- [ ] Accessibility/RTL, navigation restoration, supported-device, exact dependency/license, security threat-model, privacy/legal, backup/retention/deletion and persistence recovery evidence must pass before their respective implementation gates.

### P2.4 — Quran Reader & Content Readiness

**Objective:** Establish correct, authorized, versioned Quran content and navigation.

Deliverables:
- Source and rights decision for MSI Usmani/Hafs Arabic and Kemenag translation.
- Content manifest: source, edition, version, retrieval date, attribution, file size, SHA-256 and license/terms.
- Structural validation for all surahs/ayahs and explicit numbering.
- Complete Tilawa reference-coordinate to display-coordinate mapping, including repeated words, orthographic variants, basmala and ayah boundaries.
- Fail-closed mapping behavior for ambiguous/unmapped positions.
- Page mapping only if DEC-007 rights and exact edition/profile are confirmed.
- Reader UI contract, accessibility and content update/corruption behavior.

Exit gate:
- DEC-006/007 evidence and approvals complete for the enabled content surfaces.
- Mapping coverage and challenge tests pass.
- No unlicensed content is bundled or distributed.

### P2.5 — Tilawa Engine & Audio Readiness

**Objective:** Make the selected SDK integration reliable and inspectable, with on-device inference and an explicit non-AI network boundary under app-owned contracts.

Deliverables:
- Pinned SDK/model/verifier/reference/runtime/configuration identity and checksum manifest.
- A thin app-owned adapter for lifecycle and the SDK capabilities actually used by the product (free recitation, declared passage, event stream, checker, position, policy, mistakes and terminal states); do not add a generic plugin framework or unsupported features.
- Raw event/type preservation for forward compatibility.
- Deterministic event ordering/deduplication and explicit terminal-event semantics.
- Audio contract: mono 16 kHz Float32, ordered suspendable pushes, bounded buffering/backpressure and explicit stream-end reason.
- Permission, interruption, cancellation, stop/drain and buffer-cleanup tests.
- On-device inference proof, no audio or user-linked inference-data egress, telemetry disabled, no unapproved report/evidence upload, merged-manifest and dependency/SBOM review. Document and review any non-AI network path separately.
- Physical-device CPU/RAM/latency/thermal/battery/microphone measurements.
- Separate provisional live feedback from terminal assessment.

Exit gate:
- Adapter/audio contract tests pass.
- Runtime/assets are integrity-checked and AI inference runs on-device without network fallback; audio and user-linked inference data do not leave the device.
- Physical-device baseline meets owner-approved performance floor.
- Commercial/public distribution-rights clearance is handled by the designated release owner. Engineering integration does not certify those rights; the release owner must complete the required clearance before distribution.

**Important:** P2.5 does not enable automatic qualification. DEC-011/012 remain separate human/product gates.

### P2.6 — Focus Production Readiness

**Objective:** Determine whether the Focus best-effort overlay is sufficiently reliable and policy-compatible to include.

Deliverables:
- Narrow app selection/package visibility design.
- Usage Access/overlay permission education and revocation reconciliation.
- Foreground observer and overlay adapter contracts.
- Focus Session Controller state machine and idempotent operations.
- Timer semantics, monotonic deadline strategy, reboot/process-death recovery and explicit-stop behavior.
- Failure states when observation/overlay state cannot be confirmed.
- OEM/API test matrix including Samsung, Xiaomi/Redmi, OPPO, vivo and realme where available.
- Android/Google Play policy assessment, including package visibility and any foreground service use.
- User-facing disclosure that this is a best-effort barrier.

Exit gate:
- DEC-001/002/003/004/005 evidence and owner/policy decisions are complete for the chosen scope.
- Focus does not claim OS-level suspension or guarantee.
- Real-device lifecycle and failure tests pass on the approved matrix.

### P2.7 — Progress, Local Storage & Privacy

**Objective:** Define durable local records without conflating attempts, history and verified progress.

Deliverables:
- Activity and assessment models; history vs verified progress.
- Separate tilawah and memorization progression.
- Separate last-qualified passage and sequential journey cursor.
- Local DB/encryption/key lifecycle ADR and threat model.
- Backup/restore, retention, deletion, reset and export rules.
- Migration, corruption, key invalidation and reinstall tests.
- Minimized local diagnostics with no package/user/audio content.
- Privacy inventory, data-flow review and deletion UX.

Exit gate:
- DEC-014/015 decisions and ADRs accepted.
- Local-only boundary verified.
- Indonesian privacy/legal review completed before beta/public release under DEC-016.

### P2.8 — Release Blueprint & Development Gate

**Objective:** Consolidate evidence and make a formal GO / CONDITIONAL GO / NO-GO recommendation.

Deliverables:
- MVP feature boundary and exclusions.
- Vertical-slice implementation plan and acceptance criteria.
- Test matrix: unit, contract, UI, emulator, physical device, offline/network, content, model quality, privacy, lifecycle and accessibility.
- Release SBOM, asset rights record, privacy notice and Play policy review.
- Known limitations, support matrix, rollback/recovery plan and versioning.
- Explicit gate table showing every BLOCKED/OPEN decision and accountable owner.

Exit gate:
- Product owner reviews evidence and chooses GO, CONDITIONAL GO or NO-GO.
- No blocked release gate is silently waived.
- A production branch is created only after explicit owner authorization.

## 3. Suggested implementation order after gates

The following is a dependency-aware order, not a fixed sprint estimate:

1. **App Foundation** — approved app shell, navigation, DI/framework decisions, build reproducibility and architecture tests.
2. **Quran Reader** — authorized corpus, validated navigation and word/display mapping.
3. **Tilawa Integration** — app-owned adapter, event contract, audio lifecycle and offline assets.
4. **Activity History** — record attempts and technical outcomes without claiming verified progress.
5. **Progress** — implement only approved metrics and qualification boundary.
6. **Focus Module** — platform adapters and controller after Android/policy gates.
7. **App Orchestration** — connect Quran task, approved assessment policy, Focus and progress.
8. **QA & Release Preparation** — physical-device, privacy, rights, policy, accessibility and release gates.

Do not implement the final orchestration first. Keep each vertical slice independently testable and preserve fail-closed states.

## 4. Dependency and decision map

| Workstream | Key dependencies / decisions |
|---|---|
| P2.2 Product journeys | DEC-008, DEC-009; user-flow and product requirements |
| P2.3 Architecture | Document 05, ADR-0013, DEC-014/015/018 |
| P2.4 Quran content | DEC-006, DEC-007 |
| P2.5 Tilawa | DEC-010, DEC-011/012/013, asset/runtime rights, DEC-017/018 |
| P2.6 Focus | DEC-001 through DEC-005, DEC-018 and Play policy |
| P2.7 Progress/privacy | DEC-008/009, DEC-011/012, DEC-014/015/016/017 |
| P2.8 Release | All applicable gates, especially DEC-006/007/011/012/016/017/018 and asset/runtime rights |

## 5. Explicit no-go conditions

Do not proceed to AI-driven Focus release or verified progress while:
- Qualification policy is not approved (DEC-011).
- False-qualified threshold and held-out challenge-set evidence are not approved (DEC-012).
- Orchestration does not enforce the separation between verifier, Focus controller and progress policy.

Do not distribute a commercial/public build while:
- Quran content/page-map rights are unresolved (DEC-006/007).
- The designated release owner has not completed the required SDK/model/verifier/reference/runtime distribution-rights clearance.
- Indonesian privacy/legal review is incomplete (DEC-016).
- Supported device floor and required physical-device evidence are not established (DEC-018).
- Focus is included without the applicable Android/Play policy and device evidence.

## 6. Phase 2 governance

- P2.1 closeout documents are audit artifacts; the Decision Register remains the authority for decision state.
- Any new technology or unresolved framework choice requires an ADR and owner approval.
- Keep Focus and Tilawa evidence distinct.
- Use focused branches and PRs. Never implement directly on `main`.
- Do not merge PRs or start production integration without explicit product-owner approval.
- Keep private audio, evaluation data, identifiers and user diagnostics out of GitHub and CI.
- Report exact commit/run/device/model/version for every evidence claim.


## 7. P2.3 execution record — 2 January 2027

The P2.3 architecture blueprint and owner-approved architecture-direction ADRs are recorded on branch `docs/p2-3-production-architecture-blueprint-2027-01`:

- [P2.3 Production Architecture Blueprint](P2.3-PRODUCTION-ARCHITECTURE-BLUEPRINT.md)
- [ADR-0014 — UI Toolkit, Navigation and Dependency Composition](adr/0014-ui-navigation-dependency-composition.md) — ACCEPTED direction only; implementation evidence open.
- [ADR-0015 — Local Persistence, Encryption and Key Lifecycle](adr/0015-local-persistence-encryption.md) — ACCEPTED direction only; DEC-014/015 and security/privacy gates open.

The blueprint specifies logical component/package ownership, app-owned contracts, typed failure states, Focus/Quran/progress state boundaries, data flows, test seams, architecture quality rules, SBOM/asset boundaries and the P2.1 reuse/refactor/rebuild/hold mapping. It does not select or install dependencies.

**P2.3 status: ARCHITECTURE DIRECTION APPROVED BY PRODUCT OWNER; IMPLEMENTATION GATES OPEN.** ADR-0014/0015 direction approval and normative cross-review are recorded. Accessibility/device, navigation, security/privacy, data lifecycle and all other DEC/GAP evidence gates remain open or blocked as recorded. This record does not authorize production implementation or close any evidence gate.


### P2.3 owner approval record — 2 January 2027

The product owner approved all P2.3 architecture recommendations, with the stated conditions, tests and blockers retained. ADR-0014 and ADR-0015 are accepted as architectural direction only. DEC-023 is decided for direction; DEC-014/015 remain open, DEC-016 remains blocked, and all Focus, Quran content, qualification, device, licensing and release gates retain their existing status. No production code or dependency implementation is authorized.
