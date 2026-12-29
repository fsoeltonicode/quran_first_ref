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
| System app picker | Android-mediated, one launcher app per selection | Implemented for device prototype | Validate on Samsung and other OEMs / Android versions |
| App identity display | Preserve exact picker component; allow process-local user alias and initials fallback when metadata is unavailable | Source updated: user-editable alias, neutral initials placeholder, metadata remains optional | Unit CI, optional Compose instrumentation and physical validation still required |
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
| FOCUS-PICKER-01 | System picker | User can choose one launcher app and return to Quran First | NOT_RUN for current build/device matrix | Verify OEM/API support |
| FOCUS-PICKER-02 | App identity | The exact app chosen in Android remains a target when metadata cannot be read; permit a local display alias and show neutral initials instead of an app logo | Source updated; CI validation pending | Verify alias editing, initial generation, component identity retention and no alias data in diagnostics on a physical device |
| FOCUS-PICKER-03 | Selection handling | Duplicate, cancellation and removal are safe | Source implemented; automated coverage pending | Check JVM evidence in GitHub Actions; use the optional hosted-emulator job for instrumentation and record physical-device scenarios separately |
| FOCUS-PICKER-04 | LauncherApps metadata probe | After explicit selection, one `getActivityList(null, currentUser)` call finds only the exact component and returns readable label/icon metadata; temporary list is discarded | NOT_RUN | Install the new CI APK on Galaxy A52 / Android 14, reselect the test apps, inspect the sanitized local diagnostic summary, and record the actual result |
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

This checklist covers the unrestricted user-mediated launcher picker: any app offered by Android can be added one at a time. It is a test plan, not evidence that any case has passed.

- **Unit tests:** cover empty-selection rejection, arbitrary package/component identities, duplicate/cancel/remove behavior, metadata null/exception/mismatch fallback, permission gates, and forwarding only the selected package set to the session gateway.
- **Focus-controller test:** prove that an app not selected for the session does not request an overlay.
- **Compose instrumentation:** verify selected-app rendering, partial-metadata warning, disabled-action blocker text and eligibility gates. This job is optional/manual in the current GitHub Actions workflow; record its actual run and result.
- **Physical-device matrix:** on Samsung Galaxy A52 / Android 14 and representative OEM/API devices, select varied user-chosen launcher apps (including activity aliases and unusual icons); verify only selected packages trigger the overlay. Treat all scenarios as pending until recorded.
- **Permission lifecycle:** repeat at least one single-selection case after revoking and restoring a required permission.
- **Privacy checks:** verify the one-shot launcher-list result is used only for exact selected-component matching and discarded immediately; no inventory is retained or presented, no `QUERY_ALL_PACKAGES` or manifest `<queries>` is added, and no selected package IDs/names enter diagnostics or CI artifacts.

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
