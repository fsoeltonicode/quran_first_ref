# ADR-0009: Android Focus Temporary-Access Timer

- **Status:** ACCEPTED FOR ANDROID DEVICE-FEASIBILITY PROTOTYPE — product-owner approval recorded 30 December 2026; durable recovery is implemented under ADR-0010/0011, with CI/device validation and production gates still open
- **Date:** 30 December 2026
- **Decision owner:** Product owner + Android platform lead
- **Scope:** Configure, start, display, reconcile and expire the temporary-access timer in the Android Focus prototype.
- **Related decisions:** DEC-003, DEC-004, DEC-005, DEC-014, DEC-017; ADR-0002 and ADR-0005

## Context

The Android Focus runtime and overlay behavior have been exercised on a physical Samsung Galaxy A52 / Android 14. The remaining Focus prototype capability is the temporary-access timer. The timer must not begin merely because an activity is submitted or a verification result is produced. It may begin only after the Focus Session Controller establishes the applicable access-release condition.

The prototype does not yet contain the Quran reading and verification flow. A clearly identified debug-only simulation is therefore required to exercise the post-qualification timer path without pretending that a Quran activity was verified.

## Decision

### Duration policy

- Available durations are **5, 10, 15 and 30 minutes**.
- The default is **15 minutes**.
- The user may change the configured duration only while the Focus session is stopped and no access timer is active.
- The timer has no pause or extension action in this prototype.
- A later, genuinely qualified activity may start a new timer after the prior timer has expired and the release condition is re-established.

### Start condition

The Focus Session Controller is the sole owner of the timer and focus-state transitions. The Android service may request a timer start, but it cannot decide that access has been released.

For this bounded prototype, the controller accepts a timer start only when all of the following are true:

1. the user-started Focus session is RUNNING;
2. the latest controller state is FOCUSING, not GATE_REQUIRED, so a selected target is not currently known to be foregrounded;
3. the app-owned overlay state is confirmed as NOT_ATTACHED; and
4. the current Usage Access and overlay capabilities are still available when the Android service handles the request.

If a selected app is still foregrounded and its overlay is attached, the test action is rejected. The user returns to Quran First; the foreground monitor must observe the non-target transition and the Android adapter must confirm overlay removal before a timer can start. A missing or unknown overlay signal is not a successful release.

The real Quran activity orchestrator will call the same controller/service path only after a QUALIFIED outcome and the applicable release condition have been established. The verifier itself must never start the timer or control overlays.

### Clock and expiry

- Use Android `SystemClock.elapsedRealtime()` as the monotonic time source for the Android adapter. Domain timer logic receives the elapsed-realtime value as an argument and does not import Android classes.
- The deadline represents elapsed access time, including time when the user is not actively using a selected app.
- The existing user-visible foreground service reconciles the deadline during its normal one-second monitor cycle. A delayed callback never extends the deadline: the next reconciliation uses the current monotonic clock.
- At expiry, the controller returns the Focus state to FOCUSING. If a selected app was most recently observed in the foreground during temporary access, it requests the overlay again; otherwise the next selected-target foreground observation requests it.
- UI and notification status must distinguish ACTIVE, EXPIRED, INTERRUPTED and IDLE. A requested overlay is never described as confirmed until the Android adapter reports its app-level attach result.

### Process and reboot boundary

The `FocusAccessTimer` domain object remains an in-memory deterministic timer. ADR-0010 now connects it to the Room-backed active-session repository: the original grant ID, monotonic deadline, wall-clock deadline and boot identity are durably checkpointed. ADR-0011 supplies SQLCipher/Android Keystore and backup exclusion. CI, key-loss/corruption tests, Android/OEM lifecycle validation and production privacy/security gates remain open.

Approved target behavior:
- Same-boot process recreation restores the **same grant ID and original `elapsedRealtime()` deadline**. Remaining time is recalculated from that deadline; it is never reset to the configured duration.
- After reboot, the old monotonic time base is invalid. Recovery uses the persisted original wall-clock deadline and boot identity to restore the same grant with reduced remaining time. It never creates a new grant.
- If the original deadline has passed, the grant is EXPIRED. If the checkpoint is missing/corrupt/inconsistent, or wall time is earlier than the last durably observed wall time, fail closed and do not restore temporary access.
- Wall-clock time is not tamper-proof across reboot. A clock adjustment that remains later than the last persisted observation may not be detectable; reboot recovery is therefore best-effort, not a security guarantee of exact elapsed time. Forward clock changes may expire access early.
- A manual Force Stop must never be bypassed. Android may suppress automatic startup until the user manually launches Quran First. A later manual launch may reconcile only the original unexpired grant if no explicit Stop was recorded.
- Explicit in-app/notification Stop deletes the active session/grant record and selected target identifiers. Task Manager stop, permission revocation and OEM/system controls are never evaded.

The prototype now includes durable checkpoint writes, `START_STICKY` process recovery and a guarded post-unlock boot receiver. Same-grant recovery is covered by new JVM tests and a Room repository instrumentation test, but these tests have not yet been confirmed by CI. Physical process-death/reboot/Force Stop/Task Manager/OEM validation and production distribution approval remain open; do not claim production reliability.

### Debug test entry point

Until the Quran reading/verifier flow exists, the debug build may expose a button labelled as a **simulation** of a qualified activity. It exercises the same conservative access-release and timer path but is not evidence of Quran verification. It must not be present or callable as a qualification shortcut in a production variant, must not update Quran progress, and must not be represented as a real reading result.

## Consequences

- The timer is deterministic and independently unit-testable.
- This timer ADR does not itself select persistence dependencies; the separate ADR-0011 decision introduces Room, SQLCipher, DataStore and the existing Android Keystore APIs for the prototype. No network path, telemetry, analytics or backend is introduced.
- Overlay behavior remains owned by the existing Focus Session Controller and Android platform adapter.
- Physical-device tests are still required for countdown visibility, background time passage, expiry while a target app is foregrounded, expiry while no target app is open, service interruption, permission loss and OEM scheduling behavior.
- This ADR does not close Google Play policy review or make the overlay an OS-enforced app lock.
