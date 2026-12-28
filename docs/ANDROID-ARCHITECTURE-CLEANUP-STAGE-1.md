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

- The developer test allowlist remains `com.whatsapp` and `com.shopee.id`.
- Session start still requires an explicit user action.
- The foreground service still uses the approved prototype-only `specialUse` declaration and an ongoing notification with a Stop action.
- UsageEvents are polled on a dedicated `HandlerThread` at the existing interval with the same bounded lookback and deduplication limit.
- An app target foreground observation still asks the application controller for an overlay command; the Android adapter executes it.
- Swiping Quran First from Recent Apps is not a Stop Session command.
- Service remains `START_NOT_STICKY`; no automatic reboot or process-death recovery is added.
- The manual overlay test remains explicitly user-triggered and Activity-lifecycle-bound.
- No reading gate, Quran verification, access grant, timer, persistence, or dynamic app picker is added.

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

- Foreground probe and diagnostic document export still use synchronous gateway calls. Move potentially blocking UsageStats and document I/O off the main thread with explicit lifecycle/cancellation handling in the reliability stage.
- Overlay `ATTACHED` is not visible-state evidence. Add a separately validated visibility signal and retain UNKNOWN where evidence is insufficient.
- Add service/overlay lifecycle instrumentation tests and repair the emulator UI-test runner before counting UI tests as passing.
- Process-local state remains intentionally non-persistent while ADR-0002 is still proposed.
- No claim is made here about Google Play policy acceptance, broad OEM compatibility, zero network traffic, or release readiness.

## 6. Validation record

Update this section with the exact commit SHA and GitHub Actions run after the implementation commit has been built. Do not mark an instrumented/UI test as passed unless the runner actually executed it and produced a test result.
