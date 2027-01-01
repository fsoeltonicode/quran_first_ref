# Repository Readiness and Integration Gates

**Snapshot date:** 1 January 2027  
**Maintenance branch:** `chore/repository-readiness-2027-01`  
**Maintenance base:** `main` at `b1396dce9a3aee66ca8de20aaf965688c54b02a4`  
**Active integration snapshot inspected:** `feat/tilawa-quran-integration` at `45f60e9cb1cb647cc068adf460a5fefb09626f33`  
**Scope:** repository structure, branch ownership, documentation consistency, build reproducibility, CI evidence, and integration readiness. This document is a dated audit snapshot, not a claim that all gates have passed.

## 1. Repository roles

| Branch | Role | Change policy |
|---|---|---|
| `main` | Shared product, architecture, and governance baseline | No direct implementation commits; accept focused reviewed PRs |
| `feat/android-focus-prototype` | Completed Focus prototype | Frozen; do not continue implementation here |
| `baseline/focus-v1.0.0` | Read-only Focus technical reference at `70d03ebb3ef55b4309e943637613d9b0ccaac468` | Preserve unchanged |
| `feat/ai-local-evaluation` | Independent local AI evaluation evidence | Keep evaluation code, data governance, metrics, and reports separate |
| `feat/tilawa-quran-integration` | Active Quran Reader, Tilawa, and Focus integration work | Preserve in-flight work; do not rebase, reset, force-push, or alter it as part of repository maintenance |
| `chore/repository-readiness-*` | Shared repository/documentation maintenance based on `main` | Documentation and repository tooling only; no feature-source cherry-picks |

The Focus prototype has completed its feasibility work and must not be reopened as an active development branch. Use the frozen baseline as the technical reference when reviewing Focus behavior in the integration branch.

## 2. Verified snapshot

### Git and review state

- `main`: `b1396dce9a3aee66ca8de20aaf965688c54b02a4`.
- `feat/tilawa-quran-integration`: `45f60e9cb1cb647cc068adf460a5fefb09626f33` at inspection time.
- The integration branch had advanced by two commits after the earlier inspected `4b232f8` snapshot. Those two commits changed only the instrumentation test and verifier source file. Do not assume the earlier snapshot is still current.
- No open pull requests were returned by GitHub at the time of this audit.
- The maintenance branch was created from `main`, not from the active integration branch. Its changes therefore form a focused governance/documentation proposal rather than a copy of the active feature source tree.

### CI evidence on the active integration branch

- Workflow run [#567](https://github.com/fsoeltonicode/quran_first/actions/runs/53116907790), for commit `45f60e9`, completed with **FAILURE**. The build/lint/unit-test/APK job succeeded; the emulator instrumentation job failed.
- Earlier run [#565](https://github.com/fsoeltonicode/quran_first/actions/runs/53115928089), for commit `4b232f8`, completed with **FAILURE**. Its observed results were 149 unit tests with one failing test, and 10 of 11 instrumentation tests passing with one failing test. The unit-test failure concerned preserving the exact word index for a suspected checker finding. The instrumentation failure concerned waiting for the offline Quran corpus ready state.
- Runs #562–#566 included cancelled attempts; cancellation is not a pass or a failure diagnosis.
- Run #567's instrumented report contains 11 tests and 2 failures. Both failures are in `MainActivityTest`: `startsOnTilawaAndKeepsFocusAsSecondaryModule` and `tilawaLoadsTheNextSurahFromTheBundledCorpus`. Both fail in `awaitQuranCorpusReady` at line 106 because the Compose test cannot find the expected text `Teks Arab: Mushaf Standar Indonesia.` inside the `tilawa-content` scrollable container. The other 9 instrumentation tests pass, including target-app picker behavior, recording interruption cancellation, Quran corpus loading off the main thread, ONNX model loading/silence uncertainty, reference-to-ayah mapping, and asset cache repair.
- The #565 results are historical evidence for its exact commit only. Run #567 is newer and has a different test profile. Do not apply either result to a later HEAD without checking its matching run.
- No workflow run was returned for `feat/ai-local-evaluation` in the branch query at the time of inspection. This does not prove that no tests were run elsewhere; it means there was no corresponding GitHub Actions evidence in that query.

**Rule:** always report the exact commit SHA, workflow run, job result, and which tests were skipped or not run. A successful build is not equivalent to successful instrumentation or physical-device validation.

## 3. Structure and architecture assessment

The integration branch uses a recognizable single-app, layered package structure:

- `presentation`: Compose/UI.
- `application`: use-case orchestration and controllers.
- `domain`: Focus and verification contracts/state rules.
- `data`: Quran content, local persistence, and verifier adapters.
- `platform/android`: Android services, microphone, overlay, and security adapters.
- `diagnostics`: local diagnostic records and export.

This is a reasonable modular-monolith direction. Keep the dependency direction inward and preserve the independent boundary between Focus and Tilawa. In particular, the verifier must not control Focus state, timers, overlays, or production progress.

### Focus integration gate still open

The integration snapshot contains a Room database, a Room Focus repository, checkpoint contracts, and encrypted database key handling. However, the application composition root still constructs the Focus controller with an in-memory `FocusSessionStateStore`; the Room repository is not wired as the active Focus checkpoint repository in that composition path.

Therefore, the presence of repository/database classes does not demonstrate durable Focus session recovery. Same-boot process-death recovery, reboot recovery, original temporary-access deadline preservation, and fail-closed behavior still require implementation and behavioral tests under the applicable ADR/Decision Register gates.

Do not restore reboot behavior by adding a receiver alone. The complete persistence, transaction, encryption/key lifecycle, permission reconciliation, and stop-suppression contract must be satisfied together.

## 4. Build and quality-gate readiness

### Gradle Wrapper

The inspected integration tree did not contain the Gradle Wrapper files (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, and `gradle-wrapper.properties`). CI currently installs a system Gradle version directly.

This reduces build reproducibility across CI and developer environments. The Wrapper should be generated from a trusted Gradle 9.6.0 installation using the official Gradle wrapper task, committed with all generated files, and validated in CI. Do not create a hand-written properties file or substitute an unverified JAR. The Wrapper JAR is executable build tooling and must be checksum-verified. See the [official Gradle Wrapper guide](https://docs.gradle.org/current/userguide/gradle_wrapper.html).

This audit did not generate or commit Wrapper binaries because the GitHub text-file operation cannot safely create and verify the complete generated binary/script set. Treat this item as **NOT DONE**, not as a completed cleanup.

### Architecture/privacy quality gate

The existing `tools/architecture_quality_gate.py` checks useful invariants, including package import boundaries, manifest permission constraints, backup exclusions, pinned storage dependencies, and prohibited telemetry dependencies.

The audit did not find a corresponding automated assertion that the integration composition root actually wires Focus checkpoint persistence/recovery. Add a behavior-level integration test and a stable quality gate for this contract only after the implementation is ready. Avoid a brittle source-text assertion that would merely look for a class name.

### Workflow placement

The Android CI workflow and emulator instrumentation job are present on the active integration branch. Their presence on that branch must not be confused with CI coverage on `main`. Check workflow triggers and required status checks on the exact target branch before relying on them for PR protection.

## 5. Readiness gates before integration to main

| Gate | Required evidence | Snapshot status |
|---|---|---|
| Branch ownership | Focus frozen; AI evaluation separate; integration branch preserved | DOCUMENTED |
| Integration CI | Latest run for the exact integration HEAD is green, with unit tests and build steps completed | FAIL at run #567: build/unit PASS; instrumentation FAIL |
| Instrumentation | Relevant Compose, Quran corpus, verifier, and lifecycle tests pass on hosted emulator | NOT YET CONFIRMED for current HEAD |
| Focus persistence | Room repository wired; checkpoint save/restore and recovery tested | OPEN |
| Focus lifecycle | Same-boot, reboot, deadline expiry, permission loss, explicit stop, and process-death behavior tested | OPEN |
| Architecture boundaries | Automated tests cover the app-owned contracts and no cross-module policy coupling | PARTIAL |
| Build reproducibility | Trusted Gradle Wrapper committed and validated | NOT DONE |
| Physical-device behavior | Representative Android/OEM tests and resource measurements recorded | NOT CONFIRMED |
| PR review | Focused PR, exact evidence, limitations, and owner review | NOT OPEN |

A row marked OPEN, NOT DONE, NOT CONFIRMED, or IN PROGRESS is not an approval to integrate.

## 6. Non-disruptive maintenance plan

1. Keep this maintenance branch based on `main`; do not merge, cherry-pick, or push its commits into `feat/tilawa-quran-integration`.
2. Land shared branch-role and contributor-instruction corrections through a focused PR to `main`, if approved.
3. Run #567 has now completed: build/lint/unit/APK job PASS; emulator instrumentation FAIL with two MainActivity assertions. Keep this finding assigned to the active Tilawa workstream; do not modify its source as part of this maintenance scope. Re-check the latest run for the then-current integration HEAD before any later decision.
4. Generate and validate the Gradle Wrapper in a controlled GitHub Actions environment using a trusted Gradle distribution, then commit the complete generated file set in a separate focused change.
5. Extend the architecture quality gate only when the relevant Focus persistence behavior is implemented and can be tested semantically.
6. Review integration through small PRs after its workstream is ready. Never merge automatically; product-owner authorization remains required.

## 7. Audit boundaries

- No application source, Android manifest, dependency, model asset, audio pipeline, UI, or workflow file was changed by this maintenance work.
- No changes were made to `feat/tilawa-quran-integration`, `feat/android-focus-prototype`, `baseline/focus-v1.0.0`, or `feat/ai-local-evaluation`.
- No Android build, unit test, emulator test, or physical-device test was run on this documentation-only branch.
- Legal/administrative permissions are outside this engineering audit. Technical packaging, runtime, privacy, lifecycle, and performance evidence remain engineering concerns.
- This is a point-in-time snapshot. Re-check live GitHub state before acting on any status recorded here.
