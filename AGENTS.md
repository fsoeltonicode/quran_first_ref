# Mandatory Instructions for AI Agents and Contributors

**Applies to:** every AI assistant, coding agent, automated code-generation/refactoring tool, and human contributor working in this repository.  
**Priority:** mandatory repository rules. Read before planning, editing, generating code, reviewing, or opening a pull request.

## 1. Required reading before every task

Read these files in this order before making changes:

1. `AGENTS.md` — these working rules.
2. `README.md` — current product scope and delivery status.
3. `docs/05-technical-architecture.md` — the normative architecture baseline.
4. `docs/DECISION-REGISTER.md` — approved, open, blocked, and deferred decisions.
5. The relevant product specification(s), prototype plan(s), and research references.
6. `docs/AI-HANDOFF.md` — current project history and next actions.

At the beginning of a resumed session, verify live GitHub state (branch names and heads, open PRs, merge state). Do not treat this file as a substitute for checking the repository.

## 2. Source-of-truth and conflict rules

- **Product intent and explicit owner decisions:** the latest explicit decision from the product owner is authoritative. Record durable decisions in the relevant specification and Decision Register.
- **Product behavior:** `docs/01`–`docs/03` and the relevant feature specification define what the product must do.
- **Software structure and dependency rules:** `docs/05-technical-architecture.md` defines how code must be organized and how components may depend on one another.
- **Unresolved decisions:** `docs/DECISION-REGISTER.md` is the single source of truth. OPEN, BLOCKED, RECOMMENDED, or DEFERRED does not mean approved.
- **Session continuity:** `docs/AI-HANDOFF.md` records progress, but it must be checked against current GitHub state.

If two documents conflict, do not silently choose one. Explain the conflict, propose the smallest correction, and update the affected documents together after the product owner's direction is clear.

## 3. Mandatory architecture contract

Every implementation, prototype, refactor, test harness, and generated code change MUST conform to `docs/05-technical-architecture.md`.

The binding baseline is:

1. **Modular monolith.** Start with one native Android application and clear internal boundaries. Do not introduce microservices, a backend, or multiple deployable services for convenience.
2. **Native Android prototype in Kotlin.** The Android feasibility prototype is Kotlin-based as stated in its approved plan. Keep it small and isolated. Do not infer that all other framework/library choices are already approved.
3. **Layered dependency direction.** Presentation -> application/use cases -> domain contracts/rules. Data and Android platform adapters implement interfaces consumed inward. Domain rules must not depend on Android framework classes, UI classes, database APIs, model-runtime classes, or network clients.
4. **Package/component boundaries.** Keep presentation, application orchestration, domain focus, domain Quran activity, domain verification, domain progress, data/persistence, Android focus adapters, and Android audio adapters separate as defined in Document 05.
5. **One-way UI state flow.** UI renders state and sends user actions inward. UI must not own business rules, persistence, Android permission logic, overlay calls, or verification qualification decisions.
6. **Focus ownership.** Only the Focus Session Controller may create/revoke temporary access grants and own focus/timer transitions. Use explicit states and idempotent transitions. Never start a countdown until the documented access-release condition is confirmed.
7. **Verification isolation.** Local Recitation Verifier evaluates audio/content and returns a structured result. It must not call the focus controller, show/hide overlays, start timers, or grant access.
8. **Progress integrity.** Only approved qualified Quran activities advance verified progress. Tilawah and memorization remain independent. Prototype/manual test results cannot change production progress.
9. **Platform isolation.** Usage Access, overlay, microphone, scheduling, and other Android APIs stay behind narrow platform adapters. Domain/application code consumes app-owned interfaces and result types.
10. **Local-only user data.** User-generated and user-linked data stays on the user's device. No cloud inference, upload, remote diagnostics, telemetry, analytics, crash reporting, advertising SDK, user-data sync, or backend user profile. Asset/content downloads are a separate inbound flow and must never carry user data.
11. **Truthful failure states.** Failed, stale, unavailable, or unconfirmed platform/model operations are UNKNOWN/FAILED/UNCERTAIN as appropriate. Never convert missing evidence into success.
12. **Small, testable increments.** Pure domain rules first; platform adapters second; UI integration after their contracts are testable. Keep Android and AI prototype work on separate branches and PRs.

## 4. Do not make open technology choices silently

Document 05 and the Decision Register explicitly leave some implementation choices open, including UI toolkit, navigation, dependency-injection framework, database/encryption strategy, timer recovery details, audio pipeline, and AI runtime/model.

For an open choice:

1. Inspect requirements and current official documentation.
2. Compare a small number of realistic options against the product constraints.
3. Record the recommendation, trade-offs, version/license/security/network implications, and migration cost in a short Architecture Decision Record (ADR) under `docs/adr/`.
4. Mark it PROPOSED. Do not implement a choice that materially changes architecture until the product owner approves it.
5. After approval, mark the ADR ACCEPTED and update Document 05 and the Decision Register if necessary.

Never add a library, backend, framework, Gradle module, SDK, service type, network endpoint, or permission merely because it is familiar or convenient. Pin exact dependency versions; do not use dynamic versions such as `+`.

## 5. Privacy and security invariants

- Raw recitation audio, temporary buffers, transcripts, recognized words, phoneme sequences, embeddings, confidence values, verification results, Quran progress/history, selected-app identifiers, foreground observations, and user-linked diagnostics must not leave the device.
- Do not add network upload code, remote logging, crash-reporting/analytics SDKs, ad SDKs, device fingerprinting, cloud backups of user data, or user sync.
- Do not place recordings, private datasets, identifiers, app-usage records, tokens, credentials, or user diagnostics in GitHub or CI artifacts.
- Model/content assets may be downloaded only through an explicit, reviewed inbound-only flow. Verify the request does not transmit user data or stable user/device identifiers.
- Keep logs local, minimized, and free of personal content or selected package names.
- No unapproved microphone capture or hidden recording. Recording starts only after the user's explicit action and visible recording state.

## 6. GitHub-first Git and pull-request discipline

### Required execution model

- **GitHub is the source of truth and the execution environment for routine development.** Make source and documentation changes on the assigned remote feature branch through GitHub (GitHub UI or the authorized GitHub connector).
- Do not create or rely on a local clone/worktree for routine implementation. Do not run Gradle builds, automated tests, or Android instrumentation tests on a developer workstation as a substitute for GitHub Actions.
- If GitHub access, branch permissions, or the required Actions runner is unavailable, stop at that boundary and report the blocker. Do not silently switch to local execution.
- Do not claim a local working tree is clean or checked when no local working copy was inspected. Verify the live remote branch, commit, pull-request, and Actions state instead.
- At the start of every task, check the live branch heads, compare the relevant feature branch with its intended base, inspect open PRs, and inspect the latest relevant GitHub Actions runs. This handoff and other documents may be stale.
- Use `feat/android-focus-prototype` for Android focus work and `feat/ai-local-evaluation` for AI local-evaluation work. Never mix the two workstreams in one change set.
- Never implement directly on `main`. Use the assigned feature branch. Before editing, confirm it is based on the latest intended `main`; sync only by a safe fast-forward where possible. Never force-push, reset away, or overwrite unreviewed work.
- Keep commits small, focused, and traceable to a requirement, defect, or Decision Register item.

### GitHub Actions, tests, and APK delivery

- Pushes to the Android feature branch and pull requests targeting `main` are validated by GitHub Actions. Automated build and test evidence must come from the relevant Actions run, not from an unrecorded local command.
- The Android workflow currently lives on `feat/android-focus-prototype`. Before relying on a workflow from another branch (including `main` or `feat/ai-local-evaluation`), confirm that `.github/workflows/android-ci.yml` exists on that branch and inspect its live triggers/jobs. On the Android branch, the automatic job runs `clean lintDebug testDebugUnitTest assembleDebug` and uploads a debug APK with SHA-256 and build metadata. Confirm the relevant branch's run succeeded before describing an APK as build-ready or sharing it.
- The current Compose instrumentation job is **optional/manual**: it runs only when the Android CI workflow is started with `run_instrumented_ui=true`. It is not currently a required push/PR check. Report it as NOT RUN, SKIPPED, FAILED, or PASSED according to the actual run; never imply that the normal push workflow executed it.
- Do not use local ADB instrumentation as a replacement for GitHub Actions. When hosted instrumentation is unavailable or unstable, record the test as NOT RUN/BLOCKED and explain the gap. Do not convert missing evidence into PASS.
- Physical-device/OEM checks cannot be established by a generic GitHub-hosted emulator run. The product owner may download a CI-built APK and perform an explicitly identified physical-device validation. Record only reviewed, non-identifying results and the exact artifact/commit; never upload raw diagnostic exports or user data to GitHub/CI.
- Download the APK from the successful GitHub Actions run's Artifacts section. Confirm the artifact name, commit SHA, version/build metadata, and SHA-256 file. The current debug artifact is retained for 14 days; check the live run rather than assuming an older artifact is still available.
- The current pipeline is **CI plus debug-artifact delivery**, not a signed production release or automatic Google Play deployment. Do not call it a complete production CD pipeline. Release signing, AAB generation, and store publication require their own approved workflow and release gates.
- If a required job fails, do not distribute that run's APK as a validated candidate. Inspect the Actions logs, fix the source on the same feature branch, commit, and let GitHub Actions produce fresh evidence and a new artifact.

### Pull-request discipline

- Create focused PRs when a coherent, reviewable increment is ready; include:
  - requirement/Decision Register IDs addressed;
  - affected architecture layers and components;
  - ADR links for any approved new technology or deviation;
  - tests actually run in GitHub Actions and the exact run/result;
  - whether instrumentation and physical-device tests were run, skipped, blocked, or not applicable;
  - privacy/network boundary impact;
  - known limitations and evidence/artifact links.
- Do not merge a PR unless the product owner explicitly instructs the merge.
- A technical review by an AI is not an external specialist approval.

## 7. Definition of done

A change is not complete merely because code was generated. Report:

- files and components changed;
- architecture compliance or approved ADR exceptions;
- build/test commands actually run and their outputs;
- offline/network-boundary evidence when relevant;
- remaining risks and untested conditions;
- links to the branch/PR/commit.

Never claim a build, test, benchmark, expert approval, licensing clearance, or platform approval succeeded without reproducible evidence.

## 8. If the current AI tool does not auto-read AGENTS.md

The AI must be explicitly instructed to read this file at the start of the task. The user can paste:

> Read AGENTS.md, README.md, docs/05-technical-architecture.md, docs/DECISION-REGISTER.md, and docs/AI-HANDOFF.md first. Follow the architecture and repository instructions before changing anything.

**Non-negotiable rule:** no AI or contributor may implement a different architecture silently. Propose an ADR and obtain approval first.
