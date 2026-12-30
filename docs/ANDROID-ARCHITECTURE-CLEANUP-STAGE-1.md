# Android Architecture Cleanup — Stage 1

**Branch:** feat/android-focus-prototype  
**Scope:** presentation, application coordination, focus-domain boundary, Android focus adapters, and process-local runtime state.  
**Architecture baseline:** [Technical Architecture](05-technical-architecture.md), especially sections 11 and 12B.  
**Decision baseline:** DEC-003 / DEC-004 and ADR-0005. ADR-0005 approval remains limited to side-loaded device-feasibility testing.

## 1. What changed

The prototype remains a single Gradle application module. The code is now organized around the documented logical boundaries:

| Package | Responsibility |
|---|---|
| `presentation.focus` | Compose screens; render immutable UI state and forward actions |
| `application.focus` | Prototype use-case coordination, application-owned gateway contract, focus controller and observable runtime state |
| `domain.focus` | Pure Kotlin focus phase, snapshot and state transitions |
| `platform.android.focus` | Usage Access, UsageStats query, Android service, foreground monitor, overlay host, manual overlay adapter and notifications |
| `platform.android.diagnostics` | Android device/build metadata and document-provider export |
| `platform.android` | Explicit application composition root |

`MainActivity` now launches the required Settings/notification permission UI, subscribes to coordinator state, and forwards user actions. It no longer reads UsageStats, accesses WindowManager, starts/stops the focus service directly, or writes diagnostic files.

`FocusSessionService` now lives under the Android platform package. It owns Android service lifecycle and monitoring mechanics, while `FocusSessionController` remains the application-level owner of focus transitions. Runtime status is exposed through `FocusSessionStateStore`; the Service no longer publishes mutable `running` or overlay-status fields from its companion object.

No DI framework, coroutine library, database, Gradle module, permission, SDK, service type, network path, or new product feature was introduced.

## 2. Prototype behavior intentionally preserved

- Focus targets are selected explicitly by the user through the in-app launcher catalog governed by ADR-0008; no fixed developer allowlist is the active target-selection mechanism.
- Session start still requires an explicit user action.
- The foreground service still uses the approved prototype-only `specialUse` declaration and an ongoing notification with a Stop action.
- UsageEvents are polled on a dedicated `HandlerThread` at the existing interval with the same bounded lookback and deduplication limit.
- An app target foreground observation still asks the application controller for an overlay command; the Android adapter executes it.
- Swiping Quran First from Recent Apps is not a Stop Session command.
- Service remains `START_NOT_STICKY`; no automatic reboot or process-death recovery is added.
- The manual overlay test remains explicitly user-triggered and Activity-lifecycle-bound.
- No reading gate, Quran verification, access grant, timer, or persistence is added. The in-app launcher catalog is a separately governed ADR-0008 prototype capability.

## 3. State and evidence boundaries

Runtime session state is process-local and observable by the Activity and Service through an application-owned state store. It is not persisted and does not imply process-death recovery.

`ATTACHED` continues to mean the app's WindowManager attach call succeeded / the host believes the view is attached. It is not an Android attestation that the overlay was visibly rendered to the user or that every target-app interaction was blocked.

## 4. Regression coverage added or relocated

- FocusEngine tests now live beside `domain.focus`.
- Usage-event selection and target-app presentation tests now live beside their Android platform adapters.
- FocusSessionController tests import the domain focus model from its new package.
- New state-store tests cover initial snapshots, notifications, independent state updates, and observer removal.
- New coordinator tests cover capability presentation, foreground-probe mapping, missing permission handling, runtime-state observation, start/stop ordering, and cancelled export.

The single Compose smoke test remains in the Android instrumented-test source set. Its actual CI execution must be reported separately from build/lint/unit-test results.

## 5. Known follow-up items not closed by Stage 1

- Foreground probe and diagnostic document export have been moved to an application-scope worker executor (28 Dec 2026). No Activity or View reference is retained; queued work is bounded to the app process. In-flight tasks are not cancelled when the Activity stops, because the result updates application-owned state and is shown when a screen subscribes again.
- Overlay `ATTACHED` is not visible-state evidence. Add a separately validated visibility signal and retain UNKNOWN where evidence is insufficient.
- Add dedicated service/overlay lifecycle instrumentation tests. The Compose UI-test runner itself has now executed successfully in CI run 53; that smoke test does not replace lifecycle instrumentation.
- Process-local state remains intentionally non-persistent while ADR-0002 is still proposed.
- No claim is made here about Google Play policy acceptance, broad OEM compatibility, zero network traffic, or release readiness.

## 6. Validation record

- Implementation commit: `5dd60a7eb6c9567614c7a8917aafb271657e0076`.
- GitHub Actions run #103: PASS for `clean lintDebug testDebugUnitTest assembleDebug` (54 actionable tasks; 53 executed, 1 up-to-date). [Actions run #103](https://github.com/fsoeltonicode/quran_first/actions/runs/52756933623).
- Debug APK artifact: `quran-first-debug-103` (artifact ID `18243611872`), containing the APK, SHA-256 checksum and build metadata; build version `0.2.9` / version code `11`. [Download artifact](https://github.com/fsoeltonicode/quran_first/actions/runs/52756933623/artifacts/18243611872).
- Optional Compose instrumentation job was SKIPPED on this push-triggered run; it is not recorded as passed.
- Physical-device/OEM, permission-revocation, overlay visibility/touch/navigation, and process-death/reboot tests: NOT_RUN.


## 7. Follow-up validation update — 28 December 2026

The following Stage 1 follow-ups have since been addressed or re-scoped:

- Foreground UsageStats probe and diagnostic document export are now submitted to an application-scope worker executor rather than performing their gateway I/O on the Activity/UI thread. The executor is injected from the application composition root; it retains no Activity or View reference. Work naturally terminates with the app process.
- The Compose UI-test runner has now executed successfully in GitHub Actions run 53 (Build 53, commit `5841daa3386638e165a5ee98cdb4e228c9d6b67f`). This closes the earlier uncertainty about whether the emulator runner actually executes the Compose smoke test. It does not close service/overlay lifecycle instrumentation coverage.
- The earlier finite supported-target picker (ADR-0006) was subsequently superseded by the user-approved in-app launcher catalog under ADR-0008 / DEC-026. The active catalog remains a device-feasibility prototype, not production or Google Play distribution approval.

Still open:
- `ATTACHED` remains an app-level WindowManager result, not proof that the overlay was visibly rendered or fully consumed all input. Keep visibility evidence separate and do not overstate it.
- Dedicated instrumentation tests for service/overlay lifecycle, process loss, permission revocation, and stale-event freshness remain required. Runtime handling now transitions to LIMITED on unavailable or failing UsageEvents reads, but this behavior has not been validated on physical devices.
- Focus runtime state and target selection remain process-local by design while ADR-0002 is proposed. No Room, DataStore, or other persistence technology was introduced.
- Build 53 and one owner-reported physical device do not close the OEM/API matrix, Google Play FGS/Usage Access/overlay review, or zero-egress release audit.

Do not label Stage 1 as fully production-complete. This update records prototype cleanup and remaining feasibility gates.


## 8. Runtime failure consistency and safe shutdown — 30 December 2026

- `FocusSessionController.markRuntimeLimited()` now publishes LIMITED to the same application-owned `FocusSessionStateStore` injected through the composition root. Runtime transitions that affect UI/service state are coordinated on the main thread.
- Overlay show/hide failures and unavailable or failing UsageEvents reads stop automatic polling and transition the session to LIMITED. The service clears its transient target/display/event state during this transition.
- An explicit Stop Session reports STOPPED and removes the foreground service only after overlay removal is confirmed. If cleanup cannot be confirmed, the session remains LIMITED, the foreground notification and Stop retry action remain available, and a new session is blocked until the shared state reports NOT_ATTACHED.
- The UI mirrors overlay runtime status and disables session start while cleanup remains uncertain. Regression tests cover LIMITED publication, the blocked-start state, and the allowed retry after NOT_ATTACHED is confirmed.
- The launcher catalog test now asserts the deterministic alphabetical ordering implemented by the coordinator.
- CI evidence for these code changes: commit `5dd60a7eb6c9567614c7a8917aafb271657e0076`, Actions run #103 PASS, including lint, JVM unit tests and debug APK assembly. The APK artifact is linked in Section 6.
- NOT_RUN: optional Compose instrumentation, physical-device/OEM matrix, actual overlay visibility/touch/navigation, permission revocation, force-stop/process-death and reboot scenarios. ADR-0005's `START_NOT_STICKY` behavior and no-persistence/no-automatic-restart decision remain unchanged. Google Play FGS, Usage Access, overlay and package-visibility policy review remains a separate release gate.


## 9. Follow-on stage — Architecture Cleanup & Quality Gate

The next focused Android-only stage is documented in [ANDROID-ARCHITECTURE-CLEANUP-QUALITY-GATE.md](ANDROID-ARCHITECTURE-CLEANUP-QUALITY-GATE.md). It is intentionally limited to internal structure, stale-command safety, truthful cleanup state, build metadata integrity, and dependency/privacy checks. It does not add Quran content, reading/verification behavior, permissions, libraries, persistence, network paths, or production claims.

The completion record, exact commit, and GitHub Actions evidence are maintained in the follow-on quality-gate document and the latest cycle at the end of [FOCUS-TEST-LOG.md](FOCUS-TEST-LOG.md).
