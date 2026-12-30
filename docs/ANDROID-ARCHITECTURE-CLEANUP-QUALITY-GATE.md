# Android Architecture Cleanup & Quality Gate

**Branch:** `feat/android-focus-prototype`
**Scope:** Android Focus prototype architecture and maintainability only.
**Baseline:** `AGENTS.md`, [Technical Architecture](05-technical-architecture.md), [Decision Register](DECISION-REGISTER.md), ADR-0005 and ADR-0008.
**Product behavior:** No user-facing feature, Focus policy, permission, persistence, network, or AI/Quran behavior is added by this stage.

## Goals

1. Keep domain and application policy independent from Android framework and presentation code.
2. Reduce the size and responsibility of the prototype coordinator without changing its public actions or UI state flow.
3. Reject stale asynchronous overlay commands before Android side effects are executed.
4. Preserve truthful overlay cleanup and neutral app-name fallbacks.
5. Make APK metadata reflect the version produced by the Android Gradle Plugin.
6. Add dependency-free automated checks for architecture and privacy invariants.

## Changes in this stage

- Extracted target-app selection use cases into `FocusTargetAppSelectionCoordinator`; `FocusPrototypeCoordinator` remains the single observable UI-state owner and delegates those operations.
- Extracted the bounded process-local event buffer into `FocusDiagnosticRecorder`. Event count and field-length limits remain unchanged.
- Added `FocusSessionController.isOverlayCommandCurrent()`. Android service code now asks the application controller whether a queued Show/Hide command is still current; it no longer imports or inspects `FocusPhase`.
- Removed the Android service's direct dependency on `MainActivity` for the notification content intent. It resolves the package's launcher intent through PackageManager.
- Preserved the last known overlay runtime status when a new Service instance is created in the same app process. A new Service object cannot infer that a previously failed overlay cleanup succeeded.
- The manual overlay host now retains its view reference after a failed removal attempt, allowing a later retry. Dismissal is reported only after successful cleanup; the no-view state is treated as already removed.
- Target display names that are blank or equal to the package identifier now use the neutral `Aplikasi pilihan` fallback in the service notification/overlay path.
- Added regression tests for stale Show/Hide command rejection, neutral display-name fallback, and bounded diagnostic recording.
- Added `tools/architecture_quality_gate.py` and connected it to the normal Android CI job. The checks enforce the intended dependency direction, package-visibility limits, local-only prototype permissions, backup settings, pinned dependencies, and the absence of telemetry SDKs in the prototype build.
- CI now derives `version_name` and `version_code` from `app/build/outputs/apk/debug/output-metadata.json`, avoiding duplicated hard-coded values that previously disagreed with Gradle.

## Validation

This section will be updated only after the exact final commit has completed its GitHub Actions run.

- Architecture quality script: PASS in [Actions run #108](https://github.com/fsoeltonicode/quran_first/actions/runs/52766406859).
- Committed whitespace check: PASS in Actions run #108.
- `gradle --no-daemon clean lintDebug testDebugUnitTest assembleDebug`: PASS in Actions run #108.
- Optional Compose instrumentation: SKIPPED in run #108; the push workflow does not execute the manual emulator job.
- Physical-device/OEM tests: NOT RUN in this stage; no physical device was available.
- APK metadata: `0.3.0` / version code `12`; metadata commit matches the tested source SHA.
- APK checksum: `5eee10f2a198f3be42bfffe09bd11c6017ec0e2f94e90f87ebcc4eacb07e3934`; independently matched against the APK bytes inside the uploaded artifact.
- Tested commit: `d2d457b12eabd15f754edc9c5bed018b9f3cfe2a`.
- Artifact: [quran-first-debug-108](https://github.com/fsoeltonicode/quran_first/actions/runs/52766406859/artifacts/18247536816).

## Explicitly not changed

- No change to the Focus selection product flow or DEC-026 / DEC-027 behavior.
- No change to the scoped ACTION_MAIN + CATEGORY_LAUNCHER query, permissions, foreground-service type, polling interval, lookback, or selected-target matching.
- No new Gradle module, library, framework, dependency-injection tool, database, persistence, network endpoint, telemetry, or third-party SDK.
- No change to Focus timer, Quran content, reading flow, verification, AI runtime, progress qualification, or production data model.
- No PR merge or promotion to `main`.

## Remaining gates

- Compose instrumentation and service/overlay lifecycle instrumentation are not part of the automatic push job unless the optional emulator job is explicitly run.
- Physical-device validation remains required for labels/icons, overlay visibility/touch/navigation, Usage Access, notifications, lifecycle, permission revocation, and OEM behavior.
- The legacy system-picker resolver/API remains as a compatibility/regression path; the active UI uses the ADR-0008 in-app catalog. Retire that legacy path only after its regression coverage has been deliberately replaced.
- Google Play review for package visibility and the `specialUse` foreground service remains open.
- The feature branch remains a device-feasibility prototype, not a production-ready application.
