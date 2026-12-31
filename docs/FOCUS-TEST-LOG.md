# Android Focus — Project Test Log

**Purpose:** Record project-level progress for the Android Focus feasibility prototype.
**Scope:** Non-identifying test matrix only. This file is not a repository for individual-device diagnostic exports.

## Evidence and privacy rules

- Do not paste exported JSON reports, package names, app labels, foreground-app names, usage timelines, personal notes, account information, device serials, IMEI values or hardware identifiers into this file.
- Keep each detailed JSON report on the test device or in an approved private support channel. The report is for local review and troubleshooting.
- CI links may be referenced here. Record device-matrix outcomes only as a reviewed, non-identifying summary.
- GitHub-hosted CI is the required routine gate for lint, JVM unit tests and APK assembly. Automated instrumentation is not part of the normal push/PR gate yet; it is an optional GitHub-hosted emulator job.
- The GitHub-hosted emulator job is manual/optional because hosted software emulation has been unstable; record its result separately from physical-device observations.
- A passing unit/UI test does not prove behavior on physical devices, OEM compatibility, or Google Play approval.
- Use these statuses: NOT_RUN, IN_PROGRESS, OBSERVED, FAILED, BLOCKED, NOT_IMPLEMENTED, REVIEW_REQUIRED.

## Final prototype validation snapshot — 31 December 2026

**Final prototype:** v0.3.2 / versionCode 14  
**Implementation commit:** `4949cc483cacf29fbe7bb1d8db850def10663ba8`  
**Documentation closeout:** [Android Focus Prototype Results](ANDROID-FOCUS-PROTOTYPE-RESULTS.md) and [device test closeout](ANDROID-FOCUS-DEVICE-TEST-REPORT.md)  
**CI:** [GitHub Actions #412 — SUCCESS](https://github.com/fsoeltonicode/quran_first/actions/runs/52941213602)  
**Artifact:** [quran-first-debug-412](https://github.com/fsoeltonicode/quran_first/actions/runs/52941213602/artifacts/18319014254)

### Current outcome

- Product owner accepts v0.3.2 / versionCode 14 as the final Android Focus prototype.
- Reference device reported: Samsung Galaxy A52 (SM-A525F), Android 14 / API 34.
- Usage Access and Display over other apps were granted; two selected target apps were used.
- Product owner confirms Instagram and TikTok each displayed the overlay while Focus was active and the overlay was removed after leaving the target.
- Product owner reports same-session recovery and post-reboot recovery worked during hands-on testing.
- Normal Stop was recorded as STOPPED and the active checkpoint was cleared.
- The sanitized JSON export records five ATTACHED / DRAW_CONFIRMED / NOT_ATTACHED cycles. Its `foregroundProbeOutcome` and `pickerOutcome` fields remain `NOT_TESTED`; target identities are intentionally absent. The export therefore does not independently prove which two apps were exercised.
- Recovery success is an owner-reported device observation, not a result independently inferable from the JSON export.
- CI #412 passed architecture/privacy gates, lint, JVM unit tests, debug APK build, checksum/metadata and artifact upload. Optional Compose instrumentation was skipped and is not counted as a pass.

### Decision

**Prototype exit: ACCEPTED.** The branch provides evidence that the core Focus approach can be implemented and operated on the reference device. Reuse its reviewed architecture findings and constraints for production design; do not copy its source tree wholesale into `main`.

Still open before production distribution: wider Android/OEM matrix, service/notification and battery-policy validation, timer-specific edge cases, privacy/security review, and written Google Play policy assessment. Overlay remains best-effort, not OS-level app suspension or an unbypassable lock.

## Historical implementation checkpoint — superseded by final v0.3.2 snapshot above

| Feature | Scope of the check | Implementation status | Validation still needed |
|---|---|---|---|
| In-app launcher catalog | Scoped ACTION_MAIN + CATEGORY_LAUNCHER query; searchable multi-select list with native labels/icons | Implemented; coordinator catalog-order regression test PASS in GitHub Actions #103 | Samsung Galaxy A52 / Android 14 retest, Android/OEM matrix, and separate Google Play policy assessment |
| App identity display | Use package identity plus Android ResolveInfo label/icon; preserve selection when metadata is incomplete | Source uses local launcher metadata; debug APK built in CI #103; Compose instrumentation was skipped | Verify names/icons on device; optional Compose UI test and physical-device checks remain |
| Selection management | Add, deduplicate, cancel and remove | Implemented; JVM unit tests PASS in GitHub Actions #103 | Optional hosted-emulator instrumentation and separate owner physical-device scenarios |
| Usage Access | Permission status and foreground probe limited to selected target package IDs | Source build and JVM suite PASS in #103; UsageEvents query/cursor failures transition runtime to LIMITED | Validate Home, Recent Apps, system Settings detours, permission revocation and event freshness on device |
| Manual overlay | User-initiated show and close | Source build/lint passed in #103; no manual overlay device validation in this cycle | Physical-device visibility, touch and navigation tests |
| Focus service | User-started foreground service and Stop notification | Service build and JVM regression tests PASS in #103; LIMITED/cleanup state synchronized; unconfirmed overlay cleanup retains the foreground notification | Verify notification/Stop retry behavior, process and OEM lifecycle tests on devices |
| Automatic overlay | Selected packages trigger gate; non-target events use a generic transition marker to dismiss the gate | Controller/service source build and JVM regression tests PASS in #103; physical runtime NOT_RUN | Selected vs unselected apps, leave-target behavior, latency, false/missed events and overlay visibility on devices |
| Foreground recovery | Reconstruct current foreground state after process recreation without issuing a new grant | Explicit TARGET_FOREGROUND / NON_TARGET_FOREGROUND / UNKNOWN classifier; null, empty, incomplete, out-of-order and failed UsageEvents reads fail closed. JVM regression cases added, including a target transition older than a normal polling lookback. | Current-commit CI execution plus physical process-death/reboot, foreground-target and non-target scenarios remain required |
| Privacy | No app identifiers or usage history in report | Report schema excludes app identities by design; CI does not validate device traffic/data flows | Review exported JSON and inspect data flow on device |
| Focus timer | Configure 5/10/15/30-minute access duration (default 15), guarded start, monotonic countdown, expiry and interruption | Controller persists the original grant ID and deadline before publishing ACTIVE; recovery rejects non-positive or over-duration monotonic deadlines; `restoreActive()` independently rejects negative time and remaining time beyond the configured grant. Same-boot/reboot, overflow and timer-restore regression tests added; CI execution tracked on the current branch commit. | Physical countdown, process-death service restart, reboot receiver, Force Stop, Task Manager Stop, expiry/overlay and OEM validation remain NOT_RUN. Quran flow is absent; access start is exercised only by a debug-only simulation. |
| Session persistence | Recovery after process death/reboot and explicit user-stop suppression | Room repository is connected to the Focus controller and service; transactional checkpoint writes retain only the active session and selected package IDs. `START_STICKY` restores the same grant after ordinary process death; `BOOT_COMPLETED` attempts same-grant reboot recovery; `ApplicationExitInfo.REASON_USER_REQUESTED` and DataStore suppression prevent Force Stop/Task Manager recovery. Unit tests cover same-boot, reboot, expiry, explicit Stop, interrupted/capability-loss state and user-stop admission; SQLCipher Room instrumentation test added. | Latest CI not yet confirmed. Physical Android process-death/reboot/Force Stop/Task Manager, notification Stop, clock rollback, encrypted DB/WAL/key-loss, OEM and boot FGS-start behavior remain NOT_RUN. |
| Quran reading/verification | Reading activity and qualification gate | Not implemented in Focus prototype | Separate feature and AI validation |
| Google Play distribution | Special permissions, package visibility and foreground service | Review required | Written policy/distribution assessment |

## Historical device observations

The product owner previously reported a limited overlay test on a Samsung Galaxy A52 / Android 14 using the earlier WhatsApp/Shopee target setup: overlay appearance, Recent Apps swipe and Stop from the notification were observed. Those observations are historical and must not be interpreted as validation of the new all-launcher-app picker, every target app, or every OEM.

### Current owner-reported device validation — 30 December 2026

- Device class: Samsung Galaxy A52 / Android 14.
- The product owner reports that these four Focus scenarios work as expected: a selected target opens and the overlay appears; closing the target removes the overlay; reopening the target shows the overlay again; moving between selected target apps continues to gate correctly.
- The sanitized local diagnostic export confirms the app build identity (0.3.0 / code 12 at that earlier test), three selected apps, Usage Access and overlay permission granted, notifications enabled, a foreground event found, manual overlay removal, and a running Focus service. It does not contain selected/foreground package identities.
- The diagnostic snapshot reported NOT_ATTACHED at export time. The product owner clarified that this is expected when the target app is closed; it is not treated as an overlay defect.
- This owner-reported validation applies to the described Samsung device/scenarios only. It does not establish every target app, OEM, Android version, Google Play approval, or timer behavior.
- The new timer persistence/recovery code was not present in that historical diagnostic report. Physical-device timer and lifecycle recovery testing remain pending.
## GitHub Actions test execution and APK artifact

All routine Android source validation, automated tests, builds, and APK assembly are executed by GitHub Actions. Do not use workstation Gradle/ADB commands as a substitute for the repository CI result.

Current workflow behavior:

- The Android CI workflow currently exists on `feat/android-focus-prototype`; pushes to that branch run the automatic GitHub-hosted job `Build, lint, unit tests, APK`. Its YAML also declares `main` push and `main` pull-request triggers, but do not assume those checks are active until the workflow file is present on the relevant base/ref and a real Actions run is visible. The documentation-only sync PR does not copy the workflow YAML into `main`.
- That job runs `clean lintDebug testDebugUnitTest assembleDebug` and uploads `quran-first-debug-<run_number>`, containing the debug APK, SHA-256 checksum, and build metadata. Artifact retention is 14 days.
- Compose instrumentation tests are currently a separate optional/manual GitHub-hosted emulator job. Start **Actions → Android CI → Run workflow** and set `run_instrumented_ui=true` to execute it. Check and record the actual run; the regular push/PR workflow does not execute this job.
- If hosted instrumentation is unstable or unavailable, record NOT_RUN/BLOCKED and the reason. Do not move automated test execution to a local workstation or report missing evidence as PASS.
- Physical-device/OEM validation is separate from CI. The product owner may install the APK produced by a successful run and report a device observation. Record the artifact/commit and only a reviewed, non-identifying result.
- Never upload raw diagnostic JSON, package IDs, app labels, foreground observations, audio, transcripts, personal data, or device identifiers to the repository or CI artifacts.

To locate the APK, open the successful **Android CI** run in GitHub Actions and download its artifact from **Artifacts**. Verify `build-info.txt` and `quran-first-debug.apk.sha256` before distributing or recording the build.

## Test case matrix

| Test ID | Feature | Expected behavior | Current result | Next step |
|---|---|---|---|---|
| FOCUS-PICKER-01 | Launcher catalog | Opening the in-app picker returns normal launcher apps using the scoped intent query | Coordinator catalog-order regression coverage PASS in Actions #103; actual Android catalog coverage NOT_RUN | Install artifact #103 on Galaxy A52 / Android 14 and compare the catalog against the launcher |
| FOCUS-PICKER-02 | Native app identity | Launcher app names and icons are rendered from Android ResolveInfo; package remains the target identity | Build/lint PASS in Actions #103; Compose instrumentation skipped; physical identity rendering NOT_RUN | Verify several common apps, long labels, icon masks and app aliases on the physical device |
| FOCUS-PICKER-03 | Selection handling | Search, multi-select, unselect, package deduplication and removal are safe | JVM unit suite PASS in Actions #103; Compose instrumentation skipped | Physically validate checkbox, search, multi-select and removal behavior |
| FOCUS-PICKER-04 | Catalog privacy | Full launcher catalog exists only while picker is open and is cleared on dismissal; only checked apps enter the session | Source/JVM coordinator tests PASS in Actions #103; full privacy/data-flow and device review NOT_RUN | Verify no catalog identities enter diagnostics, exports, storage or network requests |
| FOCUS-PERM-01 | Usage Access | Granted/denied/revoked states are reported truthfully; foreground probe returns only the latest selected target | Source build and JVM tests PASS in Actions #103; permission lifecycle/device validation NOT_RUN | Validate permission lifecycle, Home/Recent Apps and Settings detours on a physical device |
| FOCUS-PERM-02 | Overlay permission | Granted/denied/revoked states are reported truthfully | NOT_RUN for expanded matrix | Test permission lifecycle |
| FOCUS-PERM-03 | Notifications | Notification permission and global notification setting are reflected | NOT_RUN | Test Android 13+ and earlier OS behavior |
| FOCUS-OVERLAY-01 | Manual overlay | Explicit show and close produce truthful status | Current source build PASS in Actions #103; current-build physical observation NOT_RUN | Repeat with current artifact on a physical device |
| FOCUS-OVERLAY-02 | Automatic overlay | Selected apps trigger an overlay attempt; non-target transitions dismiss it without retaining their package IDs | Source build/JVM tests PASS in Actions #103; physical overlay behavior NOT_RUN | Repeat with varied selected apps and verify leaving target restores interaction |
| FOCUS-SERVICE-01 | Focus service | Start, ongoing notification and Stop are observable | Source build/JVM regression tests PASS in Actions #103; current-build device behavior NOT_RUN | Repeat Start, ongoing notification, Stop and cleanup-retry flow on a physical device |
| FOCUS-LIFE-01 | Lifecycle | Recent Apps, process death, Force Stop, Task Manager Stop and reboot have truthful behavior | JVM recovery-policy tests added; Android instrumentation and physical lifecycle scenarios NOT_RUN pending CI/device | Verify Recent Apps does not issue Stop; ordinary process death/reboot restore the same grant; Force Stop/Task Manager/notification Stop suppress old-grant recovery. |
| FOCUS-PRIV-01 | Report privacy | No app IDs, labels, foreground identifiers, usage history or hardware IDs | Schema designed; export review pending | Inspect a locally generated report |
| FOCUS-POLICY-01 | Distribution | Android and Play declarations are assessed | REVIEW_REQUIRED | Obtain a dedicated policy review |

### Focus timer test cases — implementation cycle 30 December 2026

| Test ID | Feature | Expected behavior | Current result | Next step |
|---|---|---|---|---|
| FOCUS-TIMER-01 | Duration configuration | Only 5, 10, 15 and 30 minutes are accepted; default is 15; setting changes only while stopped | JVM state-store tests PASS in Actions #148 | Confirm selection and default in Samsung A52 UI |
| FOCUS-TIMER-02 | Timer start guard | Timer starts only when the Focus service is RUNNING, controller is FOCUSING, overlay is confirmed NOT_ATTACHED, and required capabilities are available | Controller tests PASS in Actions #148; service rechecks Usage Access and overlay permission | Validate the release sequence on a physical device |
| FOCUS-TIMER-03 | Monotonic countdown | Deadline uses elapsed realtime; elapsed time continues while target apps are not actively used; late polling does not extend access | Pure domain timer tests PASS in Actions #148 | Check visible countdown against a physical stopwatch and background elapsed time |
| FOCUS-TIMER-04 | Expiry | At expiry, gate is requested over a target already foregrounded or on the next target foreground event | Focus Engine/controller tests PASS in Actions #148 | Test expiry with target open and with no target open |
| FOCUS-TIMER-05 | Interruption | LIMITED runtime interrupts the timer; no fresh duration is granted automatically | Domain/controller tests PASS in Actions #148 | Validate service interruption and process/permission-loss behavior on device |
| FOCUS-TIMER-06 | Debug simulation boundary | Simulation exists only in debug; it does not represent Quran verification or change Quran progress | Source quality gate PASS in Actions #148 | Confirm the UI entry exists in debug APK only; no release variant was built in this run |

Automated evidence: [Android CI run #148](https://github.com/fsoeltonicode/quran_first/actions/runs/52789588243), source SHA 93556cd8bac5d1964af72514a59c5655e502947c. The normal job passed architecture/privacy quality checks, committed whitespace check, clean lintDebug testDebugUnitTest assembleDebug, APK metadata and upload. Optional Compose instrumentation was SKIPPED. Physical timer/OEM validation has NOT_RUN.
## Per-cycle project record

Duplicate this section for each test cycle. Do not include personal identifiers or raw event logs.

### Test cycle — [cycle label]

- App version / source commit: [version and commit]
- Test scope: [test IDs]
- Environment class: [emulator / physical device and Android release]
- Result: [OBSERVED / FAILED / BLOCKED / IN_PROGRESS]
- Evidence: [CI run or sanitized engineering artifact]
- Follow-up: [next engineering action]

### Test cycle — Android Focus timer implementation (30 December 2026)

- App version / source commit: 0.3.1 / 93556cd8bac5d1964af72514a59c5655e502947c
- Test scope: DEC-005, FOCUS-TIMER-01 through FOCUS-TIMER-06, architecture/privacy quality gate
- Environment class: GitHub-hosted Android build / JVM unit tests; physical-device timer test pending
- Result: automated quality gate, whitespace, lint, JVM unit tests, debug APK assembly and artifact upload PASS in Actions #148; optional Compose instrumentation SKIPPED
- Evidence: [Actions run #148](https://github.com/fsoeltonicode/quran_first/actions/runs/52789588243), artifact [quran-first-debug-148](https://github.com/fsoeltonicode/quran_first/actions/runs/52789588243/artifacts/18256789747)
- APK SHA-256: b5c8fe7326a05e191354988f730855a73838cdc0c51eeb6847a26f422650e80b
- Follow-up: install debug APK 0.3.1 on Samsung Galaxy A52 and test duration selection, 5-minute simulated access, countdown, target foreground at expiry, next-target expiry, interruption and no-resume behavior. Do not treat the debug simulation as a Quran qualification result.
## Exit decision

The Focus feasibility stage is complete only when the agreed technical, privacy and distribution gates have sufficient evidence across the approved Android/OEM matrix. Choose one documented outcome:

- **PROCEED:** required technical, privacy and distribution gates have passed with evidence.
- **REVISE:** approach may work after defined changes and another test cycle.
- **STOP:** the approach cannot meet reliability, privacy, user-control or distribution constraints.

No single emulator or physical-device result establishes production readiness.

## Supported-app picker validation checklist

This checklist covers the internal launcher catalog approved in ADR-0008. It is a test plan, not evidence that device or distribution gates have passed.

- **Unit tests:** cover catalog loading/clearing, package deduplication, checkbox multi-selection/removal, diagnostic redaction, permission gates, and forwarding only checked package entries to the session gateway.
- **Focus-controller test:** prove that an app not selected for the session does not request an overlay.
- **Compose instrumentation:** verify the in-app catalog, search field, native name/icon display, selection controls, dismissal, selected-list rendering and eligibility gates. This job is optional/manual in the current GitHub Actions workflow; record its actual run and result.
- **Physical-device matrix:** on Samsung Galaxy A52 / Android 14 and representative OEM/API devices, compare launcher catalog coverage, labels/icons, search, multiple launchers per package and selection/removal; verify only checked packages trigger the overlay. Treat all scenarios as pending until recorded.
- **Permission lifecycle:** repeat at least one single-selection case after revoking and restoring a required permission.
- **Privacy checks:** verify the launcher catalog is loaded only after explicit user action, retained only while the picker is open, discarded on dismissal, and absent from storage, diagnostics, exports, CI artifacts and network traffic. Confirm no `QUERY_ALL_PACKAGES` permission or installed-packages/applications API is used.

A passing unit or Compose CI run does not replace the physical-device selection matrix or the independent Google Play policy review. Record results in the test matrix/per-cycle record above, and keep package identifiers and raw diagnostics off GitHub.


### Test cycle — local display alias and initials fallback (29 December 2026)

- App version / source commit: pending next Android CI build
- Test scope: FOCUS-PICKER-02, local alias editing and initials placeholder
- Environment class: Samsung Galaxy A52 / Android 14; original metadata failure report received
- Result: implementation updated; CI and physical-device retest NOT_RUN at documentation time
- Evidence: sanitized local report from version 0.2.8 / commit `688fe33c97716a1879211ad7035bd6cdf3823b44`
- Follow-up: verify user-entered display alias and generated initials in the next CI APK; retain all identifiers and aliases locally only


### Test cycle — one-shot LauncherApps metadata probe (29 December 2026)

- App version / source commit: 0.2.9 / pending CI commit
- Test scope: FOCUS-PICKER-04
- Environment class: Samsung Galaxy A52 / Android 14
- Result: NOT_RUN — requires owner installation and physical-device retest
- Evidence: upcoming Android CI build; sanitized local diagnostic report only
- Follow-up: reselect one common app and one app that previously returned no label/icon; inspect `L_ALL_LIST`, `L_ALL_COUNT`, `L_ALL_MATCH`, selected activity label, icon and encoding outcomes. Do not share raw app identifiers or names.


### Test cycle — in-app launcher catalog (ADR-0008, 30 December 2026)

- App version / source commit: 0.2.9 / `5dd60a7eb6c9567614c7a8917aafb271657e0076` (version code 11; debug build)
- Test scope: FOCUS-PICKER-01 through FOCUS-PICKER-04
- Environment class: GitHub-hosted runner (Ubuntu 26.04, JDK 17, Gradle 9.6, Android SDK 36); Samsung Galaxy A52 / Android 14 physical retest pending
- Result: `lintDebug`, `testDebugUnitTest` and `assembleDebug` PASS in Actions #103; optional Compose instrumentation SKIPPED; physical-device validation NOT_RUN.
- Evidence: [Actions run #103](https://github.com/fsoeltonicode/quran_first/actions/runs/52756933623); [artifact quran-first-debug-103](https://github.com/fsoeltonicode/quran_first/actions/runs/52756933623/artifacts/18243611872).
- Follow-up: verify Android-provided labels/icons and launcher coverage, check multi-select/removal, confirm transient catalog disposal on device, and complete the separate Google Play policy assessment.


### Test cycle — runtime state consistency and cleanup retry (30 December 2026)

- App version / source commit: 0.2.9 / `5dd60a7eb6c9567614c7a8917aafb271657e0076` (version code 11; debug build)
- Test scope: catalog ordering, controller-to-store LIMITED publication, overlay/UsageEvents failure transitions, Stop cleanup retry, unresolved-overlay start guard.
- Environment class: GitHub-hosted Actions runner; no physical device attached to this cycle.
- Result: `clean lintDebug testDebugUnitTest assembleDebug` PASS in Actions #103; `:app:testDebugUnitTest` succeeded; optional Compose instrumentation SKIPPED; physical service/overlay validation NOT_RUN.
- Evidence: [Actions run #103](https://github.com/fsoeltonicode/quran_first/actions/runs/52756933623); [debug artifact and checksum](https://github.com/fsoeltonicode/quran_first/actions/runs/52756933623/artifacts/18243611872).
- Follow-up: validate overlay visibility/touch/navigation, notification Stop retry, permission revocation and service lifecycle on representative physical devices; retain ADR-0005's no automatic process/reboot recovery boundary.


### Test cycle — Architecture Cleanup & Quality Gate (30 December 2026)

- App version / source commit: 0.3.0 / `d2d457b12eabd15f754edc9c5bed018b9f3cfe2a` (version code 12; debug build).
- Test scope: architecture/privacy static gate, committed whitespace gate, lint, full JVM unit-test task, debug APK assembly and artifact metadata/checksum.
- Environment class: GitHub-hosted Actions runner; no physical device used.
- Result: architecture/privacy gate PASS; whitespace check PASS; `lintDebug`, `testDebugUnitTest` and `assembleDebug` PASS in Actions #108. The APK checksum matched the uploaded APK bytes.
- Instrumentation: optional Compose instrumentation job SKIPPED by the push workflow; no emulator instrumentation result is claimed.
- Physical-device/OEM validation: NOT_RUN.
- Evidence: [Actions run #108](https://github.com/fsoeltonicode/quran_first/actions/runs/52766406859); [artifact quran-first-debug-108](https://github.com/fsoeltonicode/quran_first/actions/runs/52766406859/artifacts/18247536816).
- APK SHA-256: `5eee10f2a198f3be42bfffe09bd11c6017ec0e2f94e90f87ebcc4eacb07e3934`.
- Follow-up: run the manual Compose emulator job and resume physical-device/OEM validation when devices are available. Google Play policy gates remain open.
