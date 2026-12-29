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

## Current implementation checkpoint

| Feature | Scope of the check | Implementation status | Validation still needed |
|---|---|---|---|
| In-app launcher catalog | Scoped ACTION_MAIN + CATEGORY_LAUNCHER query; searchable multi-select list with native labels/icons | Implemented on source branch as ADR-0008 prototype | CI, Samsung Galaxy A52 / Android 14 retest, Android/OEM matrix, and separate Google Play policy assessment |
| App identity display | Use package identity plus Android ResolveInfo label/icon; preserve selection when metadata is incomplete | Source uses local launcher metadata; no user alias entry in active picker | Verify names/icons on device; UI tests and CI pending |
| Selection management | Add, deduplicate, cancel and remove | Implemented in source | JVM unit tests in GitHub Actions; optional hosted-emulator instrumentation evidence; separate owner physical-device scenarios |
| Usage Access | Permission status and foreground probe limited to selected target package IDs | Reworked in source; UI maps result back to selected friendly label | Validate Home, Recent Apps, system Settings detours, and event freshness on device |
| Manual overlay | User-initiated show and close | Implemented for prototype | Physical-device visibility, touch and navigation tests |
| Focus service | User-started foreground service and Stop notification | Implemented for prototype | Notification, stop action, process and OEM lifecycle tests |
| Automatic overlay | Selected packages trigger gate; non-target events use a generic transition marker to dismiss the gate | Reworked in source; runtime validation pending | Selected vs unselected apps, leave-target behavior, latency, false/missed events |
| Privacy | No app identifiers or usage history in report | Implemented by report schema design | Review exported JSON and inspect data flow |
| Focus timer | Release duration and expiry | Not implemented | Separate product decision and state-machine implementation |
| Session persistence | Recovery after process death/reboot | Not implemented | ADR and recovery policy required |
| Quran reading/verification | Reading activity and qualification gate | Not implemented in Focus prototype | Separate feature and AI validation |
| Google Play distribution | Special permissions, package visibility and foreground service | Review required | Written policy/distribution assessment |

## Historical device observations

The product owner previously reported a limited overlay test on a Samsung Galaxy A52 / Android 14 using the earlier WhatsApp/Shopee target setup: overlay appearance, Recent Apps swipe and Stop from the notification were observed. Those observations are historical and must not be interpreted as validation of the new all-launcher-app picker, every target app, or every OEM.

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
| FOCUS-PICKER-01 | Launcher catalog | Opening the in-app picker returns normal launcher apps using the scoped intent query | NOT_RUN — new source pending CI/device run | Install the ADR-0008 CI APK on Galaxy A52 / Android 14 and compare the catalog against the launcher |
| FOCUS-PICKER-02 | Native app identity | Launcher app names and icons are rendered from Android ResolveInfo; package remains the target identity | NOT_RUN — new source pending CI/device run | Verify several common apps, long labels, icon masks and app aliases on the physical device |
| FOCUS-PICKER-03 | Selection handling | Search, multi-select, unselect, package deduplication and removal are safe | Unit/UI coverage added in source; CI pending | Inspect the exact Actions run and physically validate checkbox and removal behavior |
| FOCUS-PICKER-04 | Catalog privacy | Full launcher catalog exists only while picker is open and is cleared on dismissal; only checked apps enter the session | Source designed to clear transient list; CI/device review pending | Verify in code/data-flow review that no catalog identities enter diagnostics, exports, storage or network requests |
| FOCUS-PERM-01 | Usage Access | Granted/denied/revoked states are reported truthfully; foreground probe returns only the latest selected target | Reworked source; pure event-selection unit coverage added; device validation pending | Check automated evidence in GitHub Actions; owner to validate permission lifecycle, Home/Recent Apps and Settings detours on the physical device |
| FOCUS-PERM-02 | Overlay permission | Granted/denied/revoked states are reported truthfully | NOT_RUN for expanded matrix | Test permission lifecycle |
| FOCUS-PERM-03 | Notifications | Notification permission and global notification setting are reflected | NOT_RUN | Test Android 13+ and earlier OS behavior |
| FOCUS-OVERLAY-01 | Manual overlay | Explicit show and close produce truthful status | Historical limited observation | Repeat with current build |
| FOCUS-OVERLAY-02 | Automatic overlay | Selected apps trigger an overlay attempt; non-target transitions dismiss it without retaining their package IDs | Reworked source; device validation pending | Repeat with varied selected apps and verify leaving target restores interaction |
| FOCUS-SERVICE-01 | Focus service | Start, ongoing notification and Stop are observable | Historical limited observation | Repeat with current build |
| FOCUS-LIFE-01 | Lifecycle | Recent Apps, process death, force-stop and reboot have truthful behavior | Partial historical observation; recovery not implemented | Use GitHub-hosted automation where supported; record physical-device lifecycle checks separately |
| FOCUS-PRIV-01 | Report privacy | No app IDs, labels, foreground identifiers, usage history or hardware IDs | Schema designed; export review pending | Inspect a locally generated report |
| FOCUS-POLICY-01 | Distribution | Android and Play declarations are assessed | REVIEW_REQUIRED | Obtain a dedicated policy review |

## Per-cycle project record

Duplicate this section for each test cycle. Do not include personal identifiers or raw event logs.

### Test cycle — [cycle label]

- App version / source commit: [version and commit]
- Test scope: [test IDs]
- Environment class: [emulator / physical device and Android release]
- Result: [OBSERVED / FAILED / BLOCKED / IN_PROGRESS]
- Evidence: [CI run or sanitized engineering artifact]
- Follow-up: [next engineering action]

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


### Test cycle — in-app launcher catalog (ADR-0008, 29 December 2026)

- App version / source commit: 0.3.0 / pending CI commit
- Test scope: FOCUS-PICKER-01 through FOCUS-PICKER-04
- Environment class: GitHub CI plus Samsung Galaxy A52 / Android 14 physical retest pending
- Result: SOURCE IMPLEMENTED; CI and physical-device outcomes NOT_RUN at documentation time
- Evidence: ADR-0008; exact Actions evidence to be added after commit
- Follow-up: verify that Android returns friendly labels/native icons, compare launcher coverage, check multi-select and removal, confirm temporary catalog disposal, and complete the separate Play policy assessment
