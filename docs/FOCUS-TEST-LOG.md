# Android Focus — Project Test Log

**Purpose:** Record project-level progress for the Android Focus feasibility prototype.  
**Scope:** Non-identifying test matrix only. This file is not a repository for individual-device diagnostic exports.

## Evidence and privacy rules

- Do not paste exported JSON reports, package names, app labels, foreground-app names, usage timelines, personal notes, account information, device serials, IMEI values or hardware identifiers into this file.
- Keep each detailed JSON report on the test device or in an approved private support channel. The report is for local review and troubleshooting.
- CI links may be referenced here. Record device-matrix outcomes only as a reviewed, non-identifying summary.
- GitHub-hosted CI is the routine gate for compile, lint, JVM unit tests and APK assembly. Instrumentation tests requiring ADB run on a developer's local emulator/device by default.
- The GitHub-hosted emulator job is manual/optional because hosted software emulation and ADB availability have been unstable; its result must not be conflated with local ADB or physical-device results.
- A passing unit/UI test does not prove behavior on physical devices, OEM compatibility, or Google Play approval.
- Use these statuses: NOT_RUN, IN_PROGRESS, OBSERVED, FAILED, BLOCKED, NOT_IMPLEMENTED, REVIEW_REQUIRED.

## Current implementation checkpoint

| Feature | Scope of the check | Implementation status | Validation still needed |
|---|---|---|---|
| System app picker | Android-mediated, one launcher app per selection | Implemented for device prototype | Validate on Samsung and other OEMs / Android versions |
| App identity display | Resolve label + icon through LauncherApps for the exact selected package; retain icon data with the in-memory choice | Reworked in source; unit/UI rendering coverage in progress | Verify varied third-party apps through local ADB on Samsung / OEM devices |
| Selection management | Add, deduplicate, cancel and remove | Implemented in source | JVM unit tests, local ADB instrumentation and real-device scenarios |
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

## Test execution commands

From the repository root on a workstation with Android SDK / platform-tools installed:

```powershell
adb devices
.\gradlew.bat testDebugUnitTest
.\gradlew.bat connectedDebugAndroidTest
```

For macOS/Linux, use `./gradlew` instead of `.\gradlew.bat`. Connect the Samsung device with USB debugging enabled or boot a local emulator first. Do not run instrumentation tests when `adb devices` reports no online device.

The normal GitHub push workflow runs `lintDebug`, `testDebugUnitTest`, and `assembleDebug`. The hosted Android emulator job is retained as a manual-only diagnostic.

## Test case matrix

| Test ID | Feature | Expected behavior | Current result | Next step |
|---|---|---|---|---|
| FOCUS-PICKER-01 | System picker | User can choose one launcher app and return to Quran First | NOT_RUN for current build/device matrix | Verify OEM/API support |
| FOCUS-PICKER-02 | App identity | Any selected launcher app shows its real icon, friendly name and package below | Code updated; rendering tests run in normal CI; selected-package metadata and real app icons still require device test | Connect Samsung A52 with ADB; choose varied launcher apps and inspect every icon/name |
| FOCUS-PICKER-03 | Selection handling | Duplicate, cancellation and removal are safe | Source implemented; automated coverage pending | Run JVM + local ADB instrumentation and device scenarios |
| FOCUS-PERM-01 | Usage Access | Granted/denied/revoked states are reported truthfully; foreground probe returns only the latest selected target | Reworked source; pure event-selection unit coverage added; device validation pending | Test permission lifecycle, Home/Recent Apps and Settings detours via local ADB / Samsung |
| FOCUS-PERM-02 | Overlay permission | Granted/denied/revoked states are reported truthfully | NOT_RUN for expanded matrix | Test permission lifecycle |
| FOCUS-PERM-03 | Notifications | Notification permission and global notification setting are reflected | NOT_RUN | Test Android 13+ and earlier OS behavior |
| FOCUS-OVERLAY-01 | Manual overlay | Explicit show and close produce truthful status | Historical limited observation | Repeat with current build |
| FOCUS-OVERLAY-02 | Automatic overlay | Selected apps trigger an overlay attempt; non-target transitions dismiss it without retaining their package IDs | Reworked source; device validation pending | Repeat with varied selected apps and verify leaving target restores interaction |
| FOCUS-SERVICE-01 | Focus service | Start, ongoing notification and Stop are observable | Historical limited observation | Repeat with current build |
| FOCUS-LIFE-01 | Lifecycle | Recent Apps, process death, force-stop and reboot have truthful behavior | Partial historical observation; recovery not implemented | Run remaining lifecycle tests |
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
