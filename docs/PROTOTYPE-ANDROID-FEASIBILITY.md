# Android First Feasibility Prototype Plan

**Status:** Prototype specification — not an approved production implementation  
**Owner:** Product / Android engineering  
**Scope:** Ordinary adult-owned Android devices only  
**Privacy classification:** Local-only test; no user audio or app-usage data leaves the test device

## 1. Objective

Prove or disprove the technical and distribution feasibility of Quran First's best-effort Blocking Overlay before full product implementation. This prototype is intentionally separate from Quran content and AI verification. It must not require real recitation, cloud services, accounts or analytics. A launcher catalog may be queried locally only while the user explicitly opens the target picker; the full result must never be persisted, logged, exported or transmitted.

The prototype is not an unbypassable device lock. Android Home, Back, Overview, permission revocation, force-stop, uninstall, system UI, and other OS controls remain available.

## 2. Questions to answer

1. Can a scoped ACTION_MAIN + CATEGORY_LAUNCHER package-visibility query populate an in-app target picker with reliable labels/icons while limiting results to transient on-device selection?
2. Can UsageStatsManager provide sufficiently timely foreground observations on tested Android versions and OEMs?
3. Can TYPE_APPLICATION_OVERLAY provide a visible, touch-consuming barrier without interfering with protected system controls?
4. Can the app maintain truthful state through process death, reboot, battery restrictions, permission revocation, and Android background-start restrictions?
5. Is there a compliant foreground execution model for continuous or periodic observation, including any specialUse foreground-service declaration and Play review?
6. Can users complete setup with clear, revocable, non-coercive permission flows?

## 3. Non-negotiable privacy and safety constraints

- The only approved launcher-catalog read is the scoped query in ADR-0008 after an explicit user action. Keep the result in memory only while the picker is open; never persist, export, log, or transmit the full catalog.
- Persist only app package identifiers the user explicitly selected, and keep this list in app-private local storage.
- Foreground observations are transient processing state. Do not create or retain app-by-app usage histories.
- Do not inspect the content or screen of covered third-party apps.
- Do not use AccessibilityService as a shortcut for missing enforcement capability.
- Do not request Device Owner, Profile Owner, MDM, enterprise enrollment, or administrator privileges.
- Do not prevent or obstruct Android navigation, permission revocation, force-stop, or uninstall.
- No remote telemetry, crash SDK, analytics, advertising SDK, or device identifier.
- Do not log selected package names or exact launch timelines. Diagnostics use aggregate counts, timing buckets, OS/API/OEM and result codes only.
- All test outcomes and logs stay on the device unless a tester explicitly exports a minimized, reviewed report with no package names or personal content.

## 4. Prototype architecture

Use a small native Android/Kotlin application. Avoid introducing cross-platform frameworks, backend services, accounts, or unnecessary abstractions into this feasibility experiment.

Suggested components:

| Component | Responsibility |
|---|---|
| CapabilityRepository | Re-check Usage Access and overlay app-op status when required. |
| AppSelectionRepository | Enumerate only packages discoverable through approved targeted queries or other reviewed user-mediated mechanisms. Persist only selected packages. |
| ForegroundObservationSource | Read UsageEvents using a short bounded lookback and return an ephemeral observation, stale/unknown, or unavailable. |
| OverlayHost | Attach/remove a TYPE_APPLICATION_OVERLAY; report requested, attached, visible, removed, failed, or unknown based on observable app-level signals. |
| FocusStateMachine | Pure Kotlin state machine; no direct Android APIs. |
| FocusSessionStore | Store user selection, state, idempotent operation IDs, and access deadline in app-private storage. |
| PrototypeQualificationPort | Test-only manual qualification signal. Clearly labelled and excluded from production builds. |

No component can attest that every interaction with a target app is available. The app must describe overlay state as an application-level observation, not OS-enforced lock/unlock status.

## 5. Permission and package-visibility experiments

### 5.1 Usage Access

- Declare PACKAGE_USAGE_STATS only in the experimental build.
- Explain that Quran First reads foreground-app event information solely to decide whether an overlay attempt is needed.
- Send the user to the appropriate system Settings destination only after an explicit in-app action.
- Re-check the app-op on every relevant resume and before each observation cycle.
- Treat empty/null/stale event data as UNKNOWN, not proof that no selected app is foreground.
- Verify behavior when access is granted, denied, revoked during use, and restored.

### 5.2 Display over other apps

- Request SYSTEM_ALERT_WINDOW only after a clear explanation and explicit action.
- Check current permission/app-op before every attach attempt.
- Use TYPE_APPLICATION_OVERLAY; consume touch only inside the app overlay's intended blocking area.
- Do not rely on touch pass-through, FLAG_NOT_TOUCHABLE, or any technique to circumvent Android's untrusted-touch protections.
- Treat requested, attached, visible, hidden, removed, failed, and unknown as distinct statuses.
- Keep OS navigation and protected system UI reachable.

### 5.3 App selection

The active experiment is the **internal launcher catalog** approved in ADR-0008 / DEC-026.

1. When the user explicitly taps Tambah aplikasi, the Android platform adapter queries PackageManager.queryIntentActivities() with an ACTION_MAIN + CATEGORY_LAUNCHER intent.
2. The manifest declares only the matching `<queries><intent>` signature. No QUERY_ALL_PACKAGES permission is requested.
3. For each matching ResolveInfo, read the activity/application label and launcher icon from Android. Exclude Quran First itself and deduplicate multiple launcher activities by package identifier.
4. Display a searchable, multi-select list inside Quran First. Only checked rows become selected Focus targets; unchecking or removing an item removes it from the selected set.
5. Keep the full catalog only in process memory while the dialog is open. Clear it when the user closes the dialog. The selected set is also transient in the current prototype. Pass only checked apps to the Focus service.
6. Do not call getInstalledApplications() or getInstalledPackages(). The presentation layer must not call PackageManager directly.
7. Do not include package identifiers, labels, launcher icons or the catalog in diagnostics, exports, CI artifacts or network requests.

Important limitations and policy gates:
- ACTION_MAIN + CATEGORY_LAUNCHER returns apps with normal launcher entries; it does not promise every installed package or hidden/background component.
- Device/OEM policy, work profiles, private spaces, disabled apps and launcher metadata may affect the returned rows.
- A scoped intent query is narrower in Android API terms than QUERY_ALL_PACKAGES, but a result covering most launcher apps can approximate broad app visibility. Google Play restricts alternative methods that approximate broad visibility as well. ADR-0008 approval is for device-feasibility testing, not Play distribution. Obtain a written policy review before any release.
- If Android supplies no usable label or icon for a particular row, show a neutral fallback and preserve target identity; do not ask users to maintain app-name aliases as the metadata-retrieval solution.

Validation must include:
- Confirm the internal catalog opens and returns friendly labels/native icons on Samsung Galaxy A52 / Android 14.
- Test Android 14, 15 and 16 plus representative Samsung, Xiaomi/Redmi, OPPO, vivo and realme devices.
- Verify search, multi-select, unselect, duplicate activity/package handling, self-app exclusion, app removal and selected-vs-unselected overlay behavior.
- Confirm closing the picker clears the catalog and only checked packages reach the Focus session.
- Verify no app inventory or app identities enter diagnostics, exports, logs, CI artifacts, persistent storage, or network requests.
- Obtain a written Google Play policy assessment before claiming the experience is distributable.

The previous system-mediated picker experiment and its metadata-failure report remain documented in ADR-0007 as historical evidence. They are superseded by ADR-0008 for the active prototype UI.

## 6. Foreground observation and background execution

Do not assume a background service can run indefinitely or that a polling loop is permitted or reliable.

- Evaluate UsageStatsManager event delay, missing events, duplicate events, and cold-start lookback.
- Use an overlapping bounded query window to tolerate event write lag; deduplicate observations by event timestamp/type/package internally and keep package identifiers ephemeral.
- Record latency in buckets, not per-app event logs.
- Stop or suspend polling when the screen is off unless measured user requirements justify another behavior.
- Reconcile state on app resume, screen on, relevant lifecycle events, and any platform-approved trigger.
- Test whether monitoring requires a foreground service. If a foreground service is needed, select a type only if the real use case fits the Android definition.
- Evaluate specialUse only as a hypothesis. Document the exact purpose in the manifest and Play Console declaration; do not assume acceptance.
- For Android 15+ targets, account for the narrower SYSTEM_ALERT_WINDOW background-FGS exemption: the app must have a visible overlay window before relying on that exemption, unless another documented exemption applies.
- For Android 16+, validate JobScheduler/background execution quotas and any foreground-service interaction that affects the chosen design.
- Do not request exact-alarm permission merely to keep a monitor alive. Do not use alarms to evade background restrictions.
- Catch ForegroundServiceStartNotAllowedException and other permission/policy failures; transition to limited/unknown and explain impact.

References:
- https://developer.android.com/reference/android/app/usage/UsageStatsManager
- https://developer.android.com/develop/background-work/services/fgs
- https://developer.android.com/develop/background-work/services/fgs/service-types
- https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- https://developer.android.com/about/versions/15/behavior-changes-15
- https://developer.android.com/about/versions/16/behavior-changes-16
- https://developer.android.com/develop/background-work/background-tasks
- https://developer.android.com/training/permissions/requesting-special

## 7. State machine

States:
- SETUP_REQUIRED
- RESTRICTED_PENDING_TASK
- OVERLAY_SHOW_PENDING
- OVERLAY_CONFIRMED_VISIBLE
- ACCESS_RELEASE_PENDING
- TEMP_ACCESS_ACTIVE
- RESTRICTION_RESTORE_PENDING
- LIMITED_OR_UNKNOWN

Required rules:
- A show/hide request is not confirmation.
- If a selected app is foregrounded and an overlay was confirmed visible in the current pending-focus session, access starts only after removal is confirmed and the documented best-available app-state checks pass.
- If a selected app is foregrounded but no overlay was confirmed visible in the current pending-focus session, absence is not a successful release; keep timer inactive and set LIMITED_OR_UNKNOWN.
- If no selected app is foregrounded, access may start only when no overlay is attached or scheduled to cover a selected app and required capabilities remain ready.
- If any relevant state is failed, stale, or unknown, do not start the access timer.
- On expiry, request overlay restoration. Display RESTRICTION_RESTORE_PENDING until app-level visibility is observed; otherwise use failed/unknown.
- All transitions must be idempotent and carry an operation ID. Replayed callbacks must not duplicate grants or reset deadlines.

## 8. Test matrix and instrumentation

Test on emulators for repeatability and physical devices for real overlay/background behavior.

Minimum candidate matrix:
- one reference Android device;
- Samsung Galaxy;
- Xiaomi/Redmi;
- OPPO;
- vivo;
- realme;
- low-, mid-, and high-tier memory/performance profiles;
- minimum proposed Android version, intermediate version, Android 15, Android 16, and current stable version at test time.

Scenarios:
1. Install, first launch, decline permissions, and continue to unaffected app features.
2. Grant Usage Access and overlay access; confirm status refresh after returning.
3. Open selected app via launcher, Recents, notification that launches activity, deep link/intent, shortcut/widget.
4. Measure foreground-event delay, overlay-attach delay, target content flash, overlay visibility and touch consumption.
5. Test taps within overlay, taps outside overlay, keyboard, status bar, gesture navigation, Home, Back, Overview, notification shade and system dialogs.
6. Revoke Usage Access or overlay permission while pending and while access is active.
7. Kill process, force-stop app, reboot device, update app, enable battery saver, apply OEM background restrictions, and resume.
8. Expire timer while a selected app is already foreground and while no selected app is foreground.
9. Crash/recreate process at each side-effect/persistence boundary.
10. Validate unknown states and verify no false “blocked” or “access active” label appears.

Instrumentation must avoid storing package identifiers in exported logs. Record sample count and p50/p90/p95/max latency buckets; test raw timings remain transient and are deleted with the test session.

## 9. Feasibility gates

- A — Consumer setup: reasonable in-context, user-controlled permission flow.
- B — App selection: useful app selection without unjustified broad inventory permission.
- C — Foreground observation: agreed latency and reliability targets are met on the representative device matrix.
- D — Overlay: touch-consuming visible overlay behaves as specified without conflicting with protected system UI.
- E — Background reliability: lifecycle and OEM behavior meet approved limits without prohibited workarounds or continuous hidden execution.
- F — Play distribution: written policy review for special permissions, service type, package visibility, declarations, and actual use case.
- G — Privacy: no app-usage history, screen capture, remote telemetry, or outbound package-level data.
- H — Access invariant: no timer unless the applicable access-release condition is established.

Failure of any gate blocks advertising Blocking Overlay as a dependable feature. The product can continue as Quran reading/verification/progress with focus control marked unavailable, or revise the restriction promise.

## 10. Prototype exit report

The report must include tested OS/API and devices, permission steps, sample counts, p50/p90/p95/max latency, failure counts, false positives/negatives, lifecycle outcomes, policy review outcome, privacy checks and decision: proceed, revise, or stop. Do not claim a pass based only on an emulator or one device.

## 11. Open decisions

- Minimum supported Android version and target API.
- Approved OEM/device matrix and test availability.
- Whether any foreground service is justified and its valid service type.
- Acceptable foreground detection and overlay latency/reliability targets.
- Supported app-selection experience: in-app multi-select launcher catalog using the scoped query approved under ADR-0008 / updated DEC-026; prototype-only, with transient catalog memory and a separate Play policy gate.
- Access duration options.
- Recovery behavior after force-stop, user revocation, and OEM process termination.
- Store distribution decision and required declarations.

## 12. References and best-practice basis

- Android architecture and data-flow recommendations: https://developer.android.com/topic/architecture/recommendations
- Android special permission request flow: https://developer.android.com/training/permissions/requesting-special
- UsageStatsManager API: https://developer.android.com/reference/android/app/usage/UsageStatsManager
- Foreground service overview and types: https://developer.android.com/develop/background-work/services/fgs/service-types
- Android 15 behavior change: https://developer.android.com/about/versions/15/behavior-changes-15
- Android 16 behavior changes: https://developer.android.com/about/versions/16/behavior-changes-16
- Google Play sensitive permissions policy: https://support.google.com/googleplay/android-developer/answer/16558241
- QUERY_ALL_PACKAGES policy: https://support.google.com/googleplay/android-developer/answer/10158779


## App-selection prototype decision — 28–29 December 2026

On 29 December 2026, the product owner superseded the system-picker flow in ADR-0007 with the internal launcher catalog defined by ADR-0008 / updated DEC-026. Quran First now queries launcher activities using a scoped `<queries><intent>` signature for ACTION_MAIN + CATEGORY_LAUNCHER and displays a searchable multi-select list. The platform adapter loads native labels/icons from ResolveInfo, excludes Quran First and deduplicates by package. There is no app allowlist; only checked entries become selected Focus targets.

The package identifier is target identity. The active in-app picker obtains the friendly display label and launcher icon from the matching ResolveInfo returned by the scoped launcher query. Missing or unreadable metadata must produce a neutral fallback, not rejection of the user's selection. Multiple launcher activities from one package are deduplicated; only a matching launcher entry can become a target.

The only permitted launcher query is the user-triggered `queryIntentActivities()` call described in ADR-0008. Do not call `getInstalledApplications()` or `getInstalledPackages()`, and do not add `QUERY_ALL_PACKAGES`. The full launcher list is shown only inside the in-app picker, held in memory while open, and discarded on dismissal. Do not persist, log, export, or transmit the catalog or app identities. Android launcher labels/icons are read locally from the matching ResolveInfo; only checked apps enter the session.

Selected package IDs and labels stay in process memory only. The service receives only explicitly selected apps; no app-inventory list or usage history is retained or transmitted. This approval is for device experiments only. OEM support, overlay behavior for arbitrary apps and Google Play compliance remain unproven.


## 13. Detailed local Focus test report — schema version 2

The Android prototype's explicit JSON export is a local test report, not a telemetry upload. The user selects the destination through Android's document picker. No report is transmitted by Quran First.

The report includes:
- export timestamp, application ID, app version name/code, Git commit, build type, min/target SDK;
- device manufacturer/model, Android release/API and security patch (no serial number, IMEI or hardware fingerprint);
- Usage Access, Display over other apps, notification permission and global notification-enabled status;
- selected-app count only (never package name or app label), picker result, manual foreground-probe outcome and age bucket, manual overlay outcome, current focus-service status and automatic-overlay runtime status;
- feature readiness checks for Quran reading/verification, timer, process recovery and Google Play review; and
- a bounded event log of at most 100 recent process-memory events, with timestamp, generic code/status and sanitized engineering detail.

The event log is transient and is lost when the application process ends. It does not store selected package identifiers, app labels, foreground package identifiers, usage history, audio or transcript content. Exported report status is a snapshot, not a complete attestation that every part of an end-to-end Focus test passed. App-level overlay state is not proof of OS-enforced app suspension.

The exported JSON is for local engineering review. Do not commit raw per-device report files, event logs or user-linked diagnostics to GitHub or CI. Use [docs/FOCUS-TEST-LOG.md](FOCUS-TEST-LOG.md) for non-identifying project-level test progress. Review each export before sharing it outside the device.

A passing unit test or emulator run is not enough to close device/OEM, privacy or Google Play distribution gates.


## Samsung Galaxy A52 / Android 14 metadata investigation — 29 December 2026

The tester reported that the friendly app name and icon were unavailable for every app they selected on a Samsung Galaxy A52 running Android 14. This report is recorded as **NOT REPRODUCED / ROOT CAUSE UNKNOWN**. It does not establish that Samsung blocks LauncherApps or that package visibility is the cause.

The previous system-picker resolver path remains historical and is no longer used by the active in-app picker. Current label/icon retrieval uses ResolveInfo.loadLabel() and ResolveInfo.loadIcon() from the exact launcher-query results in the platform adapter. No null-package LauncherApps inventory call is part of the active selection flow.

The local pipeline diagnostic stores only fixed stage/result codes. It must never store a package name, activity class, app label, exception message, foreground package, or app-usage history. The diagnostic is a troubleshooting aid, not proof of compatibility. Retest the physical Galaxy A52 using the checklist in ADR-0008, then compare with at least one other app and one other Android/OEM profile before deciding whether the cause is OEM-specific or a general package-visibility/runtime issue.

The build version for this diagnostic revision is 0.2.8 (version code 10). CI build evidence does not replace the physical-device retest. Keep all raw reports on the user's device and share only a reviewed, sanitized export.
