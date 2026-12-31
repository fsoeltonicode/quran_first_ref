# Quran First

Quran First is a local-first personal discipline app intended to help adults build a consistent Quran reading and memorization habit while managing access to user-selected distracting apps.

The product combines two capabilities that must remain independently testable:

- **Focus control:** a best-effort Android screen-level barrier for user-selected apps. It is not OS-level app suspension or an unbypassable lock.
- **Quran activity and progress:** recording tilawah and memorization activity, with local recitation evaluation intended to support carefully defined qualification rules.

No production AI model or Android app-restriction mechanism is approved solely because a prototype can be built or a single test succeeds.

## Product guardrails

- User-generated and user-linked data stays on the user's device.
- Audio, transcripts, phoneme/embedding data, verification results, Quran progress, selected-app identifiers, foreground observations, and user-linked diagnostics must not be uploaded.
- No cloud inference, advertising, analytics, telemetry, remote crash reporting, user-data sync, or backend user profile is part of the approved baseline.
- The AI verifier returns a structured assessment only. It does not control overlays, timers, app access, or production progress.
- A Focus overlay is best-effort and must be described honestly, including Android navigation, permissions, lifecycle, OEM, and policy limitations.
- Open technology choices require an ADR and explicit product-owner approval.

## Feature branch and production handoff

The feature branches remain isolated workstreams and are not production application branches.

| Branch | Responsibility | Current outcome |
|---|---|---|
| `feat/android-focus-prototype` | Android app selection, foreground observation, overlay behavior, permissions, lifecycle, persistence and recovery feasibility | **Prototype exit accepted at v0.3.2 / versionCode 14.** Core behavior was owner-tested on Samsung Galaxy A52 / Android 14. See [Android Focus Prototype Results](docs/ANDROID-FOCUS-PROTOTYPE-RESULTS.md), [device test closeout](docs/ANDROID-FOCUS-DEVICE-TEST-REPORT.md), and [Focus Test Log](docs/FOCUS-TEST-LOG.md). |
| `feat/ai-local-evaluation` | Determine whether Quran recitation/content evaluation can run locally with acceptable false-qualified risk, uncertainty, licensing, privacy and device performance | Separate evaluation workstream; its own evidence and approval gates apply. |
| `main` | Shared product and architecture baseline; later host the integrated production app after explicit review and approval | **Not modified by the Android Focus prototype closeout.** Production integration remains a separate owner-authorized task. |

The Android Focus prototype is technical feasibility evidence, not a universal Android compatibility claim, Google Play approval, or an OS-level app lock. The overlay is best-effort and remains subject to Android navigation, permission revocation, Force Stop, system UI and OEM lifecycle behavior.

Do not copy prototype source trees wholesale into `main`. Promote only reviewed findings, requirements, architecture decisions, domain contracts, platform-adapter boundaries, persistence/privacy rules and tests.

## Decision path toward the product

1. Android Focus prototype exit is accepted at v0.3.2. Use its results as evidence for architecture and product planning; broader device/OEM, privacy/security and Google Play gates remain open before production distribution.
2. Complete the local AI evaluation with governed data, qualified review where required, false-qualified analysis, offline/privacy checks and representative device measurements.
3. Review both workstreams against the Decision Register, product requirements, architecture, licensing, privacy and distribution gates.
4. The product owner explicitly approves which approaches and constraints may proceed into production.
5. Build the integrated production application on `main` from those approved decisions. Prototype implementation is not automatically production-ready.

A failed or inconclusive gate remains a valid outcome. Do not convert a prototype success on one reference device into an unsupported promise of universal compatibility.

## Documentation

| Document | Purpose |
|---|---|
| [Product Vision](docs/01-product-vision.md) | Product purpose, user value, scope, and guardrails |
| [User Flow](docs/02-user-flow.md) | Setup, Quran activity, access-release, and progress journeys |
| [Product Requirements](docs/03-product-requirements.md) | Testable product, permission, activity, Focus, progress, and privacy requirements |
| [Android Platform Assessment](docs/04-android-first-platform-assessment.md) | Android capabilities, constraints, policy risks, and feasibility questions |
| [Technical Architecture](docs/05-technical-architecture.md) | Normative component boundaries, dependency rules, and data flows |
| [Quran Data & Progress](docs/06-quran-data-progress-specification.md) | Quran reference content, passage mapping, history, and progress |
| [AI Recitation Verification](docs/07-ai-recitation-verification-specification.md) | On-device evaluation scope, candidate approaches, privacy, and qualification risks |
| [UI/UX Specification](docs/08-ui-ux-specification.md) | Screens, interaction, accessibility, and truthful operational states |
| [Data & Privacy](docs/09-data-privacy-specification.md) | Data inventory, local processing, storage, deletion, and privacy requirements |
| [Testing & Release Plan](docs/10-testing-release-plan.md) | Shared QA strategy, separate Focus/AI evidence tracks, and product release gates |
| [Decision Register](docs/DECISION-REGISTER.md) | Authoritative status of approved, open, blocked, and deferred decisions |
| [Android Feasibility Prototype](docs/PROTOTYPE-ANDROID-FEASIBILITY.md) | Focus experiment plan |
| [Android Architecture Cleanup & Quality Gate](docs/ANDROID-ARCHITECTURE-CLEANUP-QUALITY-GATE.md) | Focus prototype refactoring and automated architecture/privacy checks |
| [Android Focus Timer Implementation](docs/ANDROID-FOCUS-TIMER-IMPLEMENTATION.md) | Approved temporary-access timer policy, architecture, automated validation, and device test plan |
| [Android Focus Prototype Results](docs/ANDROID-FOCUS-PROTOTYPE-RESULTS.md) | Final v0.3.2 feasibility findings, reference-device evidence, limitations and production handoff |
| [Android Focus Production Integration Design](docs/ANDROID-FOCUS-PRODUCTION-INTEGRATION-DESIGN.md) | Proposed component disposition, app-owned contracts and Quran Reading / AI Verification integration boundaries |
| [Android Focus Decision Reconciliation](docs/ANDROID-FOCUS-DECISION-RECONCILIATION.md) | Proposed canonical mapping for colliding Focus / AI decision IDs; requires owner approval |
| [Android Focus Phase 0A Review](docs/ANDROID-FOCUS-PHASE-0A-REVIEW.md) | Read-only repository/decision audit, provisional crosswalk review, permissions planning assumption and branch-safe change plan |
| [Android Focus Production Implementation Plan](docs/ANDROID-FOCUS-PRODUCTION-IMPLEMENTATION-PLAN.md) | Phased implementation sequence, dependency gates, and acceptance criteria; not implementation authorization |
| [AI Verification Prototype](docs/PROTOTYPE-AI-VERIFICATION.md) | Local AI experiment plan |
| [Research References](docs/RESEARCH-REFERENCES.md) | External references and research provenance |

## Working rules

- Read [AGENTS.md](AGENTS.md) before any task. It contains the shared architecture, privacy, branch, and review rules.
- Treat [Technical Architecture](docs/05-technical-architecture.md) as normative and [Decision Register](docs/DECISION-REGISTER.md) as the single source of truth for open decisions.
- Work only in the branch corresponding to the requested scope. Keep Focus and AI handoffs, instructions, logs, and test procedures separate.
- Verify the live GitHub branch, PR, and automation state before relying on previous handoff notes.
- Do not claim a test, model benchmark, device result, licensing clearance, expert review, or policy approval without traceable evidence.
- Do not merge a PR or begin production integration without explicit product-owner approval.
- Keep private data and real recordings out of GitHub and CI.

## Current delivery status

The Android Focus feasibility prototype is closed at **v0.3.2 / versionCode 14** on `feat/android-focus-prototype`. GitHub Actions #412 passed the architecture/privacy gates, lint, JVM unit tests, debug APK build, checksum/metadata and artifact upload. The product owner reports successful hands-on Focus, Instagram/TikTok overlay, session recovery and reboot recovery behavior on a Samsung Galaxy A52 / Android 14. See the branch-specific results and test log for the distinction between CI evidence, sanitized JSON observations and owner-reported device outcomes.

This is a prototype feasibility result, not a Google Play approval, universal OEM compatibility claim or OS-enforced app lock. Broader device/OEM, timer edge-case, privacy/security and Play-policy reviews remain gates before production distribution. The Android Focus closeout did not modify `main`; the integrated production application still requires a separate explicit product-owner decision. The local AI evaluation remains a separate workstream.
