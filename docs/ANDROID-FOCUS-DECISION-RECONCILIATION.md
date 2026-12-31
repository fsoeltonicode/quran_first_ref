# Android Focus — Production Decision Reconciliation

**Status:** REVIEWED PROPOSAL — mapping remains provisional and is not an owner-approved change to the authoritative register.  
**Workstream:** `feat/android-focus-prototype`  
**Scope:** documentation-only; no application code, branch merge, or production implementation authorization.

## 1. Purpose

The Focus and AI feasibility workstreams evolved their own copies of `docs/DECISION-REGISTER.md`. They independently assigned some of the same `DEC-xxx` identifiers to different decisions. A direct merge or copy of either register would therefore make references ambiguous and could silently change the meaning of an approved decision.

This document proposes a deterministic crosswalk for a future canonical register. It does not edit or replace either workstream's register and does not make a proposed decision approved.

## 2. Branch-local source of truth

| Workstream | Branch | Register |
|---|---|---|
| Android Focus | `feat/android-focus-prototype` | `docs/DECISION-REGISTER.md` |
| Local AI evaluation | `feat/ai-local-evaluation` | `docs/DECISION-REGISTER.md` |
| Shared baseline | `main` | `docs/DECISION-REGISTER.md` |

The Focus register is the proposed numbering baseline for this handoff because it contains the product's Focus-specific decisions through DEC-029. The AI register's colliding IDs must be treated as branch-local identifiers until a product owner approves a canonical crosswalk.

**Important:** this is a numbering proposal, not a claim that the Focus register is already the final integrated register. Existing decisions retain their actual status and evidence gates.

### 2.1 Phase 0A review finding — canonical baseline is not yet established

The live `main` register currently contains decisions through DEC-020. The Focus branch contains DEC-021 through DEC-029, while the AI branch contains DEC-021, DEC-022 and DEC-026 through DEC-029. DEC-021 has identical architecture-governance wording in both feature registers; it should be carried forward once, not duplicated. Focus DEC-023 through DEC-025 are not AI-branch decisions and must be preserved if the Focus register is used as the numbering baseline.

Therefore, before adopting this crosswalk on a future integration branch, the owner must explicitly select the canonical baseline. If the Focus register is selected, first carry forward Focus DEC-021 through DEC-029 from the approved Focus source (preserving the exact Focus meanings and statuses), then append the AI-specific decisions under provisional DEC-030 through DEC-034. Do not assume that these records already exist on `main`, and do not update `main` as part of this reconciliation.

## 3. Collision audit

The audit found five conflicting identifiers. The decision meanings differ; none of these pairs may be merged by matching ID alone.

| Identifier | Focus branch meaning | AI branch meaning | Proposed canonical treatment |
|---|---|---|---|
| DEC-022 | Android UI framework (Compose / Material 3 for prototype) | Staged local Quran recitation verification architecture (Stage 1 content/passage evaluation; Stage 2 pronunciation/tajwid research) | Keep Focus DEC-022. Renumber AI DEC-022 to **proposed DEC-030**. |
| DEC-026 | Product app-selection coverage and selection method | Stage A model candidate shortlist (Tilawa v6 / Abdou Quran-ASR Small) | Keep Focus DEC-026. Renumber AI DEC-026 to **proposed DEC-031**. |
| DEC-027 | Selected-app metadata and identity | On-device inference and local-data boundary for Tilawa | Keep Focus DEC-027. Renumber AI DEC-027 to **proposed DEC-032**. |
| DEC-028 | Focus-session persistence and automatic recovery | Bundle Tilawa model assets with the Android application | Keep Focus DEC-028. Renumber AI DEC-028 to **proposed DEC-033**. |
| DEC-029 | Android Focus prototype exit and production handoff | Tilawa package and commercial redistribution clearance | Keep Focus DEC-029. Renumber AI DEC-029 to **proposed DEC-034**. |

No collision was found for AI DEC-023 through DEC-025 because those identifiers are not present as AI decisions in the inspected AI register. Focus DEC-023 through DEC-025 therefore remain unchanged.

## 4. Proposed canonical AI decision IDs

These are proposed IDs only. The decision text, owners, evidence, gate, and status must be copied from the AI workstream without weakening or upgrading its status.

| Proposed ID | Source identifier | Decision title / scope | Source status to preserve |
|---|---|---|---|
| DEC-030 | AI branch DEC-022 | Staged local Quran recitation verification architecture: Stage 1 passage/content matching; Stage 2 pronunciation/tajwid research | DECIDED — architecture direction only; implementation and quality gates remain separate |
| DEC-031 | AI branch DEC-026 | Stage A candidate shortlist: Tilawa v6 primary candidate; Abdou Quran-ASR Small comparator | DECIDED — feasibility shortlist only; not a production model/runtime approval |
| DEC-032 | AI branch DEC-027 | On-device inference and local-data boundary | DECIDED — inference local; raw audio and voice-derived data stay local; unrelated approved app functions may use internet |
| DEC-033 | AI branch DEC-028 | Bundle model, verifier and Quran reference assets in the Android application | DECIDED — distribution direction only; exact artifact, rights, hash, integrity, size and offline gates remain |
| DEC-034 | AI branch DEC-029 | Bundled package and commercial redistribution clearance | BLOCKED — retain all legal/IP, provenance, SBOM, package-size and device-evidence blockers |

### Required wording safeguards

- DEC-030 must not be paraphrased as approval of an AI model or automatic qualification.
- DEC-031 must not be described as selection of a production model, SDK, runtime, checkpoint, or license.
- DEC-032 must not be broadened into a claim that the entire application must always be offline; the approved boundary is local inference and local user/voice data.
- DEC-033 does not override DEC-034. Product direction to bundle does not grant redistribution rights.
- DEC-034 remains BLOCKED until the exact audit evidence and legal/IP sign-off are recorded.
- The owner planning assumption that permissions are available may be used for planning and controlled non-public technical work; it is not legal clearance and does not remove the DEC-034 commercial/public release gate.
- Existing Focus DEC-026 through DEC-029 retain their Focus meanings and evidence. No Focus approval is transferred to the AI workstream or vice versa.

## 5. Canonical-register migration procedure

When the product owner authorizes register consolidation:

1. Freeze the source branch register revisions and record their commit SHAs in the migration commit.
2. Start from the then-current `main` register; do not replace it with either feature branch's full register.
3. Preserve all shared baseline decisions and their current statuses.
4. Add the Focus-only decisions using the Focus branch IDs only after confirming they do not conflict with the current main register.
5. If the owner selects the Focus register as the baseline, first carry forward Focus DEC-021 through DEC-029 to the approved integration baseline, preserving the shared DEC-021 only once and preserving Focus DEC-023 through DEC-029 exactly.
6. Add the AI decisions under proposed DEC-030 through DEC-034 only after owner approval of the crosswalk and canonical baseline.
7. For each migrated row, preserve owner, date, rationale, evidence links, gate, and exact status. Do not promote OPEN, RECOMMENDED, BLOCKED, or DEFERRED to DECIDED.
8. Add a short legacy-ID note in the AI workstream handoff stating that AI branch DEC-022 and DEC-026–029 map to canonical DEC-030–034 respectively. Keep the original branch history intact.
8. Validate that every in-repository `DEC-xxx` reference resolves to exactly one canonical decision or is explicitly marked as a historical branch-local reference.
9. Review the complete diff and obtain product-owner approval before merging or changing `main`.

Do not merge the two register files wholesale, cherry-pick one register over the other, or use a global text replacement for the colliding IDs. References must be updated by meaning and source context, not by number alone.

## 6. Non-negotiable decision gates retained

The following remain open or blocked regardless of the numbering crosswalk:

- Quran source terms, commercial use, caching/offline and redistribution (DEC-006).
- Verified page-to-ayah mapping and rights (DEC-007).
- Sequential journey/cursor rules and progress metric definitions (DEC-008 / DEC-009).
- Exact AI artifact/runtime, provenance, license, checksums and device evidence (DEC-010 and proposed DEC-031).
- Qualified-reviewer-approved qualification rubric (DEC-011 — BLOCKED).
- Pre-registered false-qualified risk target, challenge set, statistical method and held-out evaluation (DEC-012 — BLOCKED).
- Tajwid/pronunciation assessment (DEC-013 — DEFERRED).
- Storage encryption, key lifecycle, backup, deletion, retention and independent security review (DEC-014 / DEC-015).
- Indonesian privacy/legal review (DEC-016 — BLOCKED).
- Android/OEM matrix, package visibility, overlay, foreground-service and Google Play policy review (DEC-001 / DEC-003 / DEC-004 and related Focus gates).
- Bundled model commercial redistribution clearance (proposed DEC-034 — BLOCKED).

## 7. Branch-safety record

This proposal is stored on `feat/android-focus-prototype` only. It does not:

- modify `main` or `feat/ai-local-evaluation`;
- merge, rebase, reset, force-push, or cherry-pick either workstream;
- edit either branch's existing Decision Register;
- change Android source, Gradle dependencies, manifests, assets, app version, or release artifacts;
- authorize production integration or public distribution.

The existing prototype remains a feasibility artifact at v0.3.2 / versionCode 14. Production implementation must be a separately authorized workstream after decision reconciliation and the relevant gates.

## 8. Review checklist

- [ ] Product owner approves the proposed canonical mapping DEC-030 through DEC-034.
- [ ] Product owner confirms the Focus register numbering baseline is acceptable for consolidation.
- [ ] Source branch commit SHAs are recorded at migration time.
- [ ] No decision status or evidence gate is weakened during migration.
- [ ] All cross-references are resolved by decision meaning, not blind ID replacement.
- [ ] Consolidation is reviewed as a separate change before any merge to `main`.
