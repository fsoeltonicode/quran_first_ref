# ADR-0010: Focus Session Persistence and Recovery

- **Status:** ACCEPTED FOR ANDROID DEVICE-FEASIBILITY PROTOTYPE — product behavior approved 31 December 2026; implementation added, CI/device validation and production gates remain open
- **Date:** 31 December 2026
- **Decision owner:** Product owner + Android/data lead; privacy/security review for persisted selected-app identifiers
- **Scope:** Durable Focus-session state, temporary-access deadline recovery after process death, and safe behavior after reboot/force-stop, including restoration of the same in-flight temporary-access grant using its original deadline.
- **Related decisions:** DEC-003, DEC-005, DEC-014, DEC-015, DEC-026, DEC-028; ADR-0002, ADR-0005, ADR-0009, ADR-0011

## Context

The Android prototype now writes the active Focus session, selected target package IDs, timer status, grant ID, original wall-clock deadline, monotonic deadline and boot identity through a Room-backed repository encrypted by SQLCipher and keyed through Android Keystore. The foreground service uses `START_STICKY` for best-effort same-boot process-death recovery, and a post-unlock `BOOT_COMPLETED` receiver attempts reboot recovery when Android permits it. Force Stop and Task Manager Stop are suppressed using `ApplicationExitInfo.REASON_USER_REQUESTED` and a durable DataStore suppression marker; older API levels use a conservative manual-launch fallback. This is a device-feasibility implementation, not proof of OEM behavior or production readiness.

A correct process-recovery design must not treat a stored session record as proof that Android permissions, foreground observation, or an overlay are still valid. It must also avoid creating a new full-duration grant when the prior grant's state is uncertain.

DEC-026 was narrowly amended on 31 December 2026: only package identifiers explicitly selected for the currently active Focus session may be persisted locally and they must be deleted on explicit Stop/session reset. The full launcher catalog, labels, icons, unselected apps and usage history remain transient and must never be persisted.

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
- Guaranteeing tamper-proof timer continuation across a reboot using the device wall clock; recovery is best-effort and fails closed on detectable inconsistency.

## Options considered

| Option | Advantages | Limitations | Assessment |
|---|---|---|---|
| Keep process-local state (current behavior) | No storage dependency or migration; simplest failure model | Timer, duration and active targets are lost on process death | Safe fallback, but does not meet process-recovery expectation |
| DataStore for a compact Focus-session record | Atomic read-modify-write; suitable for a small typed state object; simpler than a relational store | Not suitable for multi-record relational queries; idempotent side-effect history and future session records need careful modeling | Viable if the prototype persists only one compact record |
| Room for the durable Focus-session record, DataStore for small preferences | Transactional session/grant/operation state; aligns with the proposed split in ADR-0002 | Adds a persistence dependency, schema, migrations, backup/corruption policy and tests; ADR-0002 is approved in principle; ADR-0011 authorizes prototype implementation while validation gates remain open | **Selected for prototype**, subject to DEC-014/015 validation and production review |

## Recommendation

For the Android device-feasibility prototype, adopt the ADR-0002 split approved by the product owner on 31 December 2026:

- Use a Room-backed `FocusSessionRepository` as the durable source of truth for the active session, access-grant operation ID, selected target package identifiers for that active session, timer duration, elapsed-realtime deadline, boot count, and last known side-effect result.
- Use DataStore only for the small configured-duration preference and other simple preferences.
- Keep all Room/DataStore types and APIs in the data layer. Application code consumes an app-owned repository interface; domain timer and focus rules remain pure Kotlin.
- Do not persist the full launcher catalog, app labels/icons, foreground event history, or diagnostic event log.
- Persist selected package identifiers only for the active user-started session; delete them on explicit Stop or session reset. This is authorized only within the narrow active-session amendment to DEC-026. Delete the identifiers on explicit Stop/session reset.

The product owner approved Room for the durable Focus-session record, DataStore for small preferences, and the narrowly scoped persistence of selected package identifiers for the active session on 31 December 2026. ADR-0011 subsequently approved SQLCipher + Android Keystore and no-backup safeguards for prototype implementation. The repository, transaction, and lifecycle wiring is now present; independent security review, device validation, global retention/export decisions and production distribution gates remain open.

## Accepted prototype recovery policy

### 1. Timer clock and reboot identity

- Continue using `SystemClock.elapsedRealtime()` for interval/deadline calculations. It is monotonic and includes deep sleep, but its time base is milliseconds since the current boot.
- Persist the absolute `deadlineElapsedRealtimeMillis`, the configured duration, and the current `Settings.Global.BOOT_COUNT` value when the grant is created. The prototype minSdk is 26; BOOT_COUNT was added in API 24.
- Persist the grant/operation ID and state in the same durable transaction as the deadline. Do not persist a decrementing `remainingSeconds` value as the source of truth.
- Compare an elapsed-realtime deadline only when the saved boot count matches the current boot count. If the boot count cannot be read, differs, or the stored record is invalid, do not compare the two monotonic values.
- Do not use `System.currentTimeMillis()` for same-boot countdowns. Across reboot only, use the persisted wall-clock deadline because the monotonic time base resets; treat detectable rollback or inconsistent checkpoints as fail-closed.

### 2. Process death within the same boot

- Implemented prototype service behavior: use a system-restartable foreground-service lifecycle (`START_STICKY`) for an already user-started active session. This is best-effort only; Android may still delay or omit a restart. Do not create a retry loop, alarm workaround, or hidden restart mechanism.
- When the service process is recreated, load the durable session and revalidate Usage Access, overlay permission, selected targets, foreground observation freshness, and actual overlay attachment/visibility. A stored overlay status is never proof that an overlay is currently attached or visible.
- If the saved boot count matches, restore the original `elapsedRealtime()` deadline and derive remaining time from that same deadline. Never create a new deadline or reset the duration.
- If the service cannot be restarted automatically, the next legitimate app/service start must reconcile the persisted session automatically without requiring a separate Restore button; the UI must show LIMITED/UNKNOWN until platform state is confirmed.
- If the saved deadline is still in the future, restore the same deadline and derive the remaining time from the current elapsed-realtime clock. Never create a new deadline or reset the duration.
- If the deadline has passed, transition the timer to EXPIRED. The controller may request restriction restoration only after a fresh observation and valid target set; the Android adapter must report the actual overlay result. A request is not confirmation.
- If any required capability or observation is missing, stale, failed, or unknown, move to LIMITED/UNKNOWN and do not claim that the target apps are gated.
- If the persisted state is missing, corrupt, inconsistent, or capabilities cannot be re-established, move to LIMITED/UNKNOWN and do not create a fresh grant.

### 3. Reboot and automatic service start

- The prototype includes a narrowly scoped `BOOT_COMPLETED` receiver. It may start the existing `specialUse` foreground service only when a durable record proves that the user had started Focus and recovery is not suppressed. Android may reject the background start; the receiver makes one best-effort attempt and does not use alarms, WorkManager or retry loops. It must not launch an Activity, bypass user controls, or start an idle session. Use `ACTION_BOOT_COMPLETED` after the user's first unlock; do not add `LOCKED_BOOT_COMPLETED` or Direct Boot support.
- The service must immediately publish its ongoing notification, validate its declared `specialUse` type/subtype and required permissions, then reconcile Usage Access, overlay permission, selected targets, foreground observation, and actual overlay state. If any prerequisite fails, publish LIMITED/UNKNOWN and do not claim restriction is active.
- A reboot resets the `elapsedRealtime()` time base. Never compare a prior-boot elapsed-realtime deadline with the new boot. Persist the same grant ID, original duration, wall-clock start/deadline, last observed wall-clock time, prior boot count, and prior elapsed-realtime deadline atomically with the active grant. After reboot, restore only that same grant and calculate remaining time from its original wall-clock deadline; never create a new grant or reset to the configured duration. If the deadline has passed, mark it EXPIRED and request restriction restoration only after fresh platform reconciliation.
- If wall-clock time is earlier than the last durably observed wall-clock value, or the checkpoint is missing, corrupt, inconsistent, or cannot be associated with the same active grant, fail closed: mark the grant INTERRUPTED/UNKNOWN, do not restore temporary access, and return the session to restriction-pending after platform reconciliation. Wall-clock time is not a tamper-proof clock; a clock adjustment that remains later than the last saved observation may not be detectable. Therefore this is best-effort continuity, not a cryptographic guarantee of exact elapsed time. A forward clock jump can expire access early; uncertainty must never create a fresh full-duration grant.
- Same-boot process death uses the original `elapsedRealtime()` deadline and boot identity. Reboot recovery uses the wall-clock deadline only because the monotonic clock resets. Both paths retain the original grant ID and deadline.
- If no session was active, do not start the service. If the user explicitly stopped the session, delete the active grant/session record and selected package identifiers; no recovery is allowed.
- Force-stop, notification Stop, Android Task Manager stop, permission revocation, uninstall, and OEM/system restrictions must not be evaded. Force Stop and Task Manager stop require a fresh explicit Focus start after the user manually opens the app; they do not resume the previous session or grant. Android may withhold boot delivery for a force-stopped package until the user manually launches it. Never use a receiver, alarm, or loop to defeat this state. A manual app launch after Force Stop or Android Task Manager stop must not automatically resume the old service or grant; explain that monitoring stopped and require a fresh explicit Focus start. The old grant is INTERRUPTED and cannot be reused. If Android reports an ordinary system process death without an explicit user/system stop, follow the same-boot or reboot recovery path only after validating the persisted record and current platform capabilities.

### 4. Atomicity and controller ownership

- The Focus Session Controller remains the sole owner of focus/timer transitions and grant creation/revocation.
- A grant ID, ACTIVE state, deadline and boot identity must be durably committed before the application reports temporary access as active. If the write fails, do not publish ACTIVE; attempt to restore the gate and report LIMITED/UNKNOWN.
- Expiry must be persisted idempotently before or as part of issuing the overlay-restoration command. Replayed callbacks must not create another grant or move the deadline.
- On recovery, reconcile persisted intent against current Android observations. Never infer attachment, visibility, permission readiness, or monitoring continuity from the database.
- A future real Quran flow may request this same controller path only after an approved QUALIFIED result and the access-release condition. The verifier must not own persistence, the timer, or overlay operations.

## Privacy, backup and lifecycle requirements

- Persist only package identifiers explicitly selected for the active session under the approved narrow DEC-026 amendment. No full app inventory, labels, icons, app-usage history, or package-level diagnostics may be stored.
- Keep all records app-private and local. No telemetry, analytics, crash reporting, backend, sync, or network transmission.
- Decide backup exclusion, deletion, retention and encryption/key lifecycle under DEC-014 and DEC-015 before storing selected-app identifiers. Room is not encryption.
- Explicit Stop/session reset must delete the active session record and selected target identifiers; preserve only the separately approved duration preference.
- The UI and notification must distinguish ACTIVE, EXPIRED, INTERRUPTED, LIMITED and UNKNOWN. Do not use wording such as “terkunci kembali” until the overlay adapter confirms the result.

## Validation required before ACCEPTED

1. Carry forward the product-owner-approved Room + DataStore direction in ADR-0002; resolve exact dependency versions, schema/migration and transaction strategy before implementation.
2. Verify the approved narrow DEC-026 amendment is honored: persist only active-session target identifiers and delete them on Stop/reset; never persist the full launcher catalog.
3. Resolve DEC-014/015 requirements for encryption, backup exclusion, retention and deletion before persisting selected targets.
4. Unit-test same-boot restoration, deadline already expired, exact deadline boundary, duplicate resume, duplicate grant operation ID, corrupted/missing record, and storage write failure.
5. Test process death at grant creation, after durable commit, during countdown, at expiry, and during overlay restoration.
6. Test same-boot sticky service recreation and reboot receiver behavior on Android 14+ and Android 15+; verify notification visibility, valid `specialUse` declaration, no Activity launch, restoration of the same unexpired grant after reboot with no deadline reset, and explicit fresh-start requirement after Force Stop/Task Manager stop.
7. Test wall-clock changes, deep sleep, permission revocation, stale foreground observations, overlay attach failure and selected-target uninstallation.
8. Run migration/corruption/backup tests and validate local-only data handling.
9. Run GitHub Actions build/lint/unit tests and manual instrumentation where available; separately validate Samsung Galaxy A52 / Android 14 and representative Android/OEM devices. CI does not replace physical-device evidence.

## Product-owner approval record

**31 December 2026 — Product owner approval, revised:** automatic recovery after same-boot process death; automatic Focus service start after reboot when Android permits it; and restoration of the same in-flight temporary-access grant with the accurate remaining time derived from its original deadline. The grant ID and deadline must never be regenerated. A reboot must not reset the timer to its full configured duration. If the original deadline has passed, the grant expires. If persisted state is corrupt or wall-clock rollback is detected, fail closed and do not restore temporary access. This approval does not authorize bypassing Force Stop, explicit Stop, Android Task Manager stop, permission controls, OEM restrictions, or Play policy. The reboot wall-clock method is best-effort because Android does not expose a universally trustworthy offline clock across reboot; undetectable clock changes remain a documented limitation. Prototype implementation is present; CI, encrypted Room instrumentation, storage/migration validation, Android/OEM lifecycle testing, and distribution review remain required before any production claim.

## Sources

- Android save and restore UI state: https://developer.android.com/topic/architecture/saving-states
- Android data layer and local persistence guidance: https://developer.android.com/topic/architecture/data-layer
- Room persistence library: https://developer.android.com/training/data-storage/room
- DataStore guidance: https://developer.android.com/topic/libraries/architecture/datastore
- `SystemClock.elapsedRealtime()` semantics: https://developer.android.com/reference/android/os/SystemClock
- `Settings.Global.BOOT_COUNT` (API 24+): https://developer.android.com/reference/android/provider/Settings.Global#BOOT_COUNT
- Foreground-service background-start restrictions: https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- Android 15 foreground-service boot receiver changes: https://developer.android.com/about/versions/15/behavior-changes-15
