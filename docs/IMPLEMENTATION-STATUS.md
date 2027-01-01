# Tilawa mainline implementation status

**Implementation branch:** `feat/tilawa-mainline-adapter`  
**Base:** `main` at `4946b9fdb4ede25edb5be441e5d150c6027a624a`  
**Architecture authority:** ADR-0013 and `TILAWA-SDK-CAPABILITY-MATRIX.md`.

## Current increment — build foundation

This increment establishes the smallest Android application and CI build gate on top of the documentation-only mainline. It intentionally does not import the legacy application tree, Tilawa SDK dependency, model assets, audio capture, Focus prototype, or product UI.

The temporary launch screen is a scaffold only. It is not a product feature or a release candidate.

## Required next gates

1. Obtain a green hosted Android build and unit-test run on this branch.
2. Resolve the legacy audio timestamp contract using explicit chunk-start/chunk-end semantics and boundary tests before carrying over the detector.
3. Inspect the existing emulator instrumentation XML report and identify exact failing test(s); do not infer the failure from the generic job result.
4. Add the pinned Tilawa SDK behind app-owned contracts, with telemetry explicitly disabled and no report APIs.
5. Add contract tests before audio integration.
6. Keep Focus, qualification, verified progress, and pronunciation/tajwid product enablement outside this increment.

## Privacy and release boundary

The manifest currently declares no microphone, network, usage-stats, overlay, or foreground-service permissions. The first build must remain a minimal local scaffold. SDK/runtime/assets and their license/provenance review are separate gates. No production or distribution claim is made.
