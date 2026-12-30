# AI Handoff — Quran First

> **Current state update — 29 December 2026:** The active Android branch is `feat/android-focus-prototype`; verify the live head before continuing. Current app version is 0.2.7 / code 9. Selected-app identity resolution uses LauncherApps scoped to the exact user-selected package, with icon data kept locally; missing metadata prevents accepting the selection. The foreground probe maps a matching selected package back to its friendly label and filters unselected events. **GitHub is the source of truth for routine development:** make code/documentation changes on the remote feature branch, run automated build/tests in GitHub Actions, and distribute only the APK artifact from a successful Actions run. Do not use a local workstation build or local ADB test as a substitute. Current automatic CI covers lint, JVM unit tests and APK assembly; Compose instrumentation remains an optional/manual GitHub-hosted emulator job via `workflow_dispatch`, not a normal push/PR gate. Physical-device validation of the current picker/runtime remains a separate owner-reported check. Raw per-device diagnostic exports must stay off GitHub/CI. Keep AI work isolated on `feat/ai-local-evaluation`; do not merge to `main` without explicit owner instruction.

**Last updated:** 28 December 2026 — Android Focus report schema v2  
**Purpose:** Persistent handoff for the next AI/developer session. Read this file first, then verify the live GitHub state before changing anything.

---

## 1. Mission

Continue building **Quran First**, a local-first Android app that helps an adult user build a Quran-reading/memorization habit and manage access to selected distracting apps.

The two technical questions are deliberately separated:

1. **Android focus feasibility:** Can an ordinary Android app reliably and honestly provide a best-effort blocking overlay on selected apps?
2. **Local Quran recitation verification:** Can a compact model assess passage/content coverage locally, with a sufficiently low false-qualified risk?

Do not jump directly to a production app. Prove feasibility with small, isolated prototypes first.

## 1A. Mandatory architecture governance

Every AI agent and contributor must read the repository-root `AGENTS.md` before working. It is mandatory, not optional context. The normative architecture is `docs/05-technical-architecture.md`.

- Follow modular-monolith and layered boundaries.
- Keep dependencies pointing inward; domain logic stays pure Kotlin.
- Keep presentation, focus, Quran activity/progress, local verification, data, and Android adapters separate.
- The verifier must never directly unlock selected apps or control overlays/timers.
- Keep all user-generated and user-linked data on-device.
- Do not choose open frameworks/libraries by installing them first. Use an ADR under `docs/adr/` and obtain owner approval.
- Every implementation PR must include the architecture compliance checklist from Document 05.
- Do not claim a build, test, specialist review, legal approval, licence clearance, or device result without evidence.

If the next AI environment does not auto-read `AGENTS.md`, explicitly direct it to read `AGENTS.md`, `README.md`, `docs/05-technical-architecture.md`, `docs/DECISION-REGISTER.md`, and this handoff before any work.


## 2. Repository and verified Git state

Repository: https://github.com/fsoeltonicode/quran_first  
Default branch: `main`

### Completed in this session

- Reviewed PR #1, including the README, product specifications 01–10, Decision Register, Android prototype plan, AI verification prototype plan, and research references.
- Recorded the product owner's direction that user-generated and user-linked data must remain on the user's device.
- Clarified the status of the privacy document: the product privacy baseline is approved; legal/regulatory approval is not claimed as completed.
- Checked relative Markdown links across all 15 files in PR #1; no broken internal file links were found.
- Added a technical-documentation review note to PR #1. This was an AI-assisted review, not an external human specialist sign-off.
- Squash-merged PR #1 into `main`.
- Added root `AGENTS.md` as mandatory instructions for every AI agent/contributor.
- Promoted `docs/05-technical-architecture.md` to the normative architecture baseline, including layer ownership, dependency rules, open technology choices, ADR governance, testing requirements, and a compliance checklist.
- Recorded DEC-021 in the Decision Register: every AI and contributor must follow the agreed architecture; deviations require an approved ADR.
- Updated README and this handoff to point future AI sessions to the mandatory architecture instructions.

PR #1: https://github.com/fsoeltonicode/quran_first/pull/1  
Merge commit: `e6c8641b15063a909edfbd2d790b8d03baf390c2`  
Merge message: `docs: audit remediation and prototype plans`

### Branches created

- `feat/android-focus-prototype`
- `feat/ai-local-evaluation`

Both were created from the merge commit above and were verified to have the same SHA as `main` at creation time. They did not contain prototype code yet.

### Outstanding branch housekeeping

The old branch `docs/audit-remediation-prototype-plan` was **not deleted**. PR #1 is merged, so its work is already in `main`, but the branch ref remains on GitHub. The previous GitHub connection did not expose a delete-branch operation. Do not assume this branch has disappeared; delete it later through GitHub UI or a supported GitHub ref-delete operation. Do not delete `main` or either prototype branch.

### What is not yet done

- No runnable Android app or Android prototype code.
- No runnable AI evaluation harness or packaged AI model.
- No CI workflow or automated app build/test pipeline.
- No physical-device/OEM validation.
- No completed AI benchmark, curated dataset, or final qualification threshold.
- No network-capture proof that a future build emits zero user data.
- No external Android specialist review, qualified Quran reviewer sign-off, Play Console approval, or legal sign-off.
- No production release is approved.

Never describe any of these as completed unless there is new evidence in the repository or test artifacts.

---

## 3. Product rules that must not be broken

### 3.1 Local-only user-data boundary

The product owner's explicit product direction is that **user-generated and user-linked data must never leave the user's device**.

This includes, at minimum:

- Raw recitation audio and temporary audio buffers/files.
- Transcripts, recognized words, phoneme sequences, embeddings, confidence values, and voice-derived representations.
- Verification outcomes linked to a user or passage.
- Quran activity history, memorization/tilawah progress, and focus-session state.
- Selected app package identifiers and foreground-app observations.
- User/device-linked diagnostics.

Baseline prohibitions:

- No cloud audio inference or upload for transcription, scoring, debugging, support, model training, or review.
- No analytics, remote crash reporting, advertising SDKs, device fingerprinting, hidden telemetry, cloud sync, or user profile backend.
- No app-usage timeline and no inspection of covered third-party app screen contents.
- No automatic export of user data or real recordings to GitHub, CI, issue trackers, or model providers.

Static Quran content or model assets may be downloaded **to** the device only through an explicitly reviewed flow. Such downloads must not carry user recitations, transcripts, app usage, progress, or unnecessary user identifiers. Verify network behavior rather than relying on a library/model-card claim.

For prototype tests, use synthetic/sample data or properly authorized local test recordings. Keep real recordings and any identifiable data out of the repository.

The owner has said that privacy-law work is not the priority because the app should not send user data outside the phone. Respect the implementation priority: build and prove a strict local-only architecture; do not let speculative legal discussion derail prototype work. However, do not claim that local-only processing automatically removes every legal obligation or falsely mark legal review as completed. Keep any release-stage legal/policy item accurately recorded.

### 3.2 Focus-control invariant

A qualified Quran activity does **not** by itself prove that temporary access to selected apps is available.

The access timer starts only after the applicable access-release condition is confirmed:

- When a selected app is foregrounded and an overlay was confirmed visible during the current pending-focus session: remove it and confirm the best available app-level removal/state checks.
- When a selected app is foregrounded but no overlay was ever confirmed visible in that pending session: keep access limited/unknown; do not start the timer.
- When no selected app is foregrounded: confirm no overlay is attached or scheduled and required capabilities are ready.

If the release state is failed or unknown, do not show an active countdown. A requested overlay operation is not proof that it succeeded.

The overlay is a **best-effort screen-level barrier**, not OS package suspension, not a guaranteed lock, and not an unbypassable restriction. Android navigation, protected system screens, permission revocation, force-stop, and uninstall remain available.

### 3.3 Quran and AI integrity

- Initial recitation target: Hafs 'an 'Asim, MSI Usmani reference, subject to source/content rights confirmation.
- ASR/content matching is not Tajwid assessment and is not a religious ruling.
- Do not let an unconstrained language model autocorrect an expected verse and then count that corrected output as evidence of a correct recitation.
- A real qualification policy requires qualified Quran reviewers and a locked, independently evaluated test set.
- AI prototype results must never grant app access or update production verified progress.
- Prototype outcomes: `PROTOTYPE_MATCH`, `PROTOTYPE_MISMATCH`, `PROTOTYPE_UNCERTAIN`, `TECHNICAL_FAILURE`.
- Uncertainty is a valid outcome, not a pass.

---

### Current ADR decisions (27 December 2026)

Five ADRs are recorded on the Android prototype branch. ADR-0001 has product-owner approval for prototype implementation only; production acceptance is still gated by validation. ADR-0002, ADR-0003, ADR-0004 and ADR-0005 remain proposals:

- `docs/adr/0001-ui-framework-jetpack-compose.md` — APPROVED FOR PROTOTYPE; production validation pending.
- `docs/adr/0002-local-persistence-room-datastore.md`
- `docs/adr/0003-dependency-injection-manual-constructor.md`
- `docs/adr/0004-on-device-ai-runtime-sherpa-onnx.md`
- `docs/adr/0005-android-focus-runtime-session-lifecycle.md` — PROPOSED; Activity-independent focus session and user-visible foreground-service candidate. DEC-003 remains BLOCKED pending platform and Google Play evidence.

Read each ADR before choosing these frameworks. Keep status PROPOSED until the validation criteria and owner approval are recorded. Do not install or wire a library merely because an ADR recommends it.

## 4. Source-of-truth documents

Read these before implementation, in this order:

1. `AGENTS.md` — mandatory instructions for every AI agent/contributor.
2. `README.md` — product summary and current delivery status.
3. `docs/05-technical-architecture.md` — normative architecture source; mandatory conformance.
4. `docs/01-product-vision.md`
5. `docs/02-user-flow.md`
6. `docs/03-product-requirements.md`
7. `docs/04-android-first-platform-assessment.md`
8. `docs/06-quran-data-progress-specification.md`
9. `docs/07-ai-recitation-verification-specification.md`
10. `docs/08-ui-ux-specification.md`
11. `docs/09-data-privacy-specification.md`
12. `docs/10-testing-release-plan.md`
13. `docs/DECISION-REGISTER.md` — single source of truth for open decisions.
14. `docs/PROTOTYPE-ANDROID-FEASIBILITY.md` — Android experiment plan.
15. `docs/PROTOTYPE-AI-VERIFICATION.md` — AI evaluation plan.
16. `docs/RESEARCH-REFERENCES.md` — external sources and research provenance.

Do not silently override a product requirement or close a Decision Register item without its stated evidence and owner decision.

---

## 5. Next work — priority A: Android prototype

**Work on:** `feat/android-focus-prototype`  
**Do not commit prototype code directly to `main`.** Create a focused PR when a coherent, buildable increment is ready.

Before coding:

1. Re-read the Android prototype plan and Android platform assessment.
2. Fetch the latest `main` and check this branch's current head. If this handoff file or any later change is on `main` but not on the feature branch, fast-forward/sync the feature branch before work; preserve any existing feature commits.
3. Check current official Android documentation for the exact target SDK/API behavior before choosing service types or background execution design.

Implementation direction:

- Use a small native Kotlin Android project. Keep this feasibility prototype separate from production modules.
- Start with capability/status UI and a developer-only fixed test package allowlist. Do not present the allowlist as the final app picker.
- The current device-prototype picker uses the owner-approved scoped launcher query in ADR-0008. Do not add `QUERY_ALL_PACKAGES`; re-check Play policy before proposing any broader visibility change.
- Test `UsageStatsManager` / `UsageEvents` for foreground observations with bounded lookback, deduplication, and explicit stale/unknown states.
- Test `SYSTEM_ALERT_WINDOW` and `TYPE_APPLICATION_OVERLAY`. Expose honest states such as requested, attached, visible, removed, failed, and unknown.
- Implement the focus state machine as pure Kotlin logic with deterministic unit tests before coupling it to Android services.
- Persist only user-selected package identifiers and minimum focus state in app-private storage. Foreground observations should be transient; do not make an app-usage timeline.
- Use a clearly labelled test-only manual qualification action to exercise the timer. Exclude it from production builds. Do not add real recitation/AI qualification to this prototype.
- Test process death, reboot, clock changes, capability revocation, force-stop, battery restrictions, delayed/missing UsageEvents, overlay attach/remove failures, screen off/on, and selected app already in foreground.
- Test at least the relevant Android 15 and Android 16 behaviors, emulators, and representative physical OEM devices before any feasibility claim.

Hard prohibitions:

- Do not use AccessibilityService as a shortcut.
- Do not require Device Owner, Profile Owner, MDM, or enterprise enrollment.
- Do not create a hidden permanent polling loop or assume an FGS can always start/run.
- Do not rely on `specialUse` as an automatic permission; treat it as a hypothesis requiring current platform and distribution-policy review.
- Do not obstruct Home, Back, Overview, system UI, permission revocation, force-stop, or uninstall.
- Do not claim that Usage Access blocks apps. It only provides usage/foreground observation.

Android prototype done criteria:

- Reproducible Gradle build instructions and successful build evidence.
- Unit tests for focus/timer invariants, including unknown/failure paths.
- A manual test matrix with OS/API, OEM/model, permissions, observation latency, overlay outcome, process/lifecycle state, and known limitations.
- Evidence artifacts contain no personal data or selected app names.
- A written go/no-go report with limitations. A successful emulator run alone is not enough for a product feasibility claim.

---

## 6. Next work — priority B: local AI evaluation prototype

**Work on:** `feat/ai-local-evaluation`  
Keep this work isolated from Android focus control. Do not let an AI output unlock selected apps.

Implementation direction:

- Build a local/offline evaluation harness before embedding a model in an app.
- Compare compact Quran ASR candidates such as Abdou Quran-ASR tiny and small only after pinning exact revisions and auditing every artifact: model weights, tokenizer/vocabulary, runtime/native binaries, conversion tools, dependencies, training/data provenance, and license.
- ASR is a passage/content baseline only. Treat pronunciation, phoneme and Tajwid assessment as separate work with separate evidence.
- Keep train, development, calibration, and final held-out test sets speaker-disjoint; separate sessions/passages where practical. Lock the final set before evaluation.
- Use natural learner recordings plus controlled coverage examples. Do not let synthetic/planted errors dominate the test set.
- Use qualified Quran reviewers for ground truth and adjudication, especially for ambiguous accepted variants, waqf and resumption.
- Pre-register challenge-set size and acceptance criteria before the final test. Report false-qualified outcomes with counts and confidence intervals. Also report false-not-qualified, uncertain, technical failure, class-level precision/recall, calibration, subgroup limitations, and sample sizes.
- Benchmark offline latency, memory, package size, thermal behavior, and battery on representative low/mid/high Android devices.
- Network-disabled inference must be demonstrated. No user data or voice-derived data may leave the device.

AI prototype done criteria:

- Reproducible local evaluation script/environment.
- Exact model/runtime/artifact manifest with checksums and license notes.
- Dataset/source/consent/label governance record without storing private audio in Git.
- Speaker/session partition manifest and locked held-out challenge set.
- Metrics report with confidence intervals and documented limitations.
- No production `QUALIFIED` output and no connection to access control.

---

## 7. GitHub-first development, CI, and delivery rules

1. Start every task by checking live GitHub branch heads, comparison with `main`, open PRs, and the latest relevant Actions runs. Do not rely on this handoff as a substitute for live state.
2. GitHub is the source of truth for routine work. Make code and documentation edits on the correct remote feature branch through GitHub. Do not create or rely on a local clone/worktree for routine coding, Gradle builds, or automated test execution.
3. If GitHub permissions, connector access, or the necessary Actions runner is unavailable, stop and explain the blocker. Do not switch to a local workstation workflow without the product owner's explicit change of process.
4. Use `feat/android-focus-prototype` for Android focus work and `feat/ai-local-evaluation` for AI evaluation. Keep the workstreams separate; never implement directly on `main`.
5. Keep commits small and traceable to requirements/Decision Register items. Open a focused PR for review when a coherent increment is ready. Do not merge without explicit product-owner instruction.
6. Let GitHub Actions provide the authoritative automated build/test evidence. For the current Android workflow, the normal push/PR job runs lint, JVM unit tests and debug APK assembly. The Compose instrumentation job is optional/manual and must be started from Actions with `run_instrumented_ui=true`; report its actual state separately.
7. When hosted instrumentation cannot run reliably, record NOT RUN/BLOCKED with the reason. Do not run ADB instrumentation locally as a substitute and do not turn missing evidence into PASS.
8. Download the APK only from the successful Actions run's Artifacts section. Match the artifact to its commit, version/build metadata and SHA-256 checksum. Current debug artifact retention is 14 days; confirm the live run.
9. This is CI plus debug-artifact delivery, not a signed production release or automatic Play deployment. Do not claim production CD until signed APK/AAB generation and release publication are implemented and approved.
10. Physical-device/OEM validation is separate from CI. The owner may install a CI-produced APK and provide an observation; record only non-identifying summaries and never upload raw device reports, audio, transcripts, package names or user diagnostics.
11. Never put secrets, API tokens, private recordings, personal data, or user diagnostics in GitHub or CI. Do not add backend, cloud inference, analytics, crash reporting, ads, or sync without an explicit product decision.
12. Do not claim tests, expert approvals, licensing permissions, policy approvals, or device results without evidence. Keep the user informed in Indonesian and explain blockers honestly.

## 8. First actions when resuming

1. Read `AGENTS.md`, `README.md`, `docs/05-technical-architecture.md`, `docs/DECISION-REGISTER.md`, and this file.
2. Verify the live GitHub branch heads, compare the relevant feature branch with `main`, inspect open PRs, and check the most recent Android CI run.
3. For Android work, use only `feat/android-focus-prototype`; for AI work, use only `feat/ai-local-evaluation`. Do not alter an unrelated branch as part of routine task setup.
4. Confirm the relevant feature branch contains the intended base and preserve all existing feature commits. Never force-push or discard unreviewed work.
5. Make the smallest coherent change on GitHub, commit it, and verify the resulting GitHub Actions run and artifact.
6. Record tests that were not executed as NOT RUN/BLOCKED. If the owner needs physical-device validation, provide the matching successful-CI APK and ask for the non-identifying outcome.
7. Create or update a focused PR and report the branch, commit, CI run, artifact, evidence gaps and limitations. Do not merge without explicit owner instruction.

**End of handoff.**

**End of handoff.**


## Product-owner decision — ADR-0001

**27 December 2026:** The product owner approved Kotlin + Jetpack Compose + Material 3 for the Android feasibility prototype. Implementation is limited to the approved UI toolkit and prototype shell. Production acceptance remains conditional on Arabic/RTL, accessibility, Compose UI test, and low-tier-device validation. ADR-0002 (Room/DataStore), ADR-0003 (DI), and ADR-0004 (AI runtime) remain unapproved; do not implement those choices without separate approval.


## 9. Current Android focus-session runtime prototype — 27 December 2026

**Branch:** `feat/android-focus-prototype`  
**Latest known implementation commit at handoff update:** `409c6b74e7ccd531817fa8f3a246298d0f3594e6` (documentation update; check the live branch head before continuing).

The product owner approved the bounded device-prototype direction in ADR-0005:
- Focus session starts only from an explicit in-app user action.
- A user-visible ongoing notification includes a Stop action.
- Swiping Quran First from Recent Apps is not a Stop Session command.
- Android active-app/system stop controls and force-stop remain respected.
- No reboot auto-start or guarantee after process death.
- Approval is for side-loaded device feasibility only. DEC-003 remains BLOCKED for public/Play distribution.

Current code added on the feature branch:
- `FocusSessionService.kt`: user-started, notification-backed foreground-service prototype declared as `specialUse` for this feasibility build only.
- Monitoring polls UsageEvents on a dedicated HandlerThread for only the validated in-session package selection from the finite supported catalog. The current catalog is WhatsApp (`com.whatsapp`) and Shopee (`com.shopee.id`).
- Selected package identifiers are used transiently in memory only; no usage timeline, persistence, logs, network upload, or server telemetry.
- Service uses `START_STICKY` only after an active session checkpoint is durably saved; system process recreation attempts to restore the same session/grant. A guarded post-unlock `BOOT_COMPLETED` receiver attempts reboot recovery when Android permits.
- `onTaskRemoved` does not stop the service.
- Runtime controls request POST_NOTIFICATIONS where required and provide in-app/notification stop actions.
- `FocusEngine` includes task-removal no-op and LIMITED handling, with unit tests.
- Automatic Blocking Overlay is implemented as a device-feasibility probe; the product owner reported successful overlay checks for both catalog targets on Samsung Galaxy A52 / Android 14. A diagnostic snapshot records the runtime state at export time and does not prove the entire prior test sequence.

Important limits:
- The prototype now includes a finite user-selectable catalog and automatic overlay for selected targets, but only WhatsApp and Shopee are currently supported and owner-tested on one physical device.
- It still does not present the Quran reading gate, qualify Quran activity, grant temporary access, or implement the focus timer.
- Active Focus session and grant checkpoints are stored through a Room repository encrypted with SQLCipher and an Android Keystore-wrapped key. DataStore stores only non-sensitive preferences and the recovery-suppression marker. Same-boot/reboot restoration keeps the same grant ID and original deadline. Force Stop/Task Manager/explicit Stop suppress and invalidate the old grant. CI and physical-device/OEM validation remain pending.
- `specialUse` is not a Play approval. Google Play use-case declaration and policy acceptance remain outstanding; see DEC-003 / ADR-0005.
- Manual Activity-owned overlay remains separate and is still removed when the Activity is destroyed. Automatic overlay remains owned by the started service.

Next validation:
1. Check the latest CI run for build, lint, unit tests and emulator UI test; report each job separately.
2. Install the resulting debug APK on the Samsung Galaxy A52 / Android 14 only after CI build succeeds.
3. Grant Usage Access and POST_NOTIFICATIONS, start the session, and verify the ongoing notification is present.
4. Open WhatsApp, then Shopee; verify the notification reports a target event without displaying package identifiers.
5. Swipe Quran First from Recent Apps; verify the notification remains and the service still detects target foreground events.
6. Stop from the notification action; verify the notification disappears and monitoring stops.
7. Separately test Android Settings > Apps > Active apps / Stop and force-stop. Do not expect or attempt auto-restart.
8. Verify battery impact, foreground event latency, and behavior after Usage Access or notification revocation.
9. Export the diagnostic JSON and verify that no selected package identifiers or usage history are included.
10. Validate the new picker on device with WhatsApp only, Shopee only, and both selected; an unselected app must not trigger an overlay.
11. Continue with permission-loss, process-death, force-stop, reboot, latency, battery, OEM, and Play-policy evidence. Do not add persistence, boot receiver, or timer until their decisions and invariants are approved.


## 10. In-app launcher catalog — ADR-0008 / updated DEC-026, 29 December 2026

The product owner approved an internal launcher catalog for the Android device-feasibility prototype after the system-mediated picker returned selected components but no readable names/icons on Samsung Galaxy A52 / Android 14. This is a scoped experiment, not production or Google Play approval.

Implementation:
- Declare only a scoped `<queries><intent>` signature for `ACTION_MAIN` + `CATEGORY_LAUNCHER`; do not declare `QUERY_ALL_PACKAGES`.
- After the user taps Tambah aplikasi, the Android platform adapter calls `PackageManager.queryIntentActivities()`, then loads label/icon from each matching `ResolveInfo`.
- Exclude Quran First, deduplicate multiple launcher activities by package, and display a searchable multi-select catalog.
- Only checked rows become selected Focus targets and enter the Focus session service.
- Keep the full catalog in memory only while the dialog is open; clear it when the dialog closes. Do not persist, log, export or transmit catalog entries, app labels, package IDs or icon bytes.
- Do not call `getInstalledApplications()` or `getInstalledPackages()`; the Compose UI does not call PackageManager directly.
- The previous `ACTION_PICK_ACTIVITY` flow and local alias prompt are no longer the active picker experience. ADR-0007 is retained as historical decision evidence; ADR-0008 governs the current prototype.

Google Play also restricts alternative methods that approximate broad app visibility. Written policy review remains required before any distribution claim. Validate the exact CI APK on Samsung Galaxy A52 / Android 14 and across the Android/OEM matrix. Test catalog coverage, labels/icons, search, multiple selections, removal, temporary-list clearing, only-selected session forwarding, and diagnostics/export/network privacy. No PR merge to `main` is authorized.


## 11. Detailed Android Focus report — schema version 2

The explicit user-triggered JSON export is saved only to a user-selected local destination. No upload or remote diagnostics is implemented. It includes app/build metadata, device model and Android API information, current Usage Access/overlay/notification permissions, selected-app count only, picker/probe/manual-overlay outcomes, current focus-service and automatic-overlay runtime states, feature-readiness checks, and a bounded process-memory event log of at most 100 entries.

The event log records generic event codes, statuses, timestamps and minimized descriptions only. It must not record app package IDs, labels, foreground package names, usage timelines or personal content. The export excludes audio, transcripts, hardware serials, IMEI and hardware fingerprints. Event log contents disappear when the process ends. The report is a point-in-time snapshot and must not be presented as an OS attestation or proof that the overall Focus system is complete.

Do not commit raw per-device JSON exports or user-linked notes to GitHub or CI. Update `docs/FOCUS-TEST-LOG.md` only with reviewed, non-identifying project-level results and CI links. The log's current states distinguish source implementation, automated test evidence, physical-device evidence and open policy gates.
