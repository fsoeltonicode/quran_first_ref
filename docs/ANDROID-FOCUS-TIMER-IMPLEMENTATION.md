# Android Focus Timer — Implementation Stage

**Branch:** `feat/android-focus-prototype`  
**Decision:** [DEC-005](DECISION-REGISTER.md) / [ADR-0009](adr/0009-android-focus-temporary-access-timer.md)  
**Scope:** Android device-feasibility prototype only  
**Implementation version:** 0.3.1 / versionCode 13

## Outcome

The prototype now has a configurable temporary-access timer with 5, 10, 15 and 30-minute choices, defaulting to 15 minutes. The duration can be changed only while the Focus session is stopped. The timer cannot be paused or extended.

The timer starts only when the Focus Session Controller confirms the app-owned release conditions: Focus service RUNNING, controller phase FOCUSING, and overlay state NOT_ATTACHED. The Android service separately rechecks Usage Access and overlay permission before requesting the start. This prototype start path is exercised through a debug-only simulation because Quran reading and verification have not yet been implemented.

## Architecture and responsibilities

- `domain.focus.FocusAccessTimer` is pure Kotlin. It receives monotonic elapsed-realtime values as inputs and owns duration validation, deadline arithmetic, remaining-time calculation, expiry and interruption state. It does not call Android APIs, schedule work, persist data or perform overlay side effects.
- `domain.focus.FocusEngine` models `TEMP_ACCESS_ACTIVE` and tracks whether a selected target is foreground during temporary access. On expiry it returns to pending focus, distinguishing a target already foreground from the case where the next target observation should trigger the gate.
- `application.focus.FocusSessionController` is the sole owner of focus/timer transitions. It enforces the start guard, reconciles the deadline, and returns an overlay command for the platform adapter to execute.
- `application.focus.FocusSessionStateStore` exposes runtime timer status and the configured duration to the UI and service. The durable grant ID, original deadlines, boot identity and selected target IDs are stored through `FocusSessionRepository` in encrypted Room; DataStore holds only non-sensitive preferences.
- `platform.android.focus.FocusSessionService` supplies `SystemClock.elapsedRealtime()`, reconciles on its existing one-second monitor cycle, updates the foreground notification, and executes expiry overlay commands. No new service, scheduler, permission or dependency was added.
- `presentation.focus.QuranFirstHome` exposes the approved duration options and countdown. The simulation control is gated by `BuildConfig.DEBUG` in the UI, application composition root and service entry point.

## Safety and lifecycle limits

- A timer does not start from submission or a verification result alone. A future real Quran activity flow must first produce an approved QUALIFIED outcome and establish the release condition, then call the same Focus Controller path. The verifier must never own the timer or overlay.
- Countdown measures elapsed access time, not only time spent inside a selected app.
- A delayed service poll does not extend access; reconciliation compares the current monotonic clock against the deadline.
- At expiry, a selected target already observed in the foreground causes an overlay-show request. Otherwise, the next selected-target foreground observation causes it.
- There is no pause or extension action.
- The prototype now persists the active session and grant checkpoint through Room/SQLCipher. Same-boot process recreation uses the original `elapsedRealtime()` deadline and boot identity. Reboot recovery uses the original wall-clock deadline, then rebases only the monotonic deadline while retaining the same grant ID and original wall deadline. Expired grants remain expired. `START_STICKY` and a post-unlock `BOOT_COMPLETED` receiver provide best-effort recovery; Android/OEM policy may delay or reject it. Force Stop, Android Task Manager stop and explicit Stop set a durable recovery-suppression marker and invalidate the old checkpoint; a fresh explicit Focus start is required. Automated policy and repository tests are added; CI and physical-device validation remain pending.
- The debug simulation is not Quran verification, does not write Quran progress and is not an allowed production qualification shortcut.
- Overlay remains a best-effort screen-level barrier, not OS-level app suspension or an unbypassable lock.

## Automated validation

**GitHub Actions run #148:** [SUCCESS](https://github.com/fsoeltonicode/quran_first/actions/runs/52789588243)  
**Tested source SHA:** `93556cd8bac5d1964af72514a59c5655e502947c)

Passed:
- Architecture and privacy quality gate.
- Committed whitespace check.
- `clean lintDebug testDebugUnitTest assembleDebug`.
- APK metadata generation, SHA-256 generation and artifact upload.

The optional Compose instrumentation job was **SKIPPED**; it is not counted as a pass.

Debug artifact: [quran-first-debug-148](https://github.com/fsoeltonicode/quran_first/actions/runs/52789588243/artifacts/18256789747)  
Build metadata: 0.3.1 / versionCode 13 / debug / target SDK 36.  
APK SHA-256: `b5c8fe7326a05e191354988f730855a73838cdc0c51eeb6847a26f422650e80b`.

## Remaining validation

The new timer and recovery lifecycle have not yet been physically tested. On Samsung Galaxy A52 / Android 14, validate:
1. Select 5 minutes while Focus is stopped, then start the Focus session.
2. Return to Quran First with the selected target not foregrounded and overlay confirmed NOT_ATTACHED.
3. Use the debug-only **Simulasikan aktivitas lolos (uji timer)** control. Confirm the countdown begins only after the controller accepts the release condition.
4. Open a selected target during the countdown; it should remain accessible until the deadline.
5. Let the deadline expire while a selected target is foregrounded; the overlay should be attempted again.
6. Repeat with no target open at expiry; the next selected target launch should trigger the overlay.
7. Kill the app process through an ordinary system process-death scenario while the foreground service is active; confirm the service restores the same session ID, grant ID and original deadline.
8. Reboot while a grant is active; confirm remaining time derives from the original wall-clock deadline, not a fresh duration.
9. Use Android Force Stop and Android 13+ Task Manager Stop separately; after manually opening the app, confirm the old grant is not restored and a fresh explicit Focus start is required.
10. Test notification Stop, permission revocation, wall-clock rollback, missing/corrupt checkpoint and OEM battery restrictions; confirm no new grant is created on uncertainty.

These device results must be recorded separately from CI. The user-reported Focus overlay scenarios on Samsung Galaxy A52 are documented in [FOCUS-TEST-LOG.md](FOCUS-TEST-LOG.md); they do not substitute for the timer-specific test above.
