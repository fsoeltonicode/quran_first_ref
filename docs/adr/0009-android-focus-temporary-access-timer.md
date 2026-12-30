# ADR-0009: Android Focus Temporary-Access Timer

- **Status:** ACCEPTED FOR ANDROID DEVICE-FEASIBILITY PROTOTYPE — product-owner approval recorded 30 December 2026; persistent recovery and production use remain gated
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

The current prototype does **not** persist timer deadlines. ADR-0002 remains PROPOSED and ADR-0005 does not authorize Room, DataStore, another persistence library, boot receivers, or automatic service restart.

Consequently:
- the timer deadline and configured duration preference exist only in the current app process and user-started service; after process recreation the duration returns to the 15-minute default unless the user changes it again;
- process termination, force-stop or reboot does not restore a timer or silently create a new duration;
- after process loss, Quran First must not claim that the old temporary access is still active or that focus restriction has been restored;
- a new session requires an explicit user action and fresh capability/overlay reconciliation; and
- persistent deadline and process/reboot recovery remain future work requiring the persistence ADR and lifecycle/policy review.

This is an explicit prototype limitation, not a claim of recovery.

### Debug test entry point

Until the Quran reading/verifier flow exists, the debug build may expose a button labelled as a **simulation** of a qualified activity. It exercises the same conservative access-release and timer path but is not evidence of Quran verification. It must not be present or callable as a qualification shortcut in a production variant, must not update Quran progress, and must not be represented as a real reading result.

## Consequences

- The timer is deterministic and independently unit-testable.
- No new library, database, permission, Android component, service type, network path, telemetry, analytics or backend is introduced.
- Overlay behavior remains owned by the existing Focus Session Controller and Android platform adapter.
- Physical-device tests are still required for countdown visibility, background time passage, expiry while a target app is foregrounded, expiry while no target app is open, service interruption, permission loss and OEM scheduling behavior.
- This ADR does not close Google Play policy review or make the overlay an OS-enforced app lock.
