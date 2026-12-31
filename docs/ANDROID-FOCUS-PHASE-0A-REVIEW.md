# Android Focus — Phase 0A Audit Review and Change Plan

**Status:** READ-ONLY AUDIT COMPLETE; MAPPING REVIEW PENDING OWNER APPROVAL.  
**Date:** 31 December 2026  
**Authorized scope:** documentation and planning only on `feat/android-focus-prototype`.  
**Explicit exclusions:** no application code, no Decision Register rewrite, no merge/rebase/cherry-pick, no change to `main` or `feat/ai-local-evaluation`.

## 1. Executive result

The live repository and branch-local decision registers were inspected before any write. The proposed AI crosswalk to DEC-030–DEC-034 is internally collision-free against the current Focus register, but it is **not yet ready to be treated as canonical**. The principal unresolved governance issue is that `main` currently contains the shared register only through DEC-020, while the Focus branch contains additional decisions DEC-021–DEC-029. A future canonical register assembled from `main` must explicitly promote and preserve those Focus decisions before appending the AI-specific decisions.

The owner-approved planning assumption is that all required permissions and rights are available for planning and controlled non-public technical work, with legal verification to be completed later. This is recorded as a **planning assumption only**. It is not a legal opinion, evidence of rights, or release clearance. No public/commercial distribution is authorized by this assumption.

No branch or file was changed during the read-only audit.

## 2. Live repository snapshot

Repository: `fsoeltonicode/quran_first`

| Ref | Verified commit | Compare to main | Notes |
|---|---|---:|---|
| `main` | `c0df4b39a4d8a4aaad346a1bafce5db42f91cd94` | baseline | Shared Decision Register currently through DEC-020 |
| `feat/android-focus-prototype` | `1acffc9c1dbb33b5cbdee2cc68ef8e3cad28d012` | 357 ahead / 0 behind | Assigned documentation/planning branch for this task |
| `feat/ai-local-evaluation` | `d541764fd60034d380d6a6485045ef0674b7bba8` | 64 ahead / 0 behind | Separate AI feasibility branch; read-only in this task |

- Both feature branches share merge base `c0df4b39a4d8a4aaad346a1bafce5db42f91cd94`.
- No open pull request was found in the repository at audit time.
- Focus CI run #464 (`52957260526`) for the latest Focus documentation commit completed successfully for architecture/privacy checks, lint, unit tests, debug APK build, metadata/checksum and artifact upload. Optional Compose instrumentation was SKIPPED.
- No push workflow run was returned for the inspected AI branch head; the AI workstream's own log also records no AI-specific workflow. Focus CI is not AI model-evaluation evidence.

## 3. Decision-ID collision review

### 3.1 What the live registers show

- DEC-021 is present in both feature registers with identical architecture-governance meaning and wording. It is a shared decision, not a semantic collision.
- Focus DEC-023, DEC-024 and DEC-025 exist in the Focus register and are not AI-specific entries in the AI register. Their Focus meanings and statuses must be preserved.
- Five identifiers are semantically different across the workstreams: DEC-022 and DEC-026 through DEC-029.
- The current `main` register stops at DEC-020. Therefore the Focus-only decisions DEC-021 and DEC-023–DEC-029 are not yet part of the shared baseline on `main`.

### 3.2 Reviewed provisional crosswalk

| Existing ID | Focus meaning to preserve | AI meaning | Provisional AI ID |
|---|---|---|---|
| DEC-022 | Android UI framework (Compose/Material 3 for prototype) | Staged local Quran recitation verification architecture | DEC-030 |
| DEC-026 | Focus app-selection coverage and selection method | Stage A candidate shortlist (Tilawa v6 / Abdou Quran-ASR Small) | DEC-031 |
| DEC-027 | Selected-app metadata and identity | On-device inference and local-data boundary | DEC-032 |
| DEC-028 | Focus-session persistence and automatic recovery | Bundle model, verifier and Quran reference assets | DEC-033 |
| DEC-029 | Android Focus prototype exit and production handoff | Tilawa package/commercial redistribution clearance | DEC-034 |

**Review conclusion:** the proposed numbers DEC-030–DEC-034 are free in the two feature registers inspected and preserve both workstreams' existing DEC-026–DEC-029 meanings. The mapping is a sound candidate, but the audit does not approve it or establish a canonical register by itself.

### 3.3 Required governance correction before canonical adoption

If the owner chooses the Focus register as the numbering baseline, the future integration branch must first carry forward the Focus register's DEC-021–DEC-029 entries from the approved Focus source, while confirming the identical shared DEC-021 entry is not duplicated. It must preserve Focus DEC-023–DEC-025 and Focus DEC-026–DEC-029 exactly, including their owners, evidence, rationale and status. Only then may the AI-specific decisions be appended as provisional DEC-030–DEC-034.

If the owner instead chooses another canonical baseline, repeat the collision audit against that baseline before assigning IDs. Do not perform a global search-and-replace, copy either register wholesale, or renumber references without an explicit crosswalk.

### 3.4 Provisional status safeguards

| Provisional AI ID | Source decision | Status and boundary to preserve |
|---|---|---|
| DEC-030 | AI branch DEC-022 | DECIDED architecture direction only; not model selection, qualification or production approval |
| DEC-031 | AI branch DEC-026 | DECIDED feasibility shortlist only; not exact model, SDK or runtime approval |
| DEC-032 | AI branch DEC-027 | DECIDED local inference and local user/voice-data boundary; unrelated approved app functions may use internet |
| DEC-033 | AI branch DEC-028 | DECIDED bundled-distribution direction only; not technical integration or rights clearance |
| DEC-034 | AI branch DEC-029 | BLOCKED commercial/public distribution gate; do not upgrade its status |

DEC-011 and DEC-012 remain BLOCKED. DEC-013 remains DEFERRED. DEC-010 remains OPEN. The relevant Focus device, privacy/security, storage, Android/OEM and Play-policy gates also remain as recorded in their source register.

## 4. Owner planning assumption for permissions and rights

The owner selected **assumption** for the planning treatment of permissions. Apply it as follows:

1. For this production planning work, assume required permissions are obtainable/available for the intended technical work. Do not make documentation, architecture design or sequencing wait solely for a future legal confirmation.
2. The assumption may be used to plan controlled, non-public technical work. It does not independently establish that a particular artifact, Quran reference derivative, training dataset, SDK, runtime, dependency or commercial use is legally cleared.
3. Keep artifact identity, exact revisions, checksums, provenance, dependency inventory/SBOM, notices, package size, local integrity, privacy and offline behavior as technical verification tasks.
4. Do not publicly distribute, publish, sell or commercially release model/reference assets until the relevant rights and notices have been verified for the exact shipped artifacts and the responsible legal/IP review is recorded.
5. The AI branch's DEC-029 remains BLOCKED in its source register. This task does not edit that branch or change its status. The provisional future DEC-034 must preserve the same release gate.
6. Existing DEC-006/DEC-007 content-source and page-map statuses, DEC-016 privacy/legal status, and other source-register statuses are not changed by a planning assumption.

This distinction prevents the project from treating an owner planning assumption as documentary proof or as a waiver of release obligations.

## 5. Documentation and plan changes authorized by this approval

The approved work is limited to:

- add this Phase 0A audit/review record;
- update the Focus production implementation plan to reflect the reviewed-but-unapproved crosswalk, the `main` baseline gap, and the owner planning assumption;
- clarify that the assumption does not change the AI branch's Phase 0 execution gates or authorize Stage A execution;
- add a README link to the review record;
- optionally clarify the existing reconciliation proposal so it cannot be mistaken for an already canonical register.

Not authorized:

- editing either branch's `docs/DECISION-REGISTER.md`;
- changing any decision status;
- changing AI handoff, AI Phase 0, AI evaluation logs, AI ADRs or AI workflow;
- changing Kotlin/Gradle/manifest/dependency/model files;
- creating an integration branch, PR, merge or release artifact.

## 6. Recommended next sequence

1. Owner reviews the provisional crosswalk and selects the future canonical register baseline.
2. Owner approves or revises DEC-030–DEC-034 as a mapping; this is a separate decision from accepting the production implementation plan.
3. Only after that approval, prepare a canonical-register migration proposal on a separately authorized integration branch based on the exact approved `main` SHA.
4. Preserve source decisions and statuses; request review before any register becomes authoritative.
5. Keep the rights assumption for planning, but retain exact-artifact and commercial-release evidence gates.
6. Begin Phase 1 production domain contracts only after the integration branch and scope are explicitly authorized.

## 7. Branch-safety and validation record

- Target branch for authorized documentation changes: `feat/android-focus-prototype`.
- Protected from writes in this task: `main` and `feat/ai-local-evaluation`.
- No branch merge, rebase, reset, force-push or cherry-pick is part of the work.
- Documentation-only validation: check changed-file paths, Markdown headings/tables, relative links, status wording and branch ownership; inspect the resulting commits and branch comparison.
- Android build is not required for documentation-only changes unless a build input or workflow is changed.
- Any CI result must be reported from the exact post-change commit. A skipped instrumentation job is not a passing instrumentation test.

## 8. Approval checklist

- [ ] Owner selects the canonical register baseline.
- [ ] Owner approves or revises the provisional DEC-030–DEC-034 crosswalk.
- [ ] Future canonical migration preserves Focus DEC-021–DEC-029 and AI source meanings/statuses.
- [ ] Rights assumption is understood as planning-only, not legal clearance.
- [ ] Phase 1 production implementation is separately authorized.
