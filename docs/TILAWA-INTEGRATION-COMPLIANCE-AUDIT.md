# Tilawa Integration Compliance Audit

- **Status:** Review draft; no product-code changes authorized or made.
- **Repository:** `fsoeltonicode/quran_first`
- **Target baseline:** `main` at `4946b9fdb4ede25edb5be441e5d150c6027a624a`
- **Audited branch:** `feat/tilawa-quran-integration` at `c8ed92d000633e53def057cb9dcee910452b0ded`
- **Comparison:** diverged; 505 commits ahead / 1 behind; merge base `394fe782a1bdf5c42cb6ac92a97434ce371321b6`; 119 changed paths.
- **CI evidence:** Android CI run #601, commit above, created 2027-01-01.
- **Decision:** Do not merge the legacy integration branch. Preserve it as an immutable audit source. Any implementation branch must be created from current `main` and receive only reviewed, selective ports.

## 1. Executive assessment

The legacy branch contains useful implementation assets, but it is not a compliant implementation of the current main-branch Tilawa capability matrix. It already contains user-facing Tilawa UI wiring, while the intended recovery sequence requires build, adapter, contract tests, audio and privacy proof before product UI/Focus integration.

The branch is **not merge-ready**. Its latest mandatory build/unit-test job fails because one of 160 unit tests fails. Kotlin debug/release compilation succeeded in that run; the failing task is `testDebugUnitTest`, not `compileDebugKotlin`. The optional emulator instrumentation job also completed with failure at `connectedDebugAndroidTest`; its XML report artifact is retained, but the streamed log does not identify the individual failing test.

## 2. Baseline and evidence

### 2.0 Important baseline gap — main is currently documentation-only

The recursive tree at the audited main SHA contains 22 tracked files, all repository guidance/documentation/ADR files. It does **not** contain an Android app module, Gradle wrapper/build scripts, manifest, Kotlin source, or test source. The 119-path comparison therefore represents candidate code/configuration/docs that exist only on the divergent legacy branch (or changes made there since the merge base), not code already present in main.

Consequences:
- A new branch created from main will not be buildable until a minimal Android project scaffold and selectively approved source files are brought over.
- The 51 REUSE labels in the inventory mean "candidate source worth carrying from the frozen branch", not "already present in main" or "ready to merge".
- Phase 1 must first establish a minimal, reproducible Android build scaffold on a new branch from main, then restore CI and fix the currently failing test.
- Keep product architecture and decisions from main authoritative; do not import legacy documentation wholesale just to recover buildability.


### 2.1 Source-of-truth hierarchy

1. `main/docs/TILAWA-SDK-CAPABILITY-MATRIX.md` is the binding integration target.
2. `main/docs/adr/0013-tilawa-sdk-platform-adoption.md` and `main/docs/DECISION-REGISTER.md` govern architecture and decision gates.
3. The audited branch is a source of candidate code and historical evidence only. Its old ADR-0012, Stage-A contract and technical audit do not supersede main.
4. A green build proves compilation/tests for that commit only. It does not prove model accuracy, Quran correctness, legal rights, device coverage, or religious qualification.

### 2.2 Exact CI #601 result

- Run: https://github.com/fsoeltonicode/quran_first/actions/runs/53124148753
- Head commit: `c8ed92d000633e53def057cb9dcee910452b0ded`
- Architecture/privacy static gate: PASS.
- `git diff --check`: PASS.
- Debug and release Kotlin compilation: completed successfully.
- Corpus build-time verification: 114 surahs / 6,236 aligned verses; pinned checksums passed.
- Tilawa model, verifier and reference build-time verification: 41,697,136 bytes; all three pinned asset hashes passed.
- Unit tests: **160 completed, 1 failed**.
- Failing test: `RecitationActivityDetectorTest > lockedSdkPositionCanStartSessionWhenEnergyGateIsConservative`, assertion at `RecitationActivityDetectorTest.kt:72`.
- Failing Gradle task: `:app:testDebugUnitTest`.
- Merged-manifest check, release AAB asset check and artifact packaging: SKIPPED because the build job stopped after the unit-test failure.
- Emulator instrumentation job: **FAIL** — `:app:connectedDebugAndroidTest`; emulator booted, tests ran and Gradle reported failing tests. Individual test names are not in the streamed log; inspect uploaded XML artifact before assigning root cause.

### 2.3 Failure analysis — precise, not speculative

The failing test calls `markSpeechStarted(100L)`, then feeds 100 ms silent chunks with offsets 200, 300 and 400 ms. It expects `NONE` at offset 300 and `AYAH_END_DETECTED` at offset 400.

The detector calculates `chunkEndMs = offsetMs + chunkDuration` and compares `chunkEndMs - lastSpeechEndMs` with `endSilenceMs`. With a 100 ms chunk and a 300 ms threshold, the implementation reaches the threshold at the chunk whose offset is 300 ms, one chunk earlier than the test expects.

This is a **timestamp-contract disagreement** until the semantics of `AudioChunk.offsetMs` and Tilawa position `timeMs` are explicitly fixed as chunk-start, chunk-end, or event-time. Do not blindly change the test or detector. First define the timeline invariant, then add boundary tests at threshold-minus-one-chunk, exact threshold, and threshold-plus-one-chunk. This is the direct cause of CI #601 failure visible in the logs.

The earlier run #338 Kotlin compile failure is historical and is not the cause of #601. #601 also has a separate emulator instrumentation failure; the artifact is retained, but the specific failing instrumentation test has not yet been identified from the streamed log.

### 2.4 Other material findings

- `QuranFirstRoot.kt` already contains Tilawa UI, word highlighting and auto-advance behavior. This is premature relative to the new recovery gates; do not port it in the first integration increments.
- `TilawaSdkGateway` routes passage-scoped evaluation through `startMemorization()`; activity-type semantics require explicit SDK contract tests.
- Gateway/verifier do not yet cover the full main matrix: free recitation, capabilities registry, full position/checker mapping, raw unknown-event preservation, mistakes reconciliation, loading progress, configurable provider/thread policy, and multi-surah orchestration are not evidenced as complete.
- Existing verifier supports a constrained single-surah passage and rejects cross-surah input. Multi-surah must be app-owned sequential sessions with a durable cursor, never silent truncation.
- Existing audio source is user-started, mono PCM16/16 kHz converted to Float32 and emitted in 100 ms chunks. That is a useful base, not proof of robust interruption, device-route, timing, silence, buffer-cleanup or physical-device behavior.
- Manifest source uses `tools:node="remove"` for the transitive INTERNET permission. This is promising but the merged-manifest CI check was skipped in #601. Runtime network observation remains unproven.
- Build downloads pinned assets/corpus at build time and verifies hashes. That is not runtime download, but provenance, licensing, reproducibility and release packaging still need explicit review.
- Diagnostic journal/exporter are local-oriented and claim not to store audio/transcripts; inspect the exact exported fields, retention, user consent and any identifiers before enabling them.
- No code in this branch is evidence that DEC-011/012 are closed. No production QUALIFIED, verified progress or Focus unlock may be produced from SDK events.

## 3. File-by-file inventory (119 changed paths)

Status meanings:
- **REUSE:** candidate may be selectively carried after baseline/dependency checks.
- **ADAPT:** useful but must change or gain tests to meet main.
- **REBUILD:** replace the artifact/approach because its evidence or assumptions are stale.
- **DISCARD:** do not port into the new Tilawa workstream. This does not delete it from the frozen legacy branch.

| File | Decision | Audit disposition |
|---|---|---|
| `.github/workflows/android-ci.yml` | **ADAPT** | Workflow berharga; tambah matriks gate yang terpisah dan jangan menganggap optional emulator sebagai required. |
| `README.md` | **ADAPT** | Perbarui ke baseline main dan status integrasi yang benar. |
| `app/build.gradle.kts` | **ADAPT** | SDK/asset pin dan build-time fetch perlu audit provenance, cache, variant, size, reproducibility. |
| `app/schemas/README.md` | **REUSE** | Konfigurasi/build metadata; pertahankan setelah kompatibilitas terhadap main diverifikasi. |
| `app/src/androidTest/java/com/quranfirst/app/MainActivityTest.kt` | **ADAPT** | Review ulang test UI terhadap baseline main sebelum dipindahkan. |
| `app/src/androidTest/java/com/quranfirst/app/TargetAppPickerCardTest.kt` | **ADAPT** | Review ulang test UI terhadap baseline main sebelum dipindahkan. |
| `app/src/androidTest/java/com/quranfirst/app/application/verification/TilawaRecordingControllerLifecycleTest.kt` | **ADAPT** | Pertahankan test seam; tambah assertion sesuai capability matrix dan bukti offline. |
| `app/src/androidTest/java/com/quranfirst/app/data/quran/QuranCorpusRepositoryRuntimeTest.kt` | **ADAPT** | Pertahankan test seam; tambah assertion sesuai capability matrix dan bukti offline. |
| `app/src/androidTest/java/com/quranfirst/app/data/verification/TilawaV6AssetRuntimeTest.kt` | **ADAPT** | Pertahankan test seam; tambah assertion sesuai capability matrix dan bukti offline. |
| `app/src/androidTest/java/com/quranfirst/app/platform/android/focus/AndroidLaunchableTargetAppCatalogTest.kt` | **REUSE** | Uji subsistem Focus terpisah; jangan jadikan bukti integrasi Tilawa. |
| `app/src/androidTest/java/com/quranfirst/app/presentation/QuranWordAlignmentRuntimeTest.kt` | **ADAPT** | Pertahankan test seam; tambah assertion sesuai capability matrix dan bukti offline. |
| `app/src/main/AndroidManifest.xml` | **ADAPT** | tools:node=remove untuk INTERNET perlu dibuktikan pada merged manifest dan runtime. |
| `app/src/main/assets/tilawa/ATTRIBUTION.txt` | **ADAPT** | Pertahankan metadata/hash; clearance hak distribusi harus mendahului packaging. |
| `app/src/main/assets/tilawa/QURAN-JSON-LICENSE.txt` | **ADAPT** | Pertahankan metadata/hash; clearance hak distribusi harus mendahului packaging. |
| `app/src/main/assets/tilawa/v6/README.md` | **ADAPT** | Pertahankan metadata/hash; clearance hak distribusi harus mendahului packaging. |
| `app/src/main/java/com/quranfirst/app/MainActivity.kt` | **ADAPT** | Sudah ada UI/wiring; ekstrak kembali menjadi boundary aplikasi setelah adapter lulus, jangan bawa UI dulu. |
| `app/src/main/java/com/quranfirst/app/application/focus/FocusDiagnosticRecorder.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/application/focus/FocusPrototypeCoordinator.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/application/focus/FocusSessionCheckpoint.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/application/focus/FocusSessionController.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/application/focus/FocusSessionStateStore.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/application/focus/FocusTargetAppSelectionCoordinator.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/application/verification/RecitationActivityDetector.kt` | **ADAPT** | CI #601 gagal pada kontrak waktu silence; tetapkan semantik offset sebelum mengubah test/implementasi. |
| `app/src/main/java/com/quranfirst/app/application/verification/TilawaRecordingController.kt` | **ADAPT** | Koordinator aplikasi ada; uji cancellation, lifecycle, permission, terminal-once dan fail-closed. |
| `app/src/main/java/com/quranfirst/app/data/local/DatabasePassphraseProvider.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/data/local/FocusPreferencesStore.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/data/local/FocusSessionDao.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/data/local/FocusSessionEntity.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/data/local/QuranFirstDatabase.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/data/local/RoomFocusSessionRepository.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/data/quran/QuranCorpusRepository.kt` | **ADAPT** | Mapping Quran MSI ke Hafs/Uthmani harus versioned, checksummed, dan diuji edge case. |
| `app/src/main/java/com/quranfirst/app/data/verification/TilawaLocalAssetBundle.kt` | **REUSE** | Integrity preflight dan cache hash merupakan fondasi; audit urutan preflight sebelum SDK/cache. |
| `app/src/main/java/com/quranfirst/app/data/verification/TilawaLocalRecitationVerifier.kt` | **ADAPT** | Port awal; belum memenuhi free recitation, capabilities, full event model dan multi-surah orchestration. |
| `app/src/main/java/com/quranfirst/app/data/verification/TilawaSdkGateway.kt` | **ADAPT** | Port awal; belum memenuhi free recitation, capabilities, full event model dan multi-surah orchestration. |
| `app/src/main/java/com/quranfirst/app/diagnostics/DiagnosticReport.kt` | **ADAPT** | Audit minimisasi data, retention, export consent, redaction, no audio/transcript/voice-derived fields. |
| `app/src/main/java/com/quranfirst/app/diagnostics/TilawaSessionFeedback.kt` | **ADAPT** | Audit minimisasi data, retention, export consent, redaction, no audio/transcript/voice-derived fields. |
| `app/src/main/java/com/quranfirst/app/domain/focus/FocusAccessRecovery.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/domain/focus/FocusAccessTimer.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/domain/focus/FocusEngine.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/domain/verification/LocalRecitationVerifier.kt` | **ADAPT** | Port awal; belum memenuhi free recitation, capabilities, full event model dan multi-surah orchestration. |
| `app/src/main/java/com/quranfirst/app/platform/android/QuranFirstApplication.kt` | **ADAPT** | Sudah ada UI/wiring; ekstrak kembali menjadi boundary aplikasi setelah adapter lulus, jangan bawa UI dulu. |
| `app/src/main/java/com/quranfirst/app/platform/android/audio/AndroidMicrophoneAudioSource.kt` | **ADAPT** | Fondasi audio; uji sample offsets, interruptions, route changes, cancellation dan buffer cleanup. |
| `app/src/main/java/com/quranfirst/app/platform/android/diagnostics/AndroidDiagnosticExporter.kt` | **ADAPT** | Audit minimisasi data, retention, export consent, redaction, no audio/transcript/voice-derived fields. |
| `app/src/main/java/com/quranfirst/app/platform/android/diagnostics/AndroidLocalDiagnosticJournal.kt` | **ADAPT** | Audit minimisasi data, retention, export consent, redaction, no audio/transcript/voice-derived fields. |
| `app/src/main/java/com/quranfirst/app/platform/android/focus/AndroidFocusPrototypeGateway.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/platform/android/focus/AndroidLaunchableTargetAppCatalog.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/platform/android/focus/BlockingOverlayHost.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/platform/android/focus/FocusAccess.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/platform/android/focus/FocusSessionService.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/platform/android/focus/ManualOverlayTestHost.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/platform/android/focus/SelectedTargetAppResolver.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/platform/android/focus/TargetAppPresentation.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/platform/android/security/AndroidKeystoreDatabasePassphraseProvider.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/presentation/QuranFirstRoot.kt` | **ADAPT** | Sudah ada UI/wiring; ekstrak kembali menjadi boundary aplikasi setelah adapter lulus, jangan bawa UI dulu. |
| `app/src/main/java/com/quranfirst/app/presentation/QuranWordAligner.kt` | **ADAPT** | Mapping Quran MSI ke Hafs/Uthmani harus versioned, checksummed, dan diuji edge case. |
| `app/src/main/java/com/quranfirst/app/presentation/focus/QuranFirstHome.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/presentation/focus/TargetAppPickerCard.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/main/java/com/quranfirst/app/ui/theme/Color.kt` | **REUSE** | Resource UI umum; tidak terkait engine, port hanya bila diperlukan. |
| `app/src/main/java/com/quranfirst/app/ui/theme/Theme.kt` | **REUSE** | Resource UI umum; tidak terkait engine, port hanya bila diperlukan. |
| `app/src/main/res/values/strings.xml` | **REUSE** | Resource UI umum; tidak terkait engine, port hanya bila diperlukan. |
| `app/src/main/res/values/styles.xml` | **REUSE** | Resource UI umum; tidak terkait engine, port hanya bila diperlukan. |
| `app/src/main/res/xml/data_extraction_rules.xml` | **REUSE** | Resource UI umum; tidak terkait engine, port hanya bila diperlukan. |
| `app/src/test/java/com/quranfirst/app/application/focus/FocusDiagnosticRecorderTest.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/test/java/com/quranfirst/app/application/focus/FocusPrototypeCoordinatorTest.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/test/java/com/quranfirst/app/application/focus/FocusSessionControllerTest.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/test/java/com/quranfirst/app/application/focus/FocusSessionStateStoreTest.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/test/java/com/quranfirst/app/application/verification/RecitationActivityDetectorTest.kt` | **ADAPT** | CI #601 gagal pada kontrak waktu silence; tetapkan semantik offset sebelum mengubah test/implementasi. |
| `app/src/test/java/com/quranfirst/app/data/verification/TilawaLocalRecitationVerifierTest.kt` | **ADAPT** | Port awal; belum memenuhi free recitation, capabilities, full event model dan multi-surah orchestration. |
| `app/src/test/java/com/quranfirst/app/data/verification/TilawaStageAFindingMapperTest.kt` | **ADAPT** | Test ada; lengkapi sesuai kontrak main dan bukti edge-case. |
| `app/src/test/java/com/quranfirst/app/diagnostics/DiagnosticReportJsonTest.kt` | **ADAPT** | Audit minimisasi data, retention, export consent, redaction, no audio/transcript/voice-derived fields. |
| `app/src/test/java/com/quranfirst/app/domain/focus/FocusAccessRecoveryTest.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/test/java/com/quranfirst/app/domain/focus/FocusAccessTimerTest.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/test/java/com/quranfirst/app/domain/focus/FocusEngineTest.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/test/java/com/quranfirst/app/domain/verification/AudioChunkTest.kt` | **ADAPT** | Kontrak domain harus tetap SDK/Android-neutral dan mendukung free/passage requests. |
| `app/src/test/java/com/quranfirst/app/platform/android/audio/Pcm16FloatConverterTest.kt` | **ADAPT** | Fondasi audio; uji sample offsets, interruptions, route changes, cancellation dan buffer cleanup. |
| `app/src/test/java/com/quranfirst/app/platform/android/diagnostics/AndroidLocalDiagnosticJournalTest.kt` | **ADAPT** | Audit minimisasi data, retention, export consent, redaction, no audio/transcript/voice-derived fields. |
| `app/src/test/java/com/quranfirst/app/platform/android/focus/FocusAccessTest.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/test/java/com/quranfirst/app/platform/android/focus/LaunchableTargetAppLabelTest.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/test/java/com/quranfirst/app/platform/android/focus/TargetAppPresentationTest.kt` | **REUSE** | Modul Focus/persistence/security terpisah; tetap di boundary sendiri, tidak terhubung ke Tilawa. |
| `app/src/test/java/com/quranfirst/app/presentation/QuranWordAlignerTest.kt` | **ADAPT** | Mapping Quran MSI ke Hafs/Uthmani harus versioned, checksummed, dan diuji edge case. |
| `build.gradle.kts` | **REUSE** | Konfigurasi/build metadata; pertahankan setelah kompatibilitas terhadap main diverifikasi. |
| `docs/02-user-flow.md` | **DISCARD** | Gunakan versi canonical dari main; jangan port perubahan lama di atas dokumen baseline. |
| `docs/03-product-requirements.md` | **DISCARD** | Gunakan versi canonical dari main; jangan port perubahan lama di atas dokumen baseline. |
| `docs/04-android-first-platform-assessment.md` | **DISCARD** | Gunakan versi canonical dari main; jangan port perubahan lama di atas dokumen baseline. |
| `docs/05-technical-architecture.md` | **DISCARD** | Gunakan versi canonical dari main; jangan port perubahan lama di atas dokumen baseline. |
| `docs/06-quran-data-progress-specification.md` | **DISCARD** | Gunakan versi canonical dari main; jangan port perubahan lama di atas dokumen baseline. |
| `docs/07-ai-recitation-verification-specification.md` | **DISCARD** | Gunakan versi canonical dari main; jangan port perubahan lama di atas dokumen baseline. |
| `docs/08-stage-a-tilawa-contract.md` | **ADAPT** | Materi berguna, tetapi rekonsiliasi ke keputusan dan matrix main diperlukan. |
| `docs/08-ui-ux-specification.md` | **DISCARD** | Gunakan versi canonical dari main; jangan port perubahan lama di atas dokumen baseline. |
| `docs/09-data-privacy-specification.md` | **DISCARD** | Gunakan versi canonical dari main; jangan port perubahan lama di atas dokumen baseline. |
| `docs/10-testing-release-plan.md` | **DISCARD** | Gunakan versi canonical dari main; jangan port perubahan lama di atas dokumen baseline. |
| `docs/11-diagnostic-recorder-specification.md` | **ADAPT** | Audit minimisasi data, retention, export consent, redaction, no audio/transcript/voice-derived fields. |
| `docs/12-tilawa-corpus-poc.md` | **ADAPT** | Materi berguna, tetapi rekonsiliasi ke keputusan dan matrix main diperlukan. |
| `docs/AI-HANDOFF.md` | **DISCARD** | Gunakan versi canonical dari main; jangan port perubahan lama di atas dokumen baseline. |
| `docs/ANDROID-ARCHITECTURE-CLEANUP-QUALITY-GATE.md` | **ADAPT** | Materi berguna, tetapi rekonsiliasi ke keputusan dan matrix main diperlukan. |
| `docs/ANDROID-ARCHITECTURE-CLEANUP-STAGE-1.md` | **ADAPT** | Materi berguna, tetapi rekonsiliasi ke keputusan dan matrix main diperlukan. |
| `docs/ANDROID-FOCUS-TIMER-IMPLEMENTATION.md` | **REUSE** | Simpan sebagai referensi Focus terpisah; validasi aktualitas sebelum dijadikan acceptance. |
| `docs/DECISION-REGISTER.md` | **DISCARD** | Main memiliki Decision Register otoritatif; jangan menimpa baseline dengan versi branch. |
| `docs/FOCUS-TEST-LOG.md` | **REUSE** | Simpan sebagai referensi Focus terpisah; validasi aktualitas sebelum dijadikan acceptance. |
| `docs/PROTOTYPE-ANDROID-FEASIBILITY.md` | **ADAPT** | Materi berguna, tetapi rekonsiliasi ke keputusan dan matrix main diperlukan. |
| `docs/RESEARCH-REFERENCES.md` | **ADAPT** | Materi berguna, tetapi rekonsiliasi ke keputusan dan matrix main diperlukan. |
| `docs/TILAWA-V6-LOCAL-TEST.md` | **ADAPT** | Materi berguna, tetapi rekonsiliasi ke keputusan dan matrix main diperlukan. |
| `docs/TILAWA-V6-TECHNICAL-AUDIT-NEXT-JOBS.md` | **REBUILD** | Dokumen audit lama memiliki run #338; ganti dengan bukti run #601 dan matrix main. |
| `docs/adr/0001-ui-framework-jetpack-compose.md` | **DISCARD** | Jangan port otomatis ke pekerjaan Tilawa; simpan di branch arsip sebagai histori keputusan lama. |
| `docs/adr/0002-local-persistence-room-datastore.md` | **DISCARD** | Jangan port otomatis ke pekerjaan Tilawa; simpan di branch arsip sebagai histori keputusan lama. |
| `docs/adr/0003-dependency-injection-manual-constructor.md` | **DISCARD** | Jangan port otomatis ke pekerjaan Tilawa; simpan di branch arsip sebagai histori keputusan lama. |
| `docs/adr/0004-on-device-ai-runtime-sherpa-onnx.md` | **DISCARD** | Jangan port otomatis ke pekerjaan Tilawa; simpan di branch arsip sebagai histori keputusan lama. |
| `docs/adr/0005-android-focus-runtime-session-lifecycle.md` | **DISCARD** | Jangan port otomatis ke pekerjaan Tilawa; simpan di branch arsip sebagai histori keputusan lama. |
| `docs/adr/0006-limited-supported-target-app-picker.md` | **DISCARD** | Jangan port otomatis ke pekerjaan Tilawa; simpan di branch arsip sebagai histori keputusan lama. |
| `docs/adr/0007-user-mediated-system-app-picker.md` | **DISCARD** | Jangan port otomatis ke pekerjaan Tilawa; simpan di branch arsip sebagai histori keputusan lama. |
| `docs/adr/0008-in-app-launcher-catalog-picker.md` | **DISCARD** | Jangan port otomatis ke pekerjaan Tilawa; simpan di branch arsip sebagai histori keputusan lama. |
| `docs/adr/0009-android-focus-temporary-access-timer.md` | **DISCARD** | Jangan port otomatis ke pekerjaan Tilawa; simpan di branch arsip sebagai histori keputusan lama. |
| `docs/adr/0010-focus-session-persistence-and-recovery.md` | **DISCARD** | Jangan port otomatis ke pekerjaan Tilawa; simpan di branch arsip sebagai histori keputusan lama. |
| `docs/adr/0011-local-data-encryption-key-lifecycle-and-backup.md` | **DISCARD** | Jangan port otomatis ke pekerjaan Tilawa; simpan di branch arsip sebagai histori keputusan lama. |
| `docs/adr/0012-tilawa-v6-android-sdk.md` | **ADAPT** | Rekonsiliasi ke ADR-0013 dan capability matrix main; jangan menyalin keputusan yang duplikat. |
| `gradle.properties` | **REUSE** | Konfigurasi/build metadata; pertahankan setelah kompatibilitas terhadap main diverifikasi. |
| `settings.gradle.kts` | **REUSE** | Konfigurasi/build metadata; pertahankan setelah kompatibilitas terhadap main diverifikasi. |
| `tools/architecture_quality_gate.py` | **REUSE** | Gate statis berguna; validasi cakupan, false negatives dan integrasi CI. |
| `tools/check_merged_manifest.py` | **REUSE** | Gate statis berguna; validasi cakupan, false negatives dan integrasi CI. |

**Inventory count:** 119 paths — ADAPT 45, REUSE 51, DISCARD 22, REBUILD 1. This is a path-level disposition of every changed file; it is not a claim that every line of all 119 files has passed code review. Critical Tilawa, audio, manifest, UI, diagnostics and CI paths were inspected directly; all remaining files are assigned by module boundary and must receive code-owner review before selective port.

## 4. Compliance test plan against main

A test is PASS only when the test ran against the exact commit and its raw report/log is retained. A plan, manual checklist or source-level inspection is not a test result.

| ID | Main requirement / test | Expected result | Required evidence | Current status |
|---|---|---|---|---|
| CI-01 | Clean debug/release build, lint, unit tests, APK and AAB | All tasks pass on one immutable SHA | GitHub Actions run + artifacts + test reports | **FAIL** — #601, one unit test failed; downstream manifest/AAB skipped |
| CI-02 | Architecture and dependency boundaries | No SDK/Android imports in domain/application; static gate passes | Quality-gate output + import scan | **PASS** static gate #601; full review pending |
| LIFE-01 | Runtime create/dispose/repeated init | No leaks, duplicate sessions or stale runtime; deterministic disposal | Unit/contract tests, lifecycle traces | NOT RUN / incomplete |
| MODEL-01 | Model identity and capability discovery | SDK/model/version/tier/backend/reference/checksum surfaced without fabricated fields | Contract tests + runtime snapshot | NOT IMPLEMENTED / not evidenced |
| FREE-01 | Free recitation | Session starts without a declared passage; position remains nullable until locked | SDK adapter tests for free path | NOT IMPLEMENTED |
| PASS-01 | Declared passage validation | Valid one-surah range accepted; empty, reversed, invalid and cross-surah inputs fail closed | Parameterized contract tests | PARTIAL — single-surah path exists |
| JOURNEY-01 | Multi-surah journey | Sequential sessions, app-owned cursor, resume after process interruption; no SDK cross-surah passage | Orchestrator tests + persistence/recovery test | NOT IMPLEMENTED / not evidenced |
| POS-01 | Position state mapping | acquiring/locked/ambiguous/lost, candidates, hypotheses, relocation, hold and withdrawn words preserved | Golden event fixtures + mapping tests | PARTIAL / incomplete |
| CHECK-01 | Checker classes and transitions | wrong_word, omitted_word, added_word, skipped_passage; suspected/confirmed/resolved/uncertain/due/occurrence fields preserved | Golden event fixtures + state-machine tests | PARTIAL / incomplete |
| EVENT-01 | Unknown event/schema evolution | Preserve exact raw JSON/type/version; unknown states become UNCERTAIN, never success | Unknown-event fixture tests | NOT IMPLEMENTED / not evidenced |
| EVENT-02 | Event stream vs push/end result reconciliation | Deterministic dedupe, terminal events retained, exactly one terminal assessment | Fake SDK contract tests incl duplicate/late terminal | PARTIAL / requires coverage |
| POLICY-01 | Session policy serialization/defaults | confirm, minConfidence, countSelfCorrections, evidenceMs and pronunciation filters validated; pronunciation stays disabled | Serialization tests + capability tests | PARTIAL / incomplete |
| AUDIO-01 | Audio contract | Mono 16 kHz Float32, finite bounded chunks, monotonic sequence and sample-derived offsets | Unit tests + captured metadata only (no audio) | PARTIAL — converter/source exists |
| AUDIO-02 | Silence/noise/clipping/level/timing | No false end or false start; exact threshold boundary behavior defined | Deterministic waveform fixtures + boundary tests | **FAIL** — CI #601 detector timing assertion |
| AUDIO-03 | Permission/lifecycle/interruption | Explicit user consent; permission revoke, route change, stop, cancellation and dead recorder become distinct technical states | Android instrumentation tests + lifecycle logs | PARTIAL / not evidenced |
| AUDIO-04 | Buffer safety | No persistent raw recording; buffers cleared on normal, cancellation and failure paths | Code review + instrumentation/heap evidence | PARTIAL / review required |
| ASSET-01 | Model/verifier/reference integrity | Exact byte sizes and SHA-256 verified before SDK init | Build log + runtime cold/cache tests | **PASS at build time** #601 for 41,697,136 bytes |
| ASSET-02 | Cache integrity/recovery | Same-length wrong-hash cache rejected; missing/corrupt assets fail closed; no runtime fetch | Instrumented cold/warm/corrupt cache tests | NOT RUN / incomplete |
| PRIV-01 | Merged manifest | INTERNET absent after all dependency merges | Merged-manifest report from exact release/debug variants | NOT RUN — #601 skipped |
| PRIV-02 | Runtime no-egress | No network egress during init, inference, end, error, cold/warm cache | Device/emulator packet capture and endpoint inventory | NOT RUN |
| PRIV-03 | Telemetry/evidence/report prohibition | telemetry=false on every creation path; no recording/report/sendReport calls; no audio/transcript/voice-derived egress | Static scan + runtime network capture + SDK config test | PARTIAL static only |
| MAP-01 | Tilawa Hafs/Uthmani to Quran First MSI mapping | Versioned/checksummed unique mapping for word, ayah and page; basmala/repeated words/orthographic variants handled; unmapped coordinate fails closed | Golden corpus fixtures + mapping report | PARTIAL — aligner and tests exist |
| MISTAKE-01 | mistakes() reconciliation | Summary reconciles with event stream; no-mistakes is never treated as proof of correctness | SDK fake + integration contract test | NOT IMPLEMENTED / not evidenced |
| LOAD-01 | Loading progress | Model/reference/cache progress accurately surfaced without blocking UI | Fake progress stream + runtime load trace | NOT IMPLEMENTED / not evidenced |
| DEVICE-01 | Runtime provider/performance | CPU baseline; XNNPACK/NNAPI only if SDK supports and device benchmark demonstrates benefit | Low/mid/high physical-device benchmark, thermal/memory/latency | NOT RUN |
| UI-01 | User-facing recording state | Permission, recording, provisional, processing, terminal, uncertain, failure and cancellation truthful; no UI before core gates | Compose tests + user-flow review | PREMATURE in legacy branch; defer |
| FOCUS-01 | Focus isolation | No SDK adapter path can write progress, unlock Focus or change timer | Negative architecture test + integration test | Static boundary appears intended; runtime integration not accepted |
| QUAL-01 | Qualification policy | DEC-011/012 remain BLOCKED until authorized reviewer/protocol approval; fail closed | Signed reviewer/policy evidence and controlled evaluation report | BLOCKED by decision |
| TAJ-01 | Pronunciation/tajwid | Preserve SDK class metadata in capability layer; product features disabled pending DEC-013 | Per-class fixtures and approval evidence | DEFERRED by decision |
| LEGAL-01 | SDK/model/reference/data rights | Written rights and attribution for use, redistribution and intended commercial distribution | Legal/provenance approval pack | BLOCKED / not evidenced |

## 5. Required adapter contract before product integration

The new adapter should expose only Quran First-owned interfaces. Minimum conceptual surface:

- Engine: initialize, model identity, capability registry, create session, dispose.
- Request: free recitation OR declared passage.
- Session: events, pushAudio, end, mistakes, isEnded, dispose, loading progress.
- Events: capabilities, complete position state, checker state, unknown(raw type + raw JSON), typed technical failure.
- Policy: validated app-owned settings mapped explicitly to SDK options.
- Multi-surah journey: orchestrator owns one-surah session sequencing and cursor persistence.
- Outcome: live feedback is provisional; one terminal assessment is emitted only after end/drain; unknown/ambiguous/incomplete input cannot become MATCHED.

The gateway must not call UI, Focus, progress persistence or qualification policy. Only the application coordinator may consume the terminal assessment; qualification stays disabled while DEC-011/012 are open.

## 6. Ordered recovery plan

### Phase 0 — Freeze and evidence (now)
- Keep `feat/tilawa-quran-integration` untouched.
- Preserve #601 logs and emulator outcome.
- Do not merge/rebase the 505-commit divergent history.
- Create a new work branch from current main only after this plan is approved.

### Phase 1 — Restore deterministic CI (P0)
- Resolve the audio timestamp invariant implicated by `RecitationActivityDetectorTest`.
- Add explicit tests for event timestamp vs chunk start/end and silence threshold boundaries.
- Run lint, all unit tests and debug APK; require a green run on the exact commit.
- Do not make unrelated product changes.

**Exit gate:** compile, lint, all unit tests, debug APK all PASS; one failure means stop.

### Phase 2 — Complete SDK adapter (P0)
- Verify upstream SDK 3.1.0 API semantics against pinned sources/docs.
- Implement free recitation and declared passage as distinct request types.
- Implement model identity/capabilities without inventing missing SDK metadata.
- Map all position/checker event fields and preserve unknown raw JSON.
- Reconcile stream/push/end events and mistakes(); emit exactly one terminal event.
- Validate all policy options; keep pronunciation disabled.
- Add explicit typed errors and lifecycle handling.

**Exit gate:** adapter contract test suite passes without UI/Focus/progress wiring.

### Phase 3 — Contract and orchestration tests (P0/P1)
- Fake SDK with deterministic event fixtures.
- Cover lifecycle, every position/checker state, unknown events, duplicate/late terminal, empty audio, exception, cancellation, one-surah validation and multi-surah cursor.
- Prove provisional events cannot reach qualification.
- Prove no direct progress/Focus side effects.

**Exit gate:** complete traceable contract suite passes; no unknown-event path can become success.

### Phase 4 — Native audio (P1)
- Keep capture adapter independent of Tilawa gateway.
- Explicit permission/user action and visible recording state.
- Enforce mono 16 kHz Float32, bounded chunks, sequence and sample-derived offsets.
- Handle silence, clipping, low level, interruption, permission revoke, route change, lifecycle and cancellation.
- Clear transient buffers on all paths; never persist raw audio.

**Exit gate:** unit + Android instrumentation tests pass; audio timestamps are unambiguous and deterministic.

### Phase 5 — Privacy, offline and asset rights (P1; legal review can run in parallel)
- Verify merged manifest for every relevant variant and ensure INTERNET is absent.
- Capture runtime network behavior during init/inference/end/error/cold/warm cache.
- Prove telemetry/evidence/report APIs are disabled/not called.
- Audit transitive dependencies, SBOM and endpoint behavior.
- Resolve rights for SDK, model, verifier, reference, corpus and native runtime before packaging/release.

**Exit gate:** no unexplained egress, manifest proof retained, asset rights documented. If INTERNET cannot be removed or any user data egresses, stop integration.

### Phase 6 — Quran mapping and physical-device feasibility (P2)
- Build a versioned/checksummed Tilawa-to-MSI coordinate mapping.
- Test basmala, repeated words, orthographic variants, word numbering, ayah/page boundaries and unmapped coordinates.
- Benchmark CPU baseline and only then eligible alternative providers on representative low/mid/high physical devices.
- Record latency, memory, thermal, battery and recovery; do not treat performance as accuracy.

**Exit gate:** mapping suite passes and device report is tied to commit, SDK version, asset hashes and device.

### Phase 7 — Product UI vertical slice (P3; last)
- Only after Phases 1–6 pass, wire app-owned coordinator and honest UI states.
- No direct SDK imports in UI.
- No Focus unlock or verified progress while DEC-011/012 remain blocked.
- Do not enable pronunciation/tajwid until DEC-013 is closed.

**Exit gate:** UI tests prove cancellation/failure cannot advance progress and provisional feedback cannot qualify.

## 7. Branch and change-control policy

- Legacy branch remains frozen; no force-push, rebase, merge or deletion.
- Proposed implementation branch name: `feat/tilawa-mainline-adapter`, based on the exact current `main` SHA at branch creation.
- Port only individual reviewed commits/files; do not merge the legacy branch wholesale.
- Each phase gets a small PR with test evidence and traceability to matrix rows.
- Main is updated only through reviewed PRs.
- This audit document is a proposal for review; it does not approve production qualification, legal distribution, or UI/Focus integration.

## 8. Approval gates requested

Approval is needed for the recovery sequence and selective-port policy. Approval of this engineering plan does **not** close DEC-011, DEC-012, DEC-013 or legal rights gates. Those require their separately authorized reviewers and evidence.

## 9. Source links

- Main capability matrix: `docs/TILAWA-SDK-CAPABILITY-MATRIX.md`
- Main adoption ADR: `docs/adr/0013-tilawa-sdk-platform-adoption.md`
- Main decision register: `docs/DECISION-REGISTER.md`
- CI run #601: https://github.com/fsoeltonicode/quran_first/actions/runs/53124148753
- Audited branch: https://github.com/fsoeltonicode/quran_first/tree/feat/tilawa-quran-integration
- Audited head commit: https://github.com/fsoeltonicode/quran_first/commit/c8ed92d000633e53def057cb9dcee910452b0ded