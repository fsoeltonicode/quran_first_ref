# Android Focus — Automatic Device Test Report

## Purpose

The Debug prototype records evidence from actions and Android lifecycle events on the physical device. The user does not fill in a test worksheet. The in-app **Laporan Pengujian Perangkat** screen reads the app-private journal and the JSON export combines that journal with the current diagnostic snapshot.

## Local storage and privacy

- The bounded journal is stored in the application's private files directory using Android AtomicFile.
- The journal keeps at most 300 recent events and counts older events that were displaced.
- Writes are synchronous and atomic so an event already committed to disk can survive process death or reboot.
- There is no telemetry, server upload, analytics, cloud sync, or remote crash reporting.
- Event details are package-free summaries. Selected package names, foreground package names, app usage history, audio, transcripts, and device serial/hardware identifiers are not exported.
- The report includes device manufacturer/model, Android release/API level, security patch, app version/build type, target/min SDK, and Git commit.

## Events recorded

- Application process start and the latest Android-reported previous process exit category (where ApplicationExitInfo is available).
- Focus service creation, service command category, session start, stop request/confirmation, and service onDestroy callback.
- Boot completed broadcast, boot recovery admission decision, checkpoint restore result, and whether monitoring resumed.
- Debug-only temporary access timer start and expiry.
- Coordinator-observed permission refresh, target picker outcome, foreground probe, overlay actions, and user start/stop requests.

The journal does not claim to observe events Android does not deliver. In particular, absence of onDestroy is not proof of process death; a missing BOOT_COMPLETED event is not proof no reboot occurred; and Android's USER_REQUESTED exit reason is reported as a category, not a precise UI action. Force Stop and Task Manager Stop remain OS controls and are never bypassed.

## Report interpretation

- NOT_RUN / NOT_OBSERVED means the journal has no evidence for that scenario.
- OBSERVED means the corresponding event occurred; it is not automatically a PASS.
- RESTORED / EXPIRED / NOT_RESUMED are literal recovery outcomes reported by the service.
- A physical-device scenario must be judged against its expected behavior and the event sequence. The report deliberately avoids converting incomplete evidence into a PASS.

## Physical-device test sequence

1. Install the APK from the successful GitHub Actions run and confirm its commit matches the report's Git commit.
2. Open the report screen once to verify device/build metadata and journal storage status.
3. Grant Usage Access, overlay, and notification permission only as prompted for the prototype.
4. Select a test app, start a short Focus session, switch between the selected app and Quran First, and stop the session normally.
5. Reopen the report screen and verify service/session events are present.
6. Start another session and test ordinary process recovery using a controlled system process kill that is not Force Stop. Inspect the next report after relaunch/recovery.
7. Start a session and perform a normal device reboot. After unlock, inspect whether BOOT_COMPLETED was received and whether the same checkpoint was restored, expired, or rejected.
8. Separately test Force Stop and, if supported by the device, Task Manager Stop. Relaunch manually and verify the old grant is not automatically resumed.
9. Export the JSON report after each major test group and retain the file as evidence.

## Limitations

- The journal is bounded, not an unlimited forensic log.
- The app cannot reliably identify every OEM-specific process-kill cause.
- A callback is recorded only when Android invokes the corresponding receiver/service/application code.
- The report is diagnostic evidence, not a security attestation or proof that the screen barrier cannot be bypassed.
- Successful CI build/unit tests and this on-device report are separate evidence categories.
- Prototype validation is not production approval.
