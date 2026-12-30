# ADR-0005: Android Focus Runtime and Session Lifecycle

- **Status:** APPROVED FOR DEVICE PROTOTYPE ONLY — product-owner approval recorded 27 December 2026; Google Play distribution and production runtime remain BLOCKED pending policy and device evidence
- **Date:** 27 December 2026
- **Decision owner:** Product owner + Android platform lead
- **Scope:** Keep an explicitly started focus session independent of the launcher Activity; evaluate a compliant Android execution model for foreground observation and overlay lifecycle.
- **Related decisions:** DEC-001, DEC-003, DEC-004, DEC-005, DEC-014, DEC-017

## Context

The current capability prototype owns the manual test overlay from `MainActivity`. Its cleanup in Activity destruction is correct for that test, but it is not the desired lifecycle for a real focus session. A user swiping Quran First from Recent Apps should not silently cancel an active session.

The product requirement is narrower than an unkillable lock:
- A session explicitly started by the user should not depend on the launcher Activity remaining alive.
- Removing the app's Recent Apps task should not, by itself, be interpreted as a user-authorized session stop.
- The session must remain user-visible and controllable through Android's notification/system controls.
- Force-stop, OS process termination, permission revocation, uninstall, reboot, and OEM power management remain legitimate interruption paths. Quran First must not evade these controls or promise an unbypassable barrier.
- If runtime or overlay state cannot be re-established after interruption, show LIMITED/UNKNOWN and do not issue a fresh access grant or claim that restriction is active.

Earlier owner-reported device observations cover selected-app overlay behavior on one Samsung device. The current branch now implements a foreground service, same-boot sticky recovery and a best-effort post-unlock reboot receiver; these new lifecycle paths have not yet been validated on a physical device or across OEMs. Google Play foreground-service eligibility remains unapproved.

## Options considered

| Option | Benefits | Limitations / risks | Assessment |
|---|---|---|---|
| Activity-owned polling and overlay | Small and simple; no ongoing notification | Stops with Activity/process lifecycle; fails the desired Recent Apps behavior | Reject for an active focus session |
| Started foreground service with ongoing notification; Activity binds or observes state | Explicit, user-visible runtime can outlive the launcher Activity/task; service can own monitor/overlay adapter lifecycle | Requires a valid foreground-service type and permissions; Android 14+ type enforcement; background-start restrictions; notification and Task Manager stop controls; OEM/process interruption still possible; Play declaration/review may reject the use case | Candidate for a tightly scoped feasibility prototype only |
| WorkManager periodic work | Appropriate for deferrable, persistent work | Not suitable for near-real-time foreground app detection or immediate overlay display | Reject as the foreground monitor |
| AccessibilityService | Can observe UI/window events | Highly sensitive capability and Play policy constraints; not justified as a shortcut to continuous monitoring; risks exceeding product scope | Do not use for this purpose |
| No persistent monitor; observe only while Quran First is visible | Lowest background/privacy/policy burden | Cannot reliably show a gate when a selected app is opened after Quran First leaves foreground | Safe fallback if no compliant execution model is approved |

## Approved prototype direction (bounded scope)

1. Introduce a platform-neutral Focus Session Controller as the sole owner of focus state transitions. It must not be owned by an Activity or overlay view.
2. Keep the controller/domain state machine pure Kotlin. Android service, UsageStats access, capability checks, notification, and overlay windows remain platform adapters.
3. Evaluate a user-started foreground service as the candidate runtime. Start it only from an explicit user action while Quran First is visible. It must show a truthful ongoing notification with a clear stop action.
4. For this side-loaded feasibility build only, declare `specialUse` with an explicit subtype because no standard type currently describes the focus-session monitor. Android documentation says the use case must be valid, not covered by another type, described in the manifest, and is reviewed by Google Play. This declaration is not Play approval. Do not ship continuous monitoring until the exact use case receives the required Play policy assessment/declaration outcome. If no valid type and distribution path exist, use the visible-only fallback.
5. Treat Recent Apps task removal separately from force-stop. A task removal must not call the product-level Stop Session action. Test actual behavior on Samsung Android 14. Do not attempt to restart a service after force-stop or bypass Android's user/system stop controls.
6. Persisted focus intent, deadlines, and grant identity follow ADR-0010 and accepted ADR-0011 for the device-feasibility prototype. This amendment does not approve production use or close privacy/security and device validation gates.
7. On process recreation or service restart, reconcile actual Usage Access, overlay permission, current foreground observation freshness, and overlay attachment/visibility before resuming. Stored intent alone is not proof of an attached/visible overlay. Any ambiguous state becomes LIMITED/UNKNOWN.
8. The Focus Session Controller alone may decide overlay requests and access/timer transitions. The Quran verifier must return a structured result only and must never control the service, overlay, timer, or access grant.

## Required lifecycle contract

- **Activity recreated / configuration change:** active session remains owned by the runtime/controller, not by the Activity.
- **Recent Apps task swiped away:** must not be treated as an explicit Stop Session action; verify service behavior and notification continuity.
- **User stops from notification or Android's active-app/task manager controls:** stop gracefully, remove overlay, and mark the session stopped/limited without trying to evade the user's choice.
- **Process killed by Android/OEM:** do not assume callbacks ran. On next legitimate service/app start, reconcile platform state; never infer success from missing overlay.
- **Force-stop:** do not auto-restart. On next manual app launch, explain that monitoring was stopped and require explicit user restart.
- **Permission revoked:** stop claiming active restriction; move to LIMITED/UNKNOWN and remove any owned overlay where possible.
- **Device reboot:** a narrowly scoped `BOOT_COMPLETED` recovery attempt is implemented under ADR-0010 for the device prototype only. Android may reject the `specialUse` foreground-service start. No Direct Boot, retry loop, or policy bypass is authorized.
- **Overlay attach/remove failure or stale foreground observation:** preserve UNKNOWN/FAILED; no timer/access release based on an unconfirmed operation.

## ADR-0010 lifecycle amendment — accepted for device prototype

The product owner approved automatic same-boot process recovery and automatic Focus-service start after reboot under [ADR-0010](0010-focus-session-persistence-and-recovery.md) and DEC-028. The prototype now uses `START_STICKY` and a guarded post-unlock boot receiver. Recovery is best-effort and must not bypass Force Stop, explicit Stop, Android Task Manager stop, or system/OEM controls. Independent privacy/security review, Android/OEM lifecycle evidence, and distribution gates remain open. The revised DEC-028 product behavior and ADR-0010 recovery design are accepted for the Android device-feasibility prototype: restore the same unexpired grant from its original deadline after reboot; never reset the duration or create a new grant. Prototype implementation is present, while CI, device/OEM, independent privacy/security, and distribution validation remain open. The accepted prototype decision is not production approval.

## Security, privacy, and user experience constraints

- No AccessibilityService, exact-alarm workaround, repeated service restarts, hidden polling, or overlay behavior intended to evade Android controls.
- No full installed-app inventory. Observe only the minimum event data needed for user-selected target apps; do not retain a usage timeline.
- Do not log or transmit package names, foreground observations, session history, or user-linked diagnostics.
- The ongoing notification must accurately describe the active focus session and provide an explicit stop action.
- Overlay remains a best-effort screen-level barrier below protected system UI; it is not OS package suspension or an unbypassable lock.

## Validation required before production / Play distribution

1. Verify current Android foreground-service type and start restrictions for the app's target SDK, including Android 14 and newer.
2. Obtain a documented Google Play policy assessment for the exact foreground-service purpose and declaration. A local prototype build is not policy approval.
3. On Samsung Galaxy A52 / Android 14, test: start from visible Activity; swipe task from Recent Apps; verify notification and session continue; open selected test apps; verify observation and overlay; stop from notification; revoke permissions; enable battery saver; simulate process death; test force-stop separately.
4. Record event-to-overlay latency (p50/p90/p95/max), missed events, overlay attach/visibility outcomes, notification behavior, battery impact, and UNKNOWN/FAILED recovery.
5. Add deterministic domain tests for idempotent start/stop, task removal not meaning stop, duplicate events, stale observations, interruption, and no access grant on uncertain state.
6. Add Android adapter/instrumented tests for service lifecycle, task removal, process recreation, permission revocation, notification stop, and overlay cleanup.
7. Demonstrate that no user-linked data leaves the device; no diagnostics or package names may be uploaded to CI.
8. Obtain product-owner approval of service UX, notification copy, stop semantics, and the fallback if continuous monitoring is not policy-compliant.

## Owner approval record

**27 December 2026 — Product owner approved** the original bounded device-prototype direction: user-started session, launcher Activity-independent runtime, a clear ongoing notification with Stop action, Recent Apps task removal does not issue Stop Session, and Android/system stop controls remain available. At that date, reboot recovery and persistence technology were not approved. The later, narrower ADR-0010 amendment recorded above supersedes that original limitation only for same-grant process/reboot recovery in the device-feasibility prototype; it does not approve production use or an unbypassable restriction.

## Consequences

If the feasibility and policy gates pass, focus sessions can be architected independently of the launcher Activity, and Recent Apps task-removal behavior can be validated as a separate lifecycle event. The approved prototype does not guarantee survival after force-stop, OS/OEM termination, reboot, or policy changes.

If the foreground-service path is not valid or reliable, Quran First must not silently switch to AccessibilityService or another workaround. The supported product behavior must be reduced to the visible-only fallback or the product's focus-control promise must be revised.

## References

- Android foreground services overview: https://developer.android.com/develop/background-work/services/fgs
- Android foreground-service types (Android 14+): https://developer.android.com/develop/background-work/services/fgs/service-types
- Android 14 foreground-service type requirements: https://developer.android.com/about/versions/14/changes/fgs-types-required
- Android background-start restrictions: https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- Android background tasks overview: https://developer.android.com/develop/background-work/background-tasks
- UsageStatsManager: https://developer.android.com/reference/android/app/usage/UsageStatsManager
- Google Play foreground-service requirements: https://support.google.com/googleplay/android-developer/answer/13392821?hl=en
