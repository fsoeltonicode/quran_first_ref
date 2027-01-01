# Android Focus — Frozen Technical Baseline

**Status:** FROZEN REFERENCE BASELINE  
**Baseline version:** Focus prototype v0.3.2 / versionCode 14  
**Reference branch:** `feat/android-focus-prototype`  
**Branch tip at closeout:** `70d03ebb3ef55b4309e943637613d9b0ccaac468`  
**Final implementation commit:** `4949cc483cacf29fbe7bb1d8db850def10663ba8`  
**Documentation closeout commit:** `04ff09a79e49f18ffdbfb79b7fd957bc0a1c8e27`  
**Last observed CI at branch tip:** Android CI #504 — SUCCESS  
**Product owner decision:** Prototype exit accepted; this is a technical reference, not a production-release approval.

## 1. Purpose

This document establishes `feat/android-focus-prototype` as the completed technical reference for the Focus capability in Quran First. The branch is no longer an active feature-development workstream. Its source, tests, decisions, evidence and limitations are retained as the reference baseline for the main application.

The active Quran + Tilawa integration work remains on `feat/tilawa-quran-integration`. That branch may integrate and adapt Focus at application boundaries, but it must not silently redesign or weaken the accepted Focus behavior.

## 2. Immutable reference identity

Use the exact commit SHA when reproducing or comparing the baseline:

- Branch tip: `70d03ebb3ef55b4309e943637613d9b0ccaac468`
- Final Focus implementation: `4949cc483cacf29fbe7bb1d8db850def10663ba8`
- Documentation closeout: `04ff09a79e49f18ffdbfb79b7fd957bc0a1c8e27`

The branch-tip commit is a documentation-only commit ("docs(focus): link Phase 0A audit review") on top of the prior history. The implementation and closeout commits above are recorded in the existing prototype handoff documents.

**GitHub reference branch:** `baseline/focus-v1.0.0` has been created directly in GitHub and points to branch-tip commit `70d03ebb3ef55b4309e943637613d9b0ccaac468`. This is the available GitHub-side baseline pointer. A Git tag named `focus-baseline-v1.0.0` has not been created because the connected GitHub operations do not expose tag creation. Do not mistake the reference branch for an immutable tag; protect it from updates and deletion using repository rules.

## 3. What this baseline contains

The prototype establishes a tested reference implementation and design for:

- Scoped launcher-app catalog and explicit multi-select of target apps.
- Foreground observation using Android UsageStatsManager.
- Best-effort screen-level barrier using `TYPE_APPLICATION_OVERLAY`.
- Overlay operation lifecycle and app-observable attach/draw/remove states.
- Focus state engine and session controller.
- Encrypted local active-session checkpoint storage using Room/SQLCipher with Android Keystore key wrapping.
- Same-boot and guarded post-unlock reboot recovery paths.
- Explicit-stop / Force Stop / Task Manager Stop recovery suppression.
- Local, minimized diagnostics and device-test export.
- Architecture, privacy, lifecycle, timer, recovery, and selection tests and decision records.

The authoritative implementation remains in the reference branch. Do not copy the entire prototype tree into `main` or the integration branch as a substitute for understanding its contracts.

## 4. Evidence and limitations

The existing closeout records state:

- Prototype v0.3.2 / versionCode 14 was accepted as the final prototype.
- Product-owner hands-on testing was reported on one Samsung Galaxy A52 (SM-A525F), Android 14 / API 34.
- The owner reported successful target-app overlay behavior and session/reboot recovery on that reference device.
- GitHub Actions #412 passed architecture/privacy gates, lint, JVM unit tests, debug APK build, checksum/metadata and artifact upload.
- GitHub Actions #504 passed on the branch tip after the documentation-only closeout link was added.
- Optional Compose instrumentation was skipped; it must not be described as passed.
- The device-test JSON independently records overlay lifecycle observations, but some picker/foreground fields are NOT_TESTED. Recovery success is recorded as tester-reported, not independently proven by that JSON.

Focus is a **best-effort screen-level barrier**, not an OS-level lock or unbypassable restriction. Android system navigation, permissions, Force Stop, OEM behavior and platform policy remain outside the app's absolute control.

This baseline is accepted for technical reference and controlled integration. It does not itself approve broad Android/OEM compatibility, Google Play distribution, or production release. Those remain separate release gates.

## 5. Required source documents on the reference branch

The following documents are authoritative supporting evidence. Read them at the pinned branch/commit, not from an unrelated branch copy:

- `docs/ANDROID-FOCUS-PROTOTYPE-RESULTS.md` — accepted outcome, evidence and handoff.
- `docs/ANDROID-FOCUS-DEVICE-TEST-REPORT.md` — physical-device test record and caveats.
- `docs/FOCUS-TEST-LOG.md` — test history and final validation snapshot.
- `docs/DECISION-REGISTER.md` — Focus decision status and evidence gates.
- `docs/ANDROID-FOCUS-PRODUCTION-INTEGRATION-DESIGN.md` — proposed production boundaries and component disposition.
- `docs/ANDROID-FOCUS-PRODUCTION-IMPLEMENTATION-PLAN.md` — integration phases and acceptance criteria.
- `docs/ANDROID-FOCUS-DECISION-RECONCILIATION.md` — decision-ID reconciliation proposal; not automatic approval.
- `docs/ANDROID-FOCUS-PHASE-0A-REVIEW.md` — repository/decision review and branch-safe plan.

Key implementation areas include `app/src/main/java/com/quranfirst/app/domain/focus`, `application/focus`, `platform/android/focus`, `data/local`, plus matching unit and instrumentation tests under `app/src/test` and `app/src/androidTest`.

## 6. Integration contract for the main application

The integration branch must:

1. Treat the pinned Focus baseline as the source of truth for Focus behavior and accepted design decisions.
2. Preserve the Focus state/session semantics, timer/deadline behavior, selected-app privacy, overlay lifecycle guards, recovery admission/suppression rules, and explicit user-control rules.
3. Preserve the distinction between app-observable overlay lifecycle signals and OS/compositor guarantees.
4. Adapt only what is required at application boundaries (dependency injection, app navigation, repositories, Quran session lifecycle, UI composition and build integration).
5. Document every semantic deviation with rationale, impact, owner decision and a regression test.
6. Never remove a baseline safeguard or change a Focus decision silently.
7. Keep Focus independently testable after integration.

A difference from the baseline is not automatically a defect: classify it as (a) necessary integration adaptation, (b) intentional approved product change, (c) regression/omission, or (d) not applicable. Only concrete evidence of a regression or an approved change may reopen a baseline decision.

## 7. Branch governance

- `feat/android-focus-prototype` is **FROZEN / COMPLETE** for normal feature development.
- `baseline/focus-v1.0.0` is the pinned GitHub reference branch created at the accepted closeout SHA. It must not receive feature commits.
- Do not delete the branch.
- Do not merge the prototype branch wholesale into `main`.
- Do not add new features or refactor the prototype merely to match the integration branch.
- Bug fixes to the reference itself require an explicit change request, impact analysis, owner approval, tests, and a new baseline version/tag if accepted.
- The main application team should consume the pinned commit, tag and documentation as reference material.
- `feat/tilawa-quran-integration` remains ACTIVE and is the place for ongoing Quran/Tilawa integration work.

Repository branch protection is a GitHub settings control and is not changed by this document. An administrator must apply a ruleset/branch protection rule to prevent direct pushes and require reviewed changes. Until that is enabled, FROZEN is a governance declaration, not an enforced GitHub permission boundary.

## 8. GitHub baseline pointer and protection

The reference branch `baseline/focus-v1.0.0` was created directly in GitHub from the exact closeout SHA. Verify its current target at:

`https://github.com/fsoeltonicode/quran_first/tree/baseline/focus-v1.0.0`

The connected GitHub integration can create branches and update repository files, but it does not expose Git tag creation or branch-protection/ruleset mutation. Therefore:

- Do not claim that the Git tag `focus-baseline-v1.0.0` exists.
- Do not claim that GitHub branch protection is active.
- The baseline reference branch is a stable pointer by convention, not an enforced immutable object.
- A repository administrator must enable a ruleset in GitHub for `baseline/focus-v1.0.0` (restrict updates, restrict deletions, block force pushes; no bypass actors) and separately protect `feat/android-focus-prototype` if desired.
- If the GitHub connector later exposes tag creation, create the annotated tag at the exact pinned SHA; do not retarget it after publication.

## 9. Change-control checklist

Any proposed baseline change must include:

- Why the pinned behavior is insufficient or incorrect.
- Exact source files and behavior affected.
- Compatibility and privacy/security impact.
- Evidence from a reproducible test or device observation.
- Regression tests and CI results.
- Explicit product-owner approval.
- A new versioned baseline identity if accepted.

## 10. Relationship to release approval

This document closes the Focus prototype as a completed reference workstream. It does **not** close the separate product release gates for Android/OEM coverage, Google Play policy, accessibility, privacy/security review, or production acceptance. Those gates belong to the integrated application and must be tracked independently.
