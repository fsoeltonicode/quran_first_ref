# Quran First

Quran First is a personal self-discipline app that helps users build a consistent Quran habit while managing access to distracting apps they choose.

The product has two connected responsibilities:

- **Focus control:** while a Quran task is pending, Quran First attempts to show a Blocking Overlay when a selected app is opened. After a qualifying Quran activity, the overlay is hidden for a user-configured access period and shown again when that period ends. This is a best-effort screen-level barrier, not operating-system suspension of other apps.
- **Progress visibility:** Quran First records completed activities and gives the user a simple view of their tilawah and memorization progress over time.

## The product loop

1. The user chooses which apps should be restricted.
2. The user sets how long those apps may be accessed after a Quran activity satisfies the approved qualification policy.
3. When a selected app is detected in the foreground while a Quran task is pending, Quran First attempts to display a Blocking Overlay.
4. The user completes tilawah or a memorization submission. Audio verification is intended to run locally and remains separate from focus control.
5. A qualified Quran activity is recorded. It does not by itself prove temporary access is available.
6. The Focus Controller evaluates the applicable access-release condition. When a selected app is foregrounded, any overlay confirmed visible during the current pending-focus session must be removed and pass the documented app-state checks. If no overlay was ever confirmed visible in that session while a selected app is foregrounded, access remains limited/unknown and the timer does not start. If no selected app is foregrounded, the controller must confirm no overlay is attached or scheduled and required capabilities remain ready.
7. The persisted access timer starts only after the applicable release condition is confirmed. If the condition is failed or unknown, no active countdown is shown.
8. When the configured access duration expires, Quran First attempts to restore the overlay on a selected app already in the foreground or at the next detected opening.
9. Activity history and verified progress are updated from the Quran activity outcome, not from overlay operations.

## Progress and reports

The initial product should help users see their own activity without becoming a complex analytics platform:

- a record of completed tilawah and memorization activities;
- activity history with dates and verification outcomes; and
- simple daily and weekly progress summaries.

Exact metrics and report presentation remain open decisions.

## Product guardrails

- The initial audience is adults using their own personal devices.
- Quran recitation verification initially targets Hafs 'an 'Asim.
- Audio processing and AI inference are intended to run on-device. Quran audio is not uploaded for cloud inference.
- The Android-first prototype evaluates Usage Access and Display over other apps as candidate mechanisms only. Their foreground reliability, background execution model and Google Play distribution suitability have not yet been proven. This does not disable or suspend the selected app.
- App restriction is best-effort. Direct notification actions that do not open the selected app, critical Android system screens, permission revocation, stopping the app, or device behavior may limit the overlay. Quran First must not promise an absolute or unbypassable lock.
- Android is prioritized for the first implementation; iOS remains a possible later platform. Android app-restriction feasibility must be proven before release commitment.

## Documentation

| Document | Purpose | Status |
|---|---|---|
| [01 — Product Vision](docs/01-product-vision.md) | Product purpose, focus-control loop, progress visibility, scope and guardrails | Working baseline |
| [02 — User Flow](docs/02-user-flow.md) | Setup, Quran activity, access-release and progress journeys | Working baseline |
| [03 — Product Requirements](docs/03-product-requirements.md) | Testable product, permission, activity, focus, progress and privacy requirements | Working baseline |
| [04 — Android Platform Assessment](docs/04-android-first-platform-assessment.md) | Android capabilities, policy risks, platform constraints and feasibility gates | Prototype required |
| [05 — Technical Architecture](docs/05-technical-architecture.md) | Modular-monolith architecture, component boundaries, state machine and data flows | Architecture direction |
| [06 — Quran Data & Progress](docs/06-quran-data-progress-specification.md) | MSI Usmani content identity, passage mapping, history and progress rules | Rights/data gates open |
| [07 — AI Recitation Verification](docs/07-ai-recitation-verification-specification.md) | On-device recitation evaluation, model candidates, privacy and validation | No production model approved |
| [08 — UI/UX Specification](docs/08-ui-ux-specification.md) | Screens, interactions, accessibility and honest operational states | Functional specification |
| [09 — Data & Privacy](docs/09-data-privacy-specification.md) | Data inventory, local processing, storage, user rights and compliance gates | Privacy baseline |
| [10 — Testing & Release Plan](docs/10-testing-release-plan.md) | Test strategy, device coverage, AI validation, release gates and rollout | Release plan |
| [Architecture Standard](docs/05-technical-architecture.md) | Normative architecture, component boundaries, dependency rules and ADR governance | Mandatory for all implementation |
| [Decision Register](docs/DECISION-REGISTER.md) | Source of truth for open decisions, owners, evidence and gates | Working register |
| [Android Feasibility Prototype](docs/PROTOTYPE-ANDROID-FEASIBILITY.md) | Experimental plan for app selection, Usage Access, overlay and background limits | Prototype specification |
| [Focus Test Log](docs/FOCUS-TEST-LOG.md) | Non-identifying Android Focus test matrix and project-level progress | Working test log |
| [AI Verification Prototype](docs/PROTOTYPE-AI-VERIFICATION.md) | Local model comparison, dataset governance, evaluation and false-qualified risk | Prototype specification |
| [Research References](docs/RESEARCH-REFERENCES.md) | Best-practice sources and how they inform the product | Research record |

## Architecture decision proposals

- [ADR-0001 — Jetpack Compose + Material 3](docs/adr/0001-ui-framework-jetpack-compose.md)
- [ADR-0002 — Room + DataStore](docs/adr/0002-local-persistence-room-datastore.md)
- [ADR-0003 — Manual constructor injection first](docs/adr/0003-dependency-injection-manual-constructor.md)
- [ADR-0004 — sherpa-onnx / ONNX Runtime evaluation path](docs/adr/0004-on-device-ai-runtime-sherpa-onnx.md)
- [ADR-0005 — Android focus runtime and session lifecycle](docs/adr/0005-android-focus-runtime-session-lifecycle.md) — APPROVED FOR DEVICE PROTOTYPE ONLY; Google Play/runtime feasibility remains a release gate
- [ADR-0006 — Finite supported-app picker](docs/adr/0006-limited-supported-target-app-picker.md) — APPROVED FOR LIMITED ANDROID DEVICE PROTOTYPE ONLY
- [ADR-0007 — User-mediated system app picker](docs/adr/0007-user-mediated-system-app-picker.md) — ACCEPTED FOR ANDROID DEVICE-FEASIBILITY PROTOTYPE ONLY

ADR-0001 is **APPROVED FOR PROTOTYPE** by the product owner (27 Dec 2026); production acceptance still requires its validation gates. ADR-0002, ADR-0003 and ADR-0004 remain **PROPOSED** and are not approved for implementation.

## Instructions for AI agents and contributors

- Read the repository-root [AGENTS.md](AGENTS.md) before performing any task.
- [Technical Architecture](docs/05-technical-architecture.md) is the normative architecture source. Every AI-generated or human-written implementation must follow it.
- Open technology choices require an Architecture Decision Record and product-owner approval before implementation. Do not silently introduce a framework, SDK, backend, service, database, or network path.
- Read [AI Handoff](docs/AI-HANDOFF.md) when resuming work across sessions.

## Audit and source references

The complete documentation set, decision register, prototype specifications and external best-practice sources are linked above. See [Research References](docs/RESEARCH-REFERENCES.md) for the official Android, Google Play, LPMQ, AI evaluation and Indonesian privacy-law sources used in this revision.

The product and architecture baseline was merged into `main` through PR #1. Android feasibility source code and its CI workflow now live on `feat/android-focus-prototype`; this is prototype code, not a production release. Build 53 completed successfully in CI and the owner-reported Samsung Galaxy A52 / Android 14 checks passed for the two current test targets.

## GitHub-first development, CI, and APK delivery

GitHub is the source of truth for routine Quran First development. Code and documentation changes are made on the appropriate remote feature branch. GitHub Actions is the place where automated lint, unit tests, Android build, and APK assembly are executed. We do not use a developer workstation's local Gradle/ADB run as the normal substitute for CI evidence.

### Standard working sequence

1. Check the live GitHub state: branch heads, comparison with `main`, open PRs, and the latest relevant Actions runs.
2. Work only on the appropriate feature branch: `feat/android-focus-prototype` for Android focus work or `feat/ai-local-evaluation` for AI evaluation. Never make implementation commits directly on `main`.
3. Make a small, reviewable change on GitHub and commit it to that feature branch.
4. Let the push or pull-request event trigger GitHub Actions. Review the actual job status and logs; do not claim a test passed unless the corresponding run shows it.
5. Download and distribute the APK only from a successful build run. Include the associated commit, build metadata, and checksum when recording or sharing the artifact.
6. Open a focused PR for review when the increment is coherent. Do not merge it until the product owner explicitly instructs the merge.

### What the current Android CI executes

The Android CI workflow currently lives on `feat/android-focus-prototype`. Before assuming it is available on another branch, confirm that `.github/workflows/android-ci.yml` exists on that exact branch. The workflow file is configured as follows:

- Push to `main` or `feat/android-focus-prototype`, and pull requests targeting `main`, trigger the workflow once the workflow file is present in the target repository ref. The documentation-only sync PR does not itself copy the workflow file into `main`.
- The automatic `Build, lint, unit tests, APK` job runs `gradle --no-daemon clean lintDebug testDebugUnitTest assembleDebug` on a GitHub-hosted runner.
- On success, the job uploads an artifact named `quran-first-debug-<run_number>`. It contains `quran-first-debug.apk`, its `.sha256` checksum, and `build-info.txt` with repository, commit, run, version, and SDK metadata. The current artifact retention is 14 days.
- Compose instrumentation tests are **not part of the normal push/PR gate at present**. The `Optional Compose instrumentation test on GitHub emulator` job runs only when manually starting the workflow from GitHub Actions with `run_instrumented_ui=true`. Record its actual status separately.
- A GitHub-hosted emulator result does not establish compatibility with physical devices or every OEM. The owner may install the CI-produced APK on a physical device and report a separate, non-identifying device observation. Raw device diagnostics, app identifiers, recordings, and other user data must never be uploaded to GitHub or CI.

The Android feature branch currently provides GitHub-hosted CI and debug APK artifact delivery. Do not assume the same workflow is active on `main` or `feat/ai-local-evaluation` until the workflow file is present on that branch and a run is observed. It does **not** yet provide a signed production APK/AAB, Google Play publishing, or a complete production CD pipeline. Do not describe an optional, skipped, or unrun test as passed. If a required runner/test is unavailable, mark its evidence NOT RUN or BLOCKED rather than moving the build/test to a local workstation.

### Downloading the APK

Open the repository's **Actions** tab, select the successful **Android CI** run for the intended commit, then open **Artifacts** and download `quran-first-debug-<run_number>`. Extract the archive and use:

- `quran-first-debug.apk` — installable debug build;
- `quran-first-debug.apk.sha256` — SHA-256 checksum; and
- `build-info.txt` — commit, version, run, build type, and SDK metadata.

Always match the artifact to the exact commit being evaluated. A later successful run creates a different artifact; do not reuse an older APK as evidence for newer source changes.

## Delivery status

- The Android feasibility source tree and CI workflow are established on `feat/android-focus-prototype`. Build 53 passed build, lint, unit tests, and Compose UI tests; the owner also reported successful WhatsApp overlay, Shopee overlay, Recent Apps swipe, and notification Stop checks on Samsung Galaxy A52 / Android 14. These results do not establish production readiness.
- The Android app-picker prototype now uses Android's system-mediated one-app-at-a-time launcher picker. Quran First receives only the selected component/package and does not enumerate installed apps. This is a device experiment only; OEM coverage, selected-app metadata and Google Play approval remain unproven.
- The product remains local-first: no cloud audio inference, no audio/transcript/phoneme/embedding upload, no hidden recording, no app-usage timeline, and no remote analytics/crash/advertising SDK in the baseline.
- A qualified Quran activity does not itself prove temporary app access. The timer starts only after the applicable access-release condition has been established; failed or unknown release state means no active countdown.
- Blocking Overlay remains a best-effort screen-level barrier, not OS package suspension or an unbypassable lock. Android user controls remain available.

## Recommended delivery sequence

1. Approve the decision owners and close the decisions that block the prototypes.
2. Execute the Android feasibility prototype on emulators and physical OEM devices.
3. Execute the AI comparison and validation protocol with qualified review and legally governed datasets.
4. Close Quran content rights, security, privacy and Play distribution reviews.
5. Freeze implementation architecture and start the product MVP only for features whose gates have passed.

## Working rules

- Follow the GitHub-first workflow above and the mandatory repository [AGENTS.md](AGENTS.md) instructions.
- Treat the Decision Register as the single source of truth for undecided items.
- Do not convert an API capability, public model card, emulator result or assumed license into a production approval.
- Do not claim a test passed unless the matching GitHub Actions run or separately identified physical-device evidence exists.
- Never commit implementation directly to `main`; use the relevant feature branch and a reviewed PR. Do not merge without explicit owner instruction.
- Never bypass the normative architecture in Document 05 or upload private user/device data to GitHub or CI.


## Focus prototype test reporting

The Android Focus prototype exports a detailed JSON test report locally on explicit user request. It captures build/device metadata, permission state, selected-app count, test outcomes, current session/overlay status and a bounded event log. App identifiers, foreground-app identifiers, usage history, audio, transcripts and hardware IDs are excluded.

Do not commit raw device diagnostic exports or personal test notes to GitHub/CI. Use the non-identifying [Focus Test Log](docs/FOCUS-TEST-LOG.md) to record project progress. The report is evidence for debugging, not proof that all Focus features, OEMs or Google Play distribution have passed.
