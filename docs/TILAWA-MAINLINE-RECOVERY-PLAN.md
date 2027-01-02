# Tilawa Mainline Recovery Plan

**Status:** Proposed for product/engineering approval. No implementation started.
**Baseline:** main at `4946b9fdb4ede25edb5be441e5d150c6027a624a`.
**Legacy branch:** `feat/tilawa-quran-integration` remains frozen and is not a merge source.

## Objective

Current main is documentation-only (22 tracked files; no Android app module, Gradle build files, manifest, Kotlin source or tests). The new implementation branch must therefore first selectively restore a minimal Android build scaffold from the frozen branch, without importing its old product documents or bulk history.

Build a complete, testable, forward-compatible Tilawa v6 Lite integration that satisfies `docs/TILAWA-SDK-CAPABILITY-MATRIX.md`, preserves the local-only privacy boundary, and does not let SDK output directly qualify recitation, write verified progress, or unlock Focus.

## Approved sequence requested

1. **P0 — Build green:** selectively establish a minimal Android project scaffold from reviewed legacy files on a new branch from main, then resolve CI #601's failing audio timestamp contract test. The current failing assertion is at `RecitationActivityDetectorTest.kt:72`; define whether timestamps refer to chunk start/end or SDK event time before changing code.
2. **P0 — Adapter completeness:** free recitation, declared passage, lifecycle, model identity, capabilities, all position/checker states, unknown raw JSON, typed errors, session end/drain, mistakes summary, loading progress and validated policy mapping.
3. **P0/P1 — Contract tests:** deterministic fake SDK fixtures for all normal/error/unknown/cancel/empty/duplicate/late-event paths, plus cross-surah rejection and app-owned sequential orchestration.
4. **P1 — Audio capture:** separate Android capture from SDK adapter; explicit permission; mono 16 kHz Float32; bounded ordered chunks; sample-derived offsets; interruption/route-change handling; buffer cleanup.
5. **P1 — Privacy/offline and rights:** merged-manifest no-INTERNET proof, runtime no-egress capture, telemetry/report prohibition, SBOM, model/reference/corpus redistribution rights.
6. **P2 — Quran mapping/device feasibility:** versioned Hafs/Uthmani-to-MSI mapping and physical-device benchmark.
7. **P3 — UI vertical slice:** only after all technical/privacy gates pass. Focus and progress remain isolated while DEC-011/012 are BLOCKED.

## Hard stops

- Do not merge/rebase the divergent legacy branch.
- Do not edit main directly.
- Do not port UI/Focus integration in early phases.
- Do not add production QUALIFIED, verified progress or Focus unlock.
- Do not enable pronunciation/tajwid while DEC-013 is DEFERRED.
- Do not bundle or distribute assets before written rights clearance.
- Stop if merged INTERNET permission remains or runtime user-data egress is observed.

## CI #601

The debug/release Kotlin compilation and asset hash checks completed. The mandatory build job failed at `:app:testDebugUnitTest`: 160 tests, one failure, `lockedSdkPositionCanStartSessionWhenEnergyGateIsConservative`. The manifest and release AAB checks were skipped. The optional emulator instrumentation job also failed at `:app:connectedDebugAndroidTest`; emulator booted and tests ran, but the streamed log does not identify the individual failing test. Its XML report is uploaded as artifact [quran-first-instrumented-test-reports-601](https://github.com/fsoeltonicode/quran_first/actions/runs/53124148753/artifacts/18396330313). Inspect that artifact before assigning a root cause. See `TILAWA-INTEGRATION-COMPLIANCE-AUDIT.md` for evidence and full matrix.

## Exit criteria per phase

No phase is complete on source inspection alone. Require a green CI run on the exact commit, retained test reports, and review of the acceptance evidence listed in the compliance audit. Phase 7 is not allowed before Phases 1–6 pass.