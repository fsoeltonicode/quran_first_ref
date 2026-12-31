# Android Focus Prototype — Feasibility Results & Handoff

**Decision:** Prototype exit accepted  
**Final prototype:** v0.3.2 / versionCode 14  
**Branch:** `feat/android-focus-prototype`  
**Implementation commit:** `4949cc483cacf29fbe7bb1d8db850def10663ba8`  
**Documentation closeout commit:** `04ff09a79e49f18ffdbfb79b7fd957bc0a1c8e27`  
**CI:** [GitHub Actions #412 — success](https://github.com/fsoeltonicode/quran_first/actions/runs/52941213602)  
**Artifact:** [quran-first-debug-412](https://github.com/fsoeltonicode/quran_first/actions/runs/52941213602/artifacts/18319014254)

## 1. Executive decision

The Android Focus prototype has demonstrated that its core approach can be implemented in Quran First and operate on a physical reference device. The product owner has accepted the prototype outcome and selected v0.3.2 as the final prototype version.

This is a **PROCEED for architecture learning and a controlled production-integration design**, not a blanket approval to ship the Focus mechanism to all Android users or to distribute it through Google Play. The current evidence is one owner-tested Samsung Galaxy A52 running Android 14, plus automated CI. Device/OEM coverage, Play policy, and production safeguards remain separate gates.

## 2. What the prototype demonstrates

| Method / capability | Evidence and conclusion |
|---|---|
| User-selected launcher apps | Implemented scoped ACTION_MAIN + CATEGORY_LAUNCHER catalog and multi-select; owner reports Instagram and TikTok selection works on the reference device. |
| Foreground observation | UsageStatsManager-based selected-target observation is implemented; overlay behavior observed on the reference device. |
| Screen-level barrier | TYPE_APPLICATION_OVERLAY attaches for selected targets and is removed when leaving them, as manually observed by the owner. |
| Runtime overlay lifecycle | Device diagnostic export records five ATTACHED / DRAW_CONFIRMED / NOT_ATTACHED cycles. DRAW_CONFIRMED is app-level frame evidence, not compositor attestation. |
| Session stop | Normal stop reported and recorded as STOPPED with active checkpoint cleared. |
| Session/process recovery | Implemented with encrypted Room checkpoint and same-grant deadline preservation; owner reports recovery works in device testing. |
| Reboot recovery | Guarded post-unlock BOOT_COMPLETED recovery path is implemented; owner reports reboot recovery works on the reference device. |
| Explicit stop safety | Force Stop, Task Manager Stop and explicit Stop are designed to suppress recovery and require a fresh explicit start. |
| Privacy | Selected target IDs are stored only for the active session in encrypted local storage; full launcher catalog and app-by-app usage history are not persisted/exported/transmitted. Diagnostics are local and minimized. |
| Automated validation | CI #412 passed architecture/privacy gates, lint, JVM unit tests, debug APK build, checksum/metadata and artifact upload. Optional Compose instrumentation was skipped. |

## 3. Reference-device observation

The sanitized report supplied during this work identifies:
- Samsung SM-A525F / Galaxy A52
- Android 14 / API 34
- Usage Access and Display over other apps granted
- Two selected target apps; package identities intentionally omitted from diagnostics

The owner separately confirmed that Instagram and TikTok each displayed the overlay while Focus was active, and the overlay disappeared after leaving the target. The owner also confirmed successful session and reboot recovery during hands-on testing.

Evidence distinction:
- The JSON export supports the recorded overlay lifecycle and normal-stop observations.
- The JSON export's `foregroundProbeOutcome` and `pickerOutcome` fields remain `NOT_TESTED`; because package identities are deliberately omitted, the JSON does not independently identify Instagram or TikTok.
- Process/session and reboot recovery success is recorded as owner-reported physical-device validation, not as a machine-verified conclusion from that JSON export.
- Optional emulator Compose instrumentation was skipped; it is not counted as a pass.

## 4. Technical method suitable for reuse

The following are the reusable design findings for Quran First's integrated app:

1. Keep Usage Access and overlay APIs behind narrow Android platform adapters.
2. Use UsageStatsManager for selected-target foreground observations, with stale/missing/incomplete event data treated as UNKNOWN rather than proof of no target.
3. Use TYPE_APPLICATION_OVERLAY as a best-effort screen-level barrier, with separate requested/attached/draw-confirmed/removed/unknown states.
4. Keep Focus state transitions and temporary-access grants owned by the Focus Session Controller; do not let UI or Quran verification code manipulate overlays or grants directly.
5. Persist only explicitly selected target package IDs for the active session, in encrypted app-private storage. Never retain the full launcher catalog or an app-by-app usage history.
6. Preserve the same session/grant identity and original deadline across recovery; never reset a timer to a fresh duration during recovery.
7. Treat reboot recovery as best-effort under Android/OEM lifecycle rules. Respect Force Stop, Task Manager Stop, explicit Stop, permission revocation and system controls.
8. Keep diagnostics local, minimized and free of package identifiers or usage timelines.

These are findings from the prototype, not permission to copy its source tree wholesale into `main`.

## 5. Limitations and remaining gates

| Gate | Current position | Required before production/distribution |
|---|---|---|
| Android/OEM compatibility | One reference device owner-tested | Representative Samsung, Xiaomi/Redmi, OPPO, vivo, realme and Android API matrix |
| Background execution | Prototype FGS/recovery path works in reported reference-device tests | Validate service type, notification, boot restrictions, battery management and OEM policies across matrix |
| Overlay/system interaction | Selected-app overlay behavior observed | Validate touch behavior, navigation, system dialogs, target-content flash and failure states across matrix |
| Session/timer integrity | Same-grant persistence/recovery implemented; owner reports recovery works | Automated and physical validation for expiry, clock changes, corrupted/missing checkpoint, process death, Force Stop, Task Manager Stop and notification Stop |
| Privacy/security | Local-only architecture and minimized diagnostics implemented | Review encryption/key lifecycle, backup exclusion, deletion, logs, exported report and data flows for integrated app |
| Google Play | Not approved by this prototype | Written policy assessment for special permissions, package visibility, foreground-service type/declaration and actual core use case |
| Product integration | Not yet integrated into production app | Owner-approved ADR/contract mapping, integration plan, regression suite and release review |

The overlay is not OS-level app suspension and is not an unbypassable lock. Android navigation, system UI, permission revocation, Force Stop and uninstall remain available to the user/system.

## 6. Production integration guidance

When the product owner authorizes Focus integration into the main Quran First application:

- Start from the current `main` architecture and product requirements; do not copy the prototype source tree wholesale.
- Promote only the reviewed domain contracts, state transitions, platform-adapter boundaries, persistence rules, privacy constraints and tests.
- Keep Focus Session Controller as the sole owner of Focus/timer transitions.
- Keep Quran verification isolated: the verifier returns a structured assessment and never manipulates overlays or access grants.
- Keep all user data local. No telemetry, analytics, remote diagnostics, user sync or backend user profile.
- Retain truthful LIMITED / UNKNOWN / FAILED states; do not promise an unbypassable restriction.
- Complete the device/OEM, privacy/security and Play-policy gates before production release.

## 7. Final prototype record

The product owner has accepted v0.3.2 / versionCode 14 as the final Android Focus prototype version. No version bump is required for this closeout. The final APK remains the artifact from CI #412; this documentation-only closeout does not create a replacement APK.

The branch `feat/android-focus-prototype` remains isolated. No merge to `main` is authorized or performed by this closeout.
