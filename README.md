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

## Experiment and branch map

The feature branches have separate responsibilities. Feasibility branches produce evidence; the integration branch carries only explicitly approved architecture/contracts and selected implementation work. None is a production release branch.

| Branch | Responsibility | Expected output |
|---|---|---|
| `feat/android-focus-prototype` | Test whether Android app selection, foreground observation, overlay behavior, permissions, lifecycle, and device/OEM behavior can meet the defined Focus expectations | Focus test evidence and a PROCEED / REVISE / STOP recommendation with limitations |
| `feat/ai-local-evaluation` | Test whether Quran recitation/content evaluation can run locally with acceptable false-qualified risk, uncertainty, licensing, privacy, and device performance | Model/runtime evaluation report, dataset/evidence manifest, and a recommendation |
| `feat/tilawa-quran-integration` | Translate owner-approved Quran/AI decisions into app-owned contracts and carefully bounded Android integration work, without changing the Focus prototype baseline | Frozen specifications, SDK-neutral interfaces, and later reviewed integration increments |
| `main` | Preserve the shared product and architecture baseline while the experiments run; later host the integrated production app after both relevant evidence sets are reviewed and approved | Product implementation based on approved findings and decisions |

Do not copy prototype source trees wholesale into `main`. Promote only the findings, requirements, architecture decisions, contracts, and implementation changes explicitly selected after review.

## Decision path toward the product

1. Complete the Android Focus feasibility evaluation and record the limits of the tested Android versions, devices, permissions, and OEMs.
2. Complete the local AI evaluation with governed data, qualified review where required, false-qualified analysis, offline/privacy checks, and representative device measurements.
3. Review both reports against the Decision Register, product requirements, architecture, licensing, privacy, and distribution gates.
4. The product owner explicitly approves which approaches and constraints may proceed.
5. Build the integrated production application on `main` from those approved decisions. Prototype implementation is not automatically production-ready.

A failed or inconclusive experiment is a valid outcome. It should lead to a revised product scope or a decision not to use that mechanism, rather than an assumption that the technology works.

## Documentation

| Document | Purpose |
|---|---|
| [Product Vision](docs/01-product-vision.md) | Product purpose, user value, scope, and guardrails |
| [User Flow](docs/02-user-flow.md) | Setup, Quran activity, access-release, and progress journeys |
| [Product Requirements](docs/03-product-requirements.md) | Testable product, permission, activity, Focus, progress, and privacy requirements |
| [Android Platform Assessment](docs/04-android-first-platform-assessment.md) | Android capabilities, constraints, policy risks, and feasibility questions |
| [Technical Architecture](docs/05-technical-architecture.md) | Normative component boundaries, dependency rules, and data flows |
| [Quran Data & Progress](docs/06-quran-data-progress-specification.md) | Quran reference content, passage mapping, history, and progress |
| [Tilawa Quran Corpus PoC](docs/12-tilawa-corpus-poc.md) | Pinned MSI/Kemenag Arabic and Indonesian translation snapshots, offline packaging, checksums, and limitations |
| [AI Recitation Verification](docs/07-ai-recitation-verification-specification.md) | On-device evaluation scope, candidate approaches, privacy, and qualification risks |
| [Stage A Tilawa Contract](docs/08-stage-a-tilawa-contract.md) | Frozen live-feedback and terminal-assessment contract plus SDK-neutral Kotlin interfaces |
| [ADR-0012: Tilawa v6 Android SDK](docs/adr/0012-tilawa-v6-android-sdk.md) | Approved Stage A SDK, model/verifier/reference pins, local-only runtime constraints and validation gates |
| [Tilawa v6 Technical Audit & Next Jobs](docs/TILAWA-V6-TECHNICAL-AUDIT-NEXT-JOBS.md) | Detailed technical audit, verified CI findings, engineering risks, acceptance criteria and ordered next jobs for the Tilawa integration branch |
| [UI/UX Specification](docs/08-ui-ux-specification.md) | Screens, interaction, accessibility, and truthful operational states |
| [Data & Privacy](docs/09-data-privacy-specification.md) | Data inventory, local processing, storage, deletion, and privacy requirements |
| [Local Diagnostic Recorder](docs/11-diagnostic-recorder-specification.md) | Automatic local diagnostic capture, report export, and recitation-session feedback |
| [Testing & Release Plan](docs/10-testing-release-plan.md) | Shared QA strategy, separate Focus/AI evidence tracks, and product release gates |
| [Decision Register](docs/DECISION-REGISTER.md) | Authoritative status of approved, open, blocked, and deferred decisions |
| [Android Feasibility Prototype](docs/PROTOTYPE-ANDROID-FEASIBILITY.md) | Focus experiment plan |
| [Android Architecture Cleanup & Quality Gate](docs/ANDROID-ARCHITECTURE-CLEANUP-QUALITY-GATE.md) | Focus prototype refactoring and automated architecture/privacy checks |
| [Android Focus Timer Implementation](docs/ANDROID-FOCUS-TIMER-IMPLEMENTATION.md) | Approved temporary-access timer policy, architecture, automated validation, and device test plan |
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

The repository is in the feasibility and product-definition stage. The Android Focus and local AI questions are assigned to separate feature branches. No production model or integrated production implementation is approved by this README. The live branch contents and Decision Register, plus the branch-specific handoff and evidence reports for the assigned workstream, must be checked before any current-status claim is made.
