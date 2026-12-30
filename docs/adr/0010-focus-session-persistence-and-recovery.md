# ADR-0010: Focus Session Persistence and Recovery

- **Status:** PROPOSED — product behavior approved 31 December 2026; implementation remains gated by privacy/storage, Android lifecycle, and distribution evidence
- **Date:** 31 December 2026
- **Decision owner:** Product owner + Android/data lead; privacy/security review for persisted selected-app identifiers
- **Scope:** Durable Focus-session state, temporary-access deadline recovery after process death, and safe behavior after reboot/force-stop.
- **Related decisions:** DEC-003, DEC-005, DEC-014, DEC-015, DEC-026, DEC-028; ADR-0002, ADR-0005, ADR-0009

## Context

The current Android Focus prototype keeps the configured duration, active timer deadline, selected target packages, controller state, and service runtime in process memory. The timer uses `SystemClock.elapsedRealtime()`. Process recreation therefore loses the timer and selected targets. The current service is user-started and `START_NOT_STICKY`; ADR-0005 does not authorize boot auto-start or automatic service restart. On 31 December 2026 the product owner approved best-effort automatic recovery after same-boot process death and automatic service start after reboot, without bypassing force-stop or user/system stop controls. This is a proposed extension to ADR-0005, not yet implemented.

A correct process-recovery design must not treat a stored session record as proof that Android permissions, foreground observation, or an overlay are still valid. It must also avoid creating a new full-duration grant when the prior grant's state is uncertain.

There is an additional product-policy conflict: DEC-026 currently requires selected target package identifiers to remain transient and not be persisted. Restoring a complete Focus session after process death requires the active session's explicitly selected target identifiers to be available again. That policy must be amended explicitly before implementing full session recovery.

## Goals and non-goals

Goals:
- Preserve the original timer deadline across ordinary process death within the same device boot.
- Never reset the remaining duration or create a fresh grant during recovery.
- Automatically attempt to resume the already user-started session after same-boot process recreation and after reboot, but only after fresh platform reconciliation and while honoring Android/user stop controls.
- Treat missing, corrupt, stale, or inconsistent persisted state as LIMITED/UNKNOWN.
- Keep all user-linked state on-device and minimize the persisted target set.

Non-goals:
- Making the overlay an OS-enforced or unbypassable app lock.
- Evading force-stop, an explicit Stop action, Android Task Manager stop, permission revocation, or OEM/system lifecycle controls.
- Guaranteeing automatic service restart; Android/OEM lifecycle behavior remains best-effort.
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

The product owner approved Room for the durable Focus-session record, DataStore for small preferences, and the narrowly scoped persistence of selected package identifiers for the active session on 31 December 2026. The repository decision records this direction; DEC-014/015 security, encryption, backup, retention and deletion requirements remain unresolved and block implementation.

## Proposed recovery policy

### 1. Timer clock and reboot identity

- Continue using `SystemClock.elapsedRealtime()` for interval/deadline calculations. It is monotonic and includes deep sleep, but its time base is milliseconds since the current boot.
- Persist the absolute `deadlineElapsedRealtimeMillis`, the configured duration, and the current `Settings.Global.BOOT_COUNT` value when the grant is created. The prototype minSdk is 26; BOOT_COUNT was added in API 24.
- Persist the grant/operation ID and state in the same durable transaction as the deadline. Do not persist a decrementing `remainingSeconds` value as the source of truth.
- Compare an elapsed-realtime deadline only when the saved boot count matches the current boot count. If the boot count cannot be read, differs, or the stored record is invalid, do not compare the two monotonic values.
- Do not use `System.currentTimeMillis()` as the authoritative countdown clock: the wall clock can be changed forwards or backwards.

### 2. Process death within the same boot

- Proposed service behavior: use a system-restartable foreground-service lifecycle (`START_STICKY`) for an already user-started active session. This is best-effort only; Android may still delay or omit a restart. Do not create a retry loop, alarm workaround, or hidden restart mechanism.
- When the service process is recreated, load the durable session and revalidate Usage Access, overlay permission, selected targets, foreground observation freshness, and actual overlay attachment/visibility. A stored overlay status is never proof that an overlay is currently attached or visible.
- If the saved boot count matches, restore the original `elapsedRealtime()` deadline and derive remaining time from that same deadline. Never create a new deadline or reset the duration.
- If the service cannot be restarted automatically, the next legitimate app/service start must reconcile the persisted session automatically without requiring a separate Restore button; the UI must show LIMITED/UNKNOWN until platform state is confirmed.
- If the saved deadline is still in the future, restore the same deadline and derive the remaining time from the current elapsed-realtime clock. Never create a new deadline or reset the duration.
- If the deadline has passed, transition the timer to EXPIRED. The controller may request restriction restoration only after a fresh observation and valid target set; the Android adapter must report the actual overlay result. A request is not confirmation.
- If any required capability or observation is missing, stale, failed, or unknown, move to LIMITED/UNKNOWN and do not claim that the target apps are gated.
- If the persisted state is missing, corrupt, inconsistent, or capabilities cannot be re-established, move to LIMITED/UNKNOWN and do not create a fresh grant.

### 3. Reboot and automatic service start

- Proposed: add a narrowly scoped `BOOT_COMPLETED` receiver that may start the existing `specialUse` foreground service only when a durable session explicitly records that the user had started Focus and that automatic recovery remains enabled. The receiver must not launch an Activity, bypass user controls, or start an idle session. Use `ACTION_BOOT_COMPLETED` after the user's first unlock; do not add `LOCKED_BOOT_COMPLETED` or Direct Boot support in this scope, so credential-protected Room data is available before recovery.
- The service must immediately publish its ongoing notification, validate its declared `specialUse` type/subtype and required permissions, then reconcile current Usage Access, overlay permission, selected targets, foreground observation, and overlay state. If any prerequisite fails, publish LIMITED/UNKNOWN and do not claim restriction is active.
- Android 15's documented boot-receiver prohibition list names `dataSync`, `camera`, `mediaPlayback`, `phoneCall`, `mediaProjection`, and `microphone`; it does not name `specialUse`. This is not a blanket guarantee: the service type must still be valid, correctly declared, and accepted by Google Play policy where Play distribution is intended. Recheck restrictions against the app's actual target SDK and each supported Android release before implementation.
- A reboot resets the `elapsedRealtime()` time base. Do not compare a prior-boot elapsed-realtime deadline with the new boot. To avoid granting extra temporary access, mark any in-flight temporary-access grant INTERRUPTED/REVOKED on reboot and return the still-active Focus session to restriction-pending. The service may resume monitoring automatically, but it must not resume or recreate the old temporary grant or timer. This can shorten a temporary grant if the device rebooted during it; it must never extend it or create fresh access time.
- The persisted Focus-session intent may survive reboot; the temporary-access grant does not. If no session was active, do not start the service.
- Force-stop, an explicit in-app Stop, notification Stop, Android Task Manager stop, permission revocation, uninstall, and OEM/system restrictions must not be evaded. Android may withhold boot delivery for a force-stopped package until the user manually launches it. Never use a receiver, alarm, or loop to defeat this state.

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

1. Carry forward the product-owner-approved Room + DataStore direction in ADR-0002; resolve exact dependency versions, schema/migration and transaction strategy before implementation.
2. Explicitly amend DEC-026 to allow only active-session target identifiers to be persisted locally, or retain manual re-selection and exclude full session recovery.
3. Resolve DEC-014/015 requirements for encryption, backup exclusion, retention and deletion before persisting selected targets.
4. Unit-test same-boot restoration, deadline already expired, exact deadline boundary, duplicate resume, duplicate grant operation ID, corrupted/missing record, and storage write failure.
5. Test process death at grant creation, after durable commit, during countdown, at expiry, and during overlay restoration.
6. Test same-boot sticky service recreation and reboot receiver behavior on Android 14+ and Android 15+; verify notification visibility, valid `specialUse` declaration, no Activity launch, no fresh grant, and automatic re-restriction after a reboot that interrupts a temporary grant.
7. Test wall-clock changes, deep sleep, permission revocation, stale foreground observations, overlay attach failure and selected-target uninstallation.
8. Run migration/corruption/backup tests and validate local-only data handling.
9. Run GitHub Actions build/lint/unit tests and manual instrumentation where available; separately validate Samsung Galaxy A52 / Android 14 and representative Android/OEM devices. CI does not replace physical-device evidence.

## Product-owner approval record

**31 December 2026 — Product owner approved the intended behavior:** automatic recovery after same-boot process death; automatic Focus service start after device reboot; service-level auto-start rather than waiting for the user to open the app. The approval does not authorize bypassing force-stop, explicit stop controls, Android restrictions, or Play policy. It also does not authorize resuming an in-flight temporary-access grant across reboot; that grant is interrupted and Focus returns to restriction-pending. The proposed implementation remains subject to DEC-014/015 privacy and storage decisions, Android/OEM validation, and distribution review.

## Sources

- Android save and restore UI state: https://developer.android.com/topic/architecture/saving-states
- Android data layer and local persistence guidance: https://developer.android.com/topic/architecture/data-layer
- Room persistence library: https://developer.android.com/training/data-storage/room
- DataStore guidance: https://developer.android.com/topic/libraries/architecture/datastore
- `SystemClock.elapsedRealtime()` semantics: https://developer.android.com/reference/android/os/SystemClock
- `Settings.Global.BOOT_COUNT` (API 24+): https://developer.android.com/reference/android/provider/Settings.Global#BOOT_COUNT
- Foreground-service background-start restrictions: https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- Android 15 foreground-service boot receiver changes: https://developer.android.com/about/versions/15/behavior-changes-15
