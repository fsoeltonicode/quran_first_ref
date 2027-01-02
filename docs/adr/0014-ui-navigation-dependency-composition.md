# ADR-0014: UI Toolkit, Navigation and Dependency Composition

- **Status:** ACCEPTED — owner-approved architecture direction (2 January 2027); implementation remains gated
- **Date:** 2 January 2027
- **Decision owner:** Product owner
- **Scope:** Native Android presentation framework, navigation boundary and dependency composition for Quran First
- **Related:** DEC-018, DEC-021, DEC-023; Document 05 §§3, 11, 12B

## Context

Quran First is a native Android modular monolith. Document 05 requires one-way UI state flow, inward dependencies, immutable UI state, lifecycle-aware collection, explicit constructor dependencies and no business rules in screens. It deliberately leaves UI toolkit, navigation and dependency-injection framework open. No library is approved merely by appearing in a prototype or this proposal.

The product includes Arabic Quran text, Focus-first onboarding, permission education, recording states, history/progress and accessibility needs. The implementation must support RTL, large text, TalkBack, system insets and state restoration without moving business rules into UI code.

## Options considered

| Area | Option | Advantages | Costs / risks |
|---|---|---|---|
| UI | Jetpack Compose + Material 3 | Declarative state rendering; Kotlin-native; preview/test support; good fit for immutable state and one-way flow | New dependency and learning cost; RTL/Arabic typography, semantics, large text and device performance still require tests |
| UI | XML Views + Fragments | Mature platform model; broad existing ecosystem | More imperative UI state and lifecycle coordination; greater risk of duplicated view/business state |
| Navigation | Navigation Compose | Typed/centralized navigation patterns within Compose ecosystem | Additional library and migration coupling |
| Navigation | Small app-owned navigator | Minimal dependencies and full control | Back stack, deep links, restoration and testing become app-owned responsibilities |
| DI | Manual constructor injection | No runtime dependency; explicit graph; easy to audit | Composition root can become verbose as graph grows |
| DI | Hilt | Standard Android integration and generated graph | Plugin/compiler/build complexity; scope/lifecycle rules need governance |
| DI | Koin | Kotlin DSL and low setup friction | Runtime resolution and dependency graph errors need tests; extra runtime dependency |

## Approved architecture direction

1. Prefer **Jetpack Compose with Material 3** for the UI, subject to Arabic/RTL, TalkBack, font scaling, touch-target and representative-device acceptance tests.
2. Prefer **Navigation Compose** only if its back-stack and state-restoration behavior is validated against the approved P2.2 journey. Otherwise retain a narrow app-owned navigation interface and choose the smallest supported implementation.
3. Begin with **manual constructor injection** in one explicit `AppCompositionRoot`. Do not add Hilt/Koin unless graph complexity, testability or lifecycle evidence demonstrates a concrete benefit and a separate ADR approves it.
4. Keep screen state in lifecycle-aware presentation state holders. Expose immutable state and typed user actions; no screen imports domain adapters, repositories, Android special-permission logic or Tilawa SDK types.
5. Pin exact versions and licenses only after owner approval and current compatibility review. No dynamic versions.

## Approval record — 2 January 2027

The product owner approves the following direction, subject to the evidence and tests below:

1. Jetpack Compose + Material 3 is the selected UI direction, conditional on Arabic/RTL, TalkBack, font scaling, touch-target, accessibility and representative-device acceptance.
2. Navigation Compose is the preferred navigation implementation only if P2.2 back-stack, process-death and state-restoration tests pass. Otherwise use a narrow app-owned navigator.
3. Manual constructor injection in one explicit `AppCompositionRoot` is approved as the initial composition strategy. Hilt/Koin are not approved.
4. Retain one Gradle app module; package boundaries remain logical.

This approval does not authorize adding dependencies or implementing the UI foundation until exact versions/licenses, DEC-018 device floor, accessibility and navigation evidence are reviewed.

## Consequences

- The presentation implementation remains replaceable behind application use cases.
- Compose-specific types stay in `presentation.*`; domain/application packages remain pure Kotlin.
- Navigation destinations map to P2.2 screens; navigation does not own product workflow decisions.
- Manual DI is the initial default and does not require a third-party framework.
- Accessibility and Arabic rendering are release acceptance criteria, not assumptions about framework support.

## Required evidence before implementation

- Product-owner direction approval is recorded above; accessibility, device-floor and navigation conditions below remain mandatory.
- Prototype screen map demonstrates all P2.2 journeys and failure states.
- RTL Arabic text, font scaling, TalkBack focus order/labels, contrast, touch targets, keyboard and system inset tests are specified.
- A small Compose-vs-Views comparison is recorded against the actual supported device floor when DEC-018 is known.
- Exact dependency versions, licenses, minimum API compatibility and build impact are recorded before adding dependencies.
- Navigation restoration and process recreation behavior are tested.

## Rejected shortcuts

- Do not introduce a cross-platform UI framework or web UI.
- Do not let UI own qualification, Focus timers, persistence, permission state or SDK lifecycle.
- Do not add Hilt/Koin solely by convention.
- Do not create one Gradle module per screen or feature.

## Revisit triggers

Reopen if Compose fails a required accessibility/Arabic/device criterion, navigation cannot restore the approved journeys, or dependency/build constraints materially change.
