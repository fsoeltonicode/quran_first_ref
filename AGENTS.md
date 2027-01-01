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
6. The handoff, start instructions, and test log for the assigned workstream, when those files exist on the target branch.
7. Historical handoff material only when its history is relevant; never use a historical snapshot as the source of current implementation or test status.

At the beginning of a resumed session, verify live GitHub state (branch names and heads, open PRs, merge state). Do not treat this file as a substitute for checking the repository.

## 2. Source-of-truth and conflict rules

- **Product intent and explicit owner decisions:** the latest explicit decision from the product owner is authoritative. Record durable decisions in the relevant specification and Decision Register.
- **Product behavior:** `docs/01`–`docs/03` and the relevant feature specification define what the product must do.
- **Software structure and dependency rules:** `docs/05-technical-architecture.md` defines how code must be organized and how components may depend on one another.
- **Unresolved decisions:** `docs/DECISION-REGISTER.md` is the single source of truth. OPEN, BLOCKED, RECOMMENDED, or DEFERRED does not mean approved.
- **Session continuity:** live GitHub state, current branch contents, product specifications, and the Decision Register govern current work. Read the handoff, start instructions, and test log for the assigned workstream only when those files exist on that branch, and verify their claims against GitHub. The `docs/AI-HANDOFF.md` file on `main` is a legacy historical snapshot retained for historical context only; it is not mandatory reading and must not be treated as current project, branch, implementation, or test status.

If two documents conflict, do not silently choose one. Check whether either document is historical or branch-specific, apply the source-of-truth hierarchy above, explain the conflict, and propose the smallest correction. Update affected shared or workstream-specific documents together after the product owner's direction is clear.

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

Document 05 and the Decision Register explicitly leave some implementation choices open, including UI toolkit, navigation, dependency-injection framework, database/encryption strategy, timer recovery details, and remaining audio-pipeline details. **Tilawa Android SDK 3.1.0 is selected** as the canonical recitation engine under ADR-0013; do not reopen or replace it without a new explicit product-owner decision. Its adapter, configuration, asset rights, device support and release evidence remain implementation/release work.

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
- `feat/android-focus-prototype` is completed and frozen. Do not add commits or reopen its feasibility/design work. Use `baseline/focus-v1.0.0` as the read-only Focus reference (currently pinned to `70d03ebb3ef55b4309e943637613d9b0ccaac468`).
- `feat/ai-local-evaluation` is a separate evidence workstream for validating the selected Tilawa engine, datasets, metrics, qualification risk and device behavior. It is not an alternative primary engine-selection workstream. Keep its evidence and reports isolated.
- `feat/tilawa-quran-integration` is the active implementation workstream. Do not rebase, reset, force-push, cherry-pick into, or otherwise modify it as part of repository-maintenance work. Touch it only when the user explicitly scopes a task to that workstream.
- `main` is the shared product/architecture and governance baseline. Never implement directly on it; use a focused branch and PR.
- Repository-readiness/documentation maintenance branches must be based on `main` and limited to shared governance, documentation, and repository tooling. Do not copy feature-branch source trees into them.
- Never implement directly on `main`. Use the assigned feature branch. Before editing, confirm it is based on the latest intended `main`; sync only by a safe fast-forward where possible. Never force-push, reset away, or overwrite unreviewed work.
- Keep commits small, focused, and traceable to a requirement, defect, or Decision Register item.

### Validation, CI, and experiment evidence

- GitHub is the source of truth for repository code, documentation, decisions, branches, pull requests, and configured automation. Make routine repository changes on the assigned remote branch.
- Before relying on CI, inspect the exact branch/ref for workflow files, triggers, jobs, permissions, and recent runs. A workflow that exists on one feature branch is not proof that it exists or runs on another branch.
- Use the validation mechanism appropriate to the workstream. Android Focus validation includes Android build, unit/UI tests, emulator evidence, and separate physical-device/OEM observations. Tilawa evaluation includes pinned SDK/model/verifier/reference/runtime inputs, controlled offline evaluation, dataset and label governance, quality metrics, device-resource measurements, and network/privacy evidence.
- Do not assume either workstream has a complete CI pipeline. When a required workflow, runner, model, device, dataset, reviewer, or test is unavailable, mark the corresponding evidence NOT RUN or BLOCKED and explain the gap. Do not replace missing evidence with an unsupported PASS.
- Developer-workstation Gradle/ADB runs must not be represented as a substitute for an available GitHub Actions gate. Conversely, do not force private recordings or restricted datasets into GitHub Actions merely to make an evaluation appear automated. Use the approved controlled evaluation environment and preserve only non-sensitive, reproducible metadata in the repository.
- Separate source-level tests, hosted-emulator results, physical-device results, offline model-evaluation results, qualified-review outcomes, license reviews, and policy approvals. State exactly which type of evidence supports each claim.
- Do not distribute an APK as a validated candidate unless its exact source commit and successful build evidence are established. Record build metadata and checksums where relevant; do not call a debug artifact a signed production release.
- User data and private evaluation material remain outside GitHub and CI. Do not upload audio, transcripts, phonemes, embeddings, voice-derived diagnostics, selected-app identifiers, app-usage records, credentials, or personal/device identifiers.

### Branch and workstream boundaries

- `feat/android-focus-prototype` exists to determine whether Android Focus mechanisms are technically and operationally feasible. Its test logs, Android CI details, APK instructions, and session handoff are branch-specific.
- `feat/ai-local-evaluation` exists to produce independent evidence for the selected Tilawa engine and Quran First qualification policy. Its pinned SDK/model/runtime evaluation instructions, dataset governance, metrics, and reports are branch-specific; it must not select a competing primary engine without reopening ADR-0013.
- `main` is the shared product and architecture baseline while both feasibility questions are evaluated. Begin integrated production implementation on `main` only after the relevant Focus and AI evidence has been reviewed and explicitly approved by the product owner.
- Do not merge prototype source trees wholesale into `main`. Promote only approved findings, interfaces, requirements, architecture decisions, and deliberately selected implementation work through focused PRs.
- Keep shared governance/product documents consistent across branches, but do not copy branch-specific handoffs, start prompts, CI procedures, or test logs into unrelated branches.
- Never implement directly on `main`. Use the assigned feature branch, preserve unreviewed commits, and do not force-push or reset away work.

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

A change is not complete merely because code or documentation was generated. Report:

- files changed and the branch/workstream they belong to;
- requirement/Decision Register mapping and architecture compliance or approved ADR exceptions;
- exact tests and evaluations actually run, execution environment, commit/model/dataset versions, and results;
- which checks were NOT RUN, BLOCKED, or out of scope;
- offline/network-boundary and private-data handling evidence when relevant;
- remaining risks, untested conditions, and limitations;
- links to the branch, PR, commit, workflow run, and non-sensitive evidence.

For documentation-only changes, validate relative links, branch ownership, document status claims, and cross-document consistency. A documentation change does not require an Android build unless it changes build inputs or workflow configuration.

Never claim a build, test, benchmark, expert approval, licensing clearance, or platform approval succeeded without reproducible evidence.

## 8. If the current AI tool does not auto-read AGENTS.md

The AI must be explicitly instructed to read this file at the start of the task. The user can paste:

> Read AGENTS.md, README.md, docs/05-technical-architecture.md, and docs/DECISION-REGISTER.md first. Verify live GitHub state for the current branch and implementation status. Then read the handoff, start instructions, plan, and test log for the assigned workstream on that branch. Do not treat the legacy docs/AI-HANDOFF.md on main as current status. Follow the architecture and repository instructions before changing anything.

**Non-negotiable rule:** no AI or contributor may implement a different architecture silently. Propose an ADR and obtain approval first. Keep Focus and AI feasibility evidence separate; neither experiment independently authorizes production integration.
