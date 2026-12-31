# Quran First — Local Diagnostic Recorder Specification

**Status:** Product behavior approved by the product owner on 31 December 2026; implementation is incremental and not yet complete.  
**Scope:** Local Android diagnostic capture and user feedback for recitation evaluation.  
**Privacy baseline:** All diagnostic data remains on the device until the user explicitly exports a report.

## 1. Product behavior

- Start a diagnostic app-process session automatically whenever Quran First's Android process starts. There is no Start Recording button.
- Record the app's own lifecycle transitions, bounded technical events, startup timing, relevant permission/runtime outcomes, and errors from instrumented application flows.
- Persist events across ordinary app restarts and make the latest bounded history available in one local JSON report.
- The user explicitly chooses when and where to save/export the report. Quran First does not upload it or send it to ChatGPT.
- If a prior process has no reliable shutdown marker, record that the previous process ended without an observed shutdown. Do not label it a crash unless an uncaught exception was captured.
- The diagnostic recorder must never interfere with Quran reading, audio capture, Focus state, progress, or app startup if the journal cannot be written.

## 2. Privacy and data minimization

The recorder must not collect or export:
- raw microphone audio, audio buffers, transcripts, recognized words, phonemes, embeddings, voiceprints, or model tensors;
- screen contents, typed text, passwords, or arbitrary user notes;
- selected-app package identifiers, launcher labels/icons, foreground-app identifiers, or third-party app usage history;
- exception messages or stack traces;
- device serial numbers, hardware IDs, advertising IDs, location, or account identifiers.

Allowed fields are limited to app/build version and commit, Android version, coarse device model/manufacturer, permission state, fixed event codes/statuses, short sanitized technical descriptions, process memory snapshot, startup timing, and pseudonymous app/recitation session IDs.

The recorder uses app-private no-backup storage. Its bounded journal rotates at 512 KiB and retains at most the current and immediately previous journal file. This is local technical diagnostics, not a historical record of other app usage.

## 3. Event categories

| Category | Examples |
|---|---|
| Process lifecycle | process started; previous process ended without a reliable shutdown marker |
| App lifecycle | app entered foreground/background |
| Startup performance | elapsed time from process start to first MainActivity creation |
| Memory pressure | Android low-memory / trim-memory callbacks |
| Runtime and permission | Focus runtime state and capability refresh outcomes |
| Error handling | uncaught exception class only; no message or stack trace |
| Feature diagnostics | fixed outcome events from Focus and future local Tilawa flows |
| User feedback | one explicit rating associated with a completed recitation session |

No event should contain user-entered free text or identifiers of other applications.

## 4. Recitation-session feedback

When a Tilawa session UI is implemented, show a short rating prompt after each completed session. The choices are:

- ACCURATE
- PARTIALLY_ACCURATE
- INACCURATE
- UNABLE_TO_ASSESS
- TECHNICAL_ISSUE

Store the rating locally with the completed recitation session ID and app session ID. A rating is the user's subjective assessment of the result, not a verified ground-truth label and not a production qualification decision. It must never directly change Quran progress or Focus access.

The application-level recording hook and enum are present. The actual prompt is not yet wired because the current APK's Tilawa reading/session UI is still marked NOT_IMPLEMENTED. Do not show a disconnected or misleading feedback prompt before a real session exists.

## 5. Export format

- One JSON file, quran-first-diagnostic-report.json, saved through Android's document picker.
- Report schema version 3.
- Include app/build/device metadata, permission and Focus test summary, bounded event history, app/recitation session correlation IDs, and a process memory snapshot at export time.
- The report is user-selected output. No network transmission is performed.

## 6. Implementation status and remaining work

### Implemented in this increment
- Automatic app-process recorder initialization.
- App foreground/background lifecycle events.
- Previous-process termination marked UNKNOWN unless an uncaught exception was observed.
- Best-effort uncaught exception event with exception class only.
- Local bounded journal in app-private no-backup storage.
- Existing Focus diagnostic events forwarded to the persistent journal.
- MainActivity creation latency and process memory at report export.
- Report schema v3 with session correlation.
- Local recording hook and enum for recitation-session feedback.

### Not yet implemented
- A visible post-Tilawa-session feedback prompt; it depends on the actual Tilawa session UI.
- Fine-grained screen/navigation and button timing across all future screens.
- CPU, battery, thermal, frame/jank, and continuous memory sampling.
- A dedicated diagnostic dashboard and ZIP bundle. The current export is one JSON file.
- Full native audio-capture lifecycle diagnostics; microphone capture is not yet wired to the UI.
- Physical-device verification of crash persistence, journal rotation, and export on the supported OEM/API matrix.

A successful Android CI build is source/build evidence only. It does not prove real-device diagnostic completeness or recitation accuracy.
