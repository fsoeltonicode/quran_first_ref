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

The Focus prototype is now closed as a frozen technical reference. The AI evaluation branch remains a separate evidence-producing workstream for validating Tilawa quality, qualification risk, licensing, privacy and device performance; it is not a competing primary engine-selection path. The Quran + Tilawa integration branch remains active.

| Branch | Responsibility | Expected output |
|---|---|---|
| `feat/android-focus-prototype` | Completed Focus prototype; frozen technical reference for Focus behavior, architecture, tests, decisions, and limitations | Pinned GitHub reference branch `baseline/focus-v1.0.0` at commit `70d03ebb3ef55b4309e943637613d9b0ccaac468`; see [Focus Baseline Reference](docs/FOCUS-BASELINE-REFERENCE.md) |
| `feat/ai-local-evaluation` | Validate the selected Tilawa engine and app qualification policy for false-qualified risk, uncertainty, licensing, privacy and device performance | Tilawa SDK/model/runtime evidence report, dataset/evidence manifest and quality recommendation |
| `feat/tilawa-quran-integration` | Active integration work for Quran Reader, Tilawa AI, and Focus using the accepted Focus baseline | Integrated app implementation with documented baseline deviations and regression evidence |
| `main` | Shared product, architecture, and governance baseline; no direct feature implementation | Approved product/architecture decisions and focused, reviewed PRs |
| `chore/repository-readiness-*` | Repository maintenance only, based on `main` | Shared documentation, contributor instructions, and carefully scoped build/quality tooling; never changes active feature work directly |

Do not copy prototype source trees wholesale into `main`. Promote only the findings, requirements, architecture decisions, contracts, and implementation changes explicitly selected after review.

## Decision path toward the product

1. Use the accepted Focus v0.3.2 baseline as the technical reference; preserve its known Android/device limitations and verify integration fidelity in the active integration branch.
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
| [AI Recitation Verification](docs/07-ai-recitation-verification-specification.md) | On-device evaluation scope, candidate approaches, privacy, and qualification risks |
| [UI/UX Specification](docs/08-ui-ux-specification.md) | Screens, interaction, accessibility, and truthful operational states |
| [Data & Privacy](docs/09-data-privacy-specification.md) | Data inventory, local processing, storage, deletion, and privacy requirements |
| [Testing & Release Plan](docs/10-testing-release-plan.md) | Shared QA strategy, separate Focus/AI evidence tracks, and product release gates |
| [Decision Register](docs/DECISION-REGISTER.md) | Authoritative status of approved, open, blocked, and deferred decisions |
| [Focus Baseline Reference](docs/FOCUS-BASELINE-REFERENCE.md) | Frozen Focus baseline identity, evidence, integration contract, and change control |
| [Repository Readiness](docs/REPOSITORY-READINESS.md) | Repository roles, verified readiness snapshot, integration gates, and non-disruptive maintenance plan |
| [AI Start Instructions](docs/AI-START-INSTRUCTIONS.md) | Current branch selection, safe GitHub workflow, and contributor guardrails |
| [Android Feasibility Prototype](docs/PROTOTYPE-ANDROID-FEASIBILITY.md) | Focus experiment plan |
| [AI Verification Prototype](docs/PROTOTYPE-AI-VERIFICATION.md) | Local AI experiment plan |
| [Research References](docs/RESEARCH-REFERENCES.md) | External references and research provenance |
| [P2.1 PoC Audit Report](docs/POC-AUDIT-REPORT.md) | Evidence-based Focus and Tilawa prototype audit and closeout |
| [Production Reuse Matrix](docs/PRODUCTION-REUSE-MATRIX.md) | Reuse/refactor/rebuild/hold/reject recommendations |
| [Technical Gap Register](docs/TECHNICAL-GAP-REGISTER.md) | Open technical risks, blockers and closure evidence |
| [Phase 2 Development Backlog](docs/PHASE-2-DEVELOPMENT-BACKLOG.md) | P2.2–P2.8 workstreams, dependencies and exit gates |
| [P2.3 Production Architecture Blueprint](docs/P2.3-PRODUCTION-ARCHITECTURE-BLUEPRINT.md) | Proposed package/component contracts, state/data flows, test seams, asset boundaries and prototype promotion mapping |
| [ADR-0014 — UI, Navigation and Dependency Composition](docs/adr/0014-ui-navigation-dependency-composition.md) | Owner-approved architecture direction; accessibility, navigation, device and dependency evidence required before implementation |
| [ADR-0015 — Local Persistence and Encryption](docs/adr/0015-local-persistence-encryption.md) | Owner-approved Room/DataStore direction only; threat model, security/privacy, data lifecycle and implementation gates remain open |

## Working rules

- Read [AGENTS.md](AGENTS.md) before any task. It contains the shared architecture, privacy, branch, and review rules.
- Treat [Technical Architecture](docs/05-technical-architecture.md) as normative and [Decision Register](docs/DECISION-REGISTER.md) as the single source of truth for open decisions.
- Work only in the branch corresponding to the requested scope. Keep Focus and AI handoffs, instructions, logs, and test procedures separate.
- Verify the live GitHub branch, PR, and automation state before relying on previous handoff notes.
- Do not claim a test, model benchmark, device result, licensing clearance, expert review, or policy approval without traceable evidence.
- Do not merge a PR or begin production integration without explicit product-owner approval.
- Keep private data and real recordings out of GitHub and CI.

## Current delivery status

The Focus prototype has an accepted exit and is frozen as a technical reference; `baseline/focus-v1.0.0` is the read-only reference pointer. `feat/ai-local-evaluation` remains a separate Tilawa validation evidence workstream, and `feat/tilawa-quran-integration` is the active integration workstream. The active integration branch is not merged into `main`. This README is not a live CI dashboard: always inspect the exact branch HEAD and matching GitHub Actions run before reporting build or test status. No production release is implied.

## Product and architecture decision — Tilawa is the canonical recitation engine

**Owner direction recorded 1 January 2027:** Quran First adopts `dev.tilawa:tilawa-android:3.1.0` as its canonical local recitation-tracking and recitation-assessment engine. New product requirements and architecture must be designed around the full supported Android SDK surface, not around a generic interchangeable ASR engine or the former tiny/small model comparison.

- Authoritative capability inventory: [Tilawa SDK Capability Matrix](docs/TILAWA-SDK-CAPABILITY-MATRIX.md).
- Accepted integration decision: [ADR-0013](docs/adr/0013-tilawa-sdk-platform-adoption.md).
- Tilawa is **experimental**. Adoption does not approve commercial redistribution, public release, automatic qualification or tajwid judgments.
- Every relevant SDK feature must be represented through app-owned adapter/capability contracts. Domain and UI code must not depend directly on vendor SDK types.
- Use local checksum-verified assets, disable telemetry, remove unnecessary network permission, and keep audio/evidence/report transmission disabled.
- Preserve raw event JSON and unknown event types for forward compatibility.
- A Tilawa result is not by itself permission to release Focus or award verified progress.
- The old candidate-model comparison is superseded as the primary engine-selection path. Retain its evaluation methods only to validate Tilawa quality, privacy, device performance and product qualification.

**100% plug-and-play** is an integration objective: every public SDK capability relevant and permitted by Quran First must be reachable through stable app-owned contracts, tested and discoverable at runtime. It is not a claim of 100% recognition accuracy or production readiness.
