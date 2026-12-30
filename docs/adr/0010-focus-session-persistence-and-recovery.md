# ADR-0010: Focus Session Persistence and Recovery

- **Status:** PROPOSED — requires explicit product-owner approval; no persistence or recovery code is authorized by this proposal
- **Date:** 31 December 2026
- **Decision owner:** Product owner + Android/data lead; privacy/security review for persisted selected-app identifiers
- **Scope:** Durable Focus-session state, temporary-access deadline recovery after process death, and safe behavior after reboot/force-stop.
- **Related decisions:** DEC-003, DEC-005, DEC-014, DEC-015, DEC-026, DEC-028; ADR-0002, ADR-0005, ADR-0009

## Context

The current Android Focus prototype keeps the configured duration, active timer deadline, selected target packages, controller state, and service runtime in process memory. The timer uses `SystemClock.elapsedRealtime()`. Process recreation therefore loses the timer and selected targets. The current service is user-started and `START_NOT_STICKY`; ADR-0005 does not authorize boot auto-start or automatic service restart.

A correct process-recovery design must not treat a stored session record as proof that Android permissions, foreground observation, or an overlay are still valid. It must also avoid creating a new full-duration grant when the prior grant's state is uncertain.

There is an additional product-policy conflict: DEC-026 currently requires selected target package identifiers to remain transient and not be persisted. Restoring a complete Focus session after process death requires the active session's explicitly selected target identifiers to be available again. That policy must be amended explicitly before implementing full session recovery.

## Goals and non-goals

Goals:
- Preserve the original timer deadline across ordinary process death within the same device boot.
- Never reset the remaining duration or create a fresh grant during recovery.
- Resume monitoring only after a visible, explicit user action and fresh platform reconciliation.
- Treat missing, corrupt, stale, or inconsistent persisted state as LIMITED/UNKNOWN.
- Keep all user-linked state on-device and minimize the persisted target set.

Non-goals:
- Making the overlay an OS-enforced or unbypassable app lock.
- Automatically restarting a Focus service after reboot or force-stop.
- Using alarms, WorkManager, AccessibilityService, or repeated service starts as a near-real-time monitor or workaround.
- Guaranteeing timer continuation across a reboot using the device wall clock.

## Options considered

| Option | Advantages | Limitations | Assessment |
|---|---|---|---|
| Keep process-local state (current behavior) | No storage dependency or migration; simplest failure model | Timer, duration and active targets are lost on process death | Safe fallback, but does not meet process-recovery expectation |
| DataStore for a compact Focus-session record | Atomic read-modify-write; suitable for a small typed state object; simpler than a relational store | Not suitable for multi-record relational queries; idempotent side-effect history and future session records need careful modeling | Viable if the prototype persists only one compact record |
| Room for the durable Focus-session record, DataStore for small preferences | Transactional session/grant/operation state; aligns with the proposed split in ADR-0002 | Adds a persistence dependency, schema, migrations, backup/corruption policy and tests; ADR-0002 is not accepted | **Recommended**, conditional on ADR-0002 acceptance and DEC-014/015 review |

## Recommendation

Adopt the existing ADR-0002 candidate split only after the product owner accepts ADR-0002:

- Use a Room-backed `FocusSessionRepository` as the durable source of truth for the active session, access-grant operation ID, selected target package identifiers for that active session, timer duration, elapsed-realtime deadline, boot count, and last known side-effect result.
- Use DataStore only for the small configured-duration preference and other simple preferences.
- Keep all Room/DataStore types and APIs in the data layer. Application code consumes an app-owned repository interface; domain timer and focus rules remain pure Kotlin.
- Do not persist the full launcher catalog, app labels/icons, foreground event history, or diagnostic event log.
- Persist selected package identifiers only for the active user-started session; delete them on explicit Stop or session reset. This requires an explicit amendment to DEC-026. If the owner does not approve that amendment, full process-death session recovery is out of scope and the app must require the user to select targets again.

This recommendation does not approve Room, DataStore, or a DEC-026 policy change. Those approvals must be recorded before implementation.

## Proposed recovery policy

### 1. Timer clock and reboot identity

- Continue using `SystemClock.elapsedRealtime()` for interval/deadline calculations. It is monotonic and includes deep sleep, but its time base is milliseconds since the current boot.
- Persist the absolute `deadlineElapsedRealtimeMillis`, the configured duration, and the current `Settings.Global.BOOT_COUNT` value when the grant is created. The prototype minSdk is 26; BOOT_COUNT was added in API 24.
- Persist the grant/operation ID and state in the same durable transaction as the deadline. Do not persist a decrementing `remainingSeconds` value as the source of truth.
- Compare an elapsed-realtime deadline only when the saved boot count matches the current boot count. If the boot count cannot be read, differs, or the stored record is invalid, do not compare the two monotonic values.
- Do not use `System.currentTimeMillis()` as the authoritative countdown clock: the wall clock can be changed forwards or backwards.

### 2. Process death within the same boot

- Do not auto-restart the service. The app remains `START_NOT_STICKY`; the user must manually open Quran First and explicitly choose **Pulihkan sesi**.
- After that explicit action, load the durable session and revalidate Usage Access, overlay permission, selected targets, and a fresh foreground observation. A stored overlay status is never proof that an overlay is currently attached or visible.
- If the saved deadline is still in the future, restore the same deadline and derive the remaining time from the current elapsed-realtime clock. Never create a new deadline or reset the duration.
- If the deadline has passed, transition the timer to EXPIRED. The controller may request restriction restoration only after a fresh observation and valid target set; the Android adapter must report the actual overlay result. A request is not confirmation.
- If any required capability or observation is missing, stale, failed, or unknown, move to LIMITED/UNKNOWN and do not claim that the target apps are gated.
- If the user declines recovery, leave the prior session interrupted and do not silently start a new timer.

### 3. Reboot and force-stop

- A changed or unavailable boot count makes the old elapsed-realtime deadline incomparable. Mark the session INTERRUPTED and fail closed; do not grant fresh time.
- Do not add a `BOOT_COMPLETED` receiver, automatic foreground-service start, or background restart. After reboot, the user must open Quran First and explicitly start/reconcile a new Focus session.
- Force-stop and Android/OEM process termination must not be evaded. After a manual launch, require explicit user action and fresh capability/overlay reconciliation, consistent with ADR-0005.
- Cross-reboot countdown continuation is intentionally not proposed: using wall-clock time would make access duration vulnerable to clock changes, while the monotonic clock resets at boot. A different trusted-time policy would require a separate decision and threat analysis.

### 4. Atomicity and controller ownership

- The Focus Session Controller remains the sole owner of focus/timer transitions and grant creation/revocation.
- A grant ID, ACTIVE state, deadline and boot identity must be durably committed before the application reports temporary access as active. If the write fails, do not publish ACTIVE; attempt to restore the gate and report LIMITED/UNKNOWN.
- Expiry must be persisted idempotently before or as part of issuing the overlay-restoration command. Replayed callbacks must not create another grant or move the deadline.
- On recovery, reconcile persisted intent against current Android observations. Never infer attachment, visibility, permission readiness, or monitoring continuity from the database.
- A future real Quran flow may request this same controller path only after an approved QUALIFIED result and the access-release condition. The verifier must not own persistence, the timer, or overlay operations.

## Privacy, backup and lifecycle requirements

- Persist only package identifiers explicitly selected for the active session if and only if the owner amends DEC-026. No full app inventory, labels, icons, app-usage history, or package-level diagnostics may be stored.
- Keep all records app-private and local. No telemetry, analytics, crash reporting, backend, sync, or network transmission.
- Decide backup exclusion, deletion, retention and encryption/key lifecycle under DEC-014 and DEC-015 before storing selected-app identifiers. Room is not encryption.
- Explicit Stop/session reset must delete the active session record and selected target identifiers; preserve only the separately approved duration preference.
- The UI and notification must distinguish ACTIVE, EXPIRED, INTERRUPTED, LIMITED and UNKNOWN. Do not use wording such as “terkunci kembali” until the overlay adapter confirms the result.

## Validation required before ACCEPTED

1. Accept ADR-0002 and resolve the persistence, schema and exact dependency/version choice.
2. Explicitly amend DEC-026 to allow only active-session target identifiers to be persisted locally, or retain manual re-selection and exclude full session recovery.
3. Resolve DEC-014/015 requirements for encryption, backup exclusion, retention and deletion before persisting selected targets.
4. Unit-test same-boot restoration, deadline already expired, exact deadline boundary, duplicate resume, duplicate grant operation ID, corrupted/missing record, and storage write failure.
5. Test process death at grant creation, after durable commit, during countdown, at expiry, and during overlay restoration.
6. Test reboot/boot-count change and unavailable boot count; verify no automatic service start and no fresh grant.
7. Test wall-clock changes, deep sleep, permission revocation, stale foreground observations, overlay attach failure and selected-target uninstallation.
8. Run migration/corruption/backup tests and validate local-only data handling.
9. Run GitHub Actions build/lint/unit tests and manual instrumentation where available; separately validate Samsung Galaxy A52 / Android 14 and representative Android/OEM devices. CI does not replace physical-device evidence.

## Sources

- Android save and restore UI state: https://developer.android.com/topic/architecture/saving-states
- Android data layer and local persistence guidance: https://developer.android.com/topic/architecture/data-layer
- Room persistence library: https://developer.android.com/training/data-storage/room
- DataStore guidance: https://developer.android.com/topic/libraries/architecture/datastore
- `SystemClock.elapsedRealtime()` semantics: https://developer.android.com/reference/android/os/SystemClock
- `Settings.Global.BOOT_COUNT` (API 24+): https://developer.android.com/reference/android/provider/Settings.Global#BOOT_COUNT
- Foreground-service background-start restrictions: https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- Android 15 foreground-service boot receiver changes: https://developer.android.com/about/versions/15/behavior-changes-15
