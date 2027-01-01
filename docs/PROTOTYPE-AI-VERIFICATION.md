
# Tilawa Integration and AI Verification Evidence Plan

**Status:** Tilawa Android SDK 3.1.0 selected as canonical engine; validation, licensing and production qualification gates remain open.  
**Target:** Adult Indonesian users, Hafs 'an 'Asim; MSI Usmani display reference subject to rights and mapping validation.  
**Deployment objective:** On-device inference only.  
**Decision authority:** Product owner + qualified Quran reviewers + Android/ML engineering + privacy/legal reviewer.

## 1. Purpose

This workstream validates the selected Tilawa engine and Quran First adapter. It does not choose a competing primary ASR engine. The pinned SDK provides free-recitation tracking, declared-passage tracking, live positions, checker events, optional pronunciation classes, session policies, audio push, model metadata and lifecycle APIs.

The evidence must establish:
- whether the pinned SDK and adapter behave correctly for free recitation and bounded memorization passages;
- how well the engine tracks position and detects supported content errors for adult Indonesian Hafs readers;
- the false-qualified, false-not-qualified, uncertainty and technical-failure rates under a pre-registered protocol;
- whether supported pronunciation classes can eventually be enabled safely, one class at a time;
- offline operation, commercial distribution rights, device compatibility, memory, latency, battery and thermal behavior.

This is not a religious authority, a substitute for a qualified Quran teacher, a guarantee of perfect recitation recognition, or an automatic Focus-unlock mechanism.

## 2. Selected engine and exact inputs

- Android dependency: §dev.tilawa:tilawa-android:3.1.0§, exact pin.
- Stream model: §tilawa-v6-lite-int8@2§, 25,730,001 bytes, SHA-256 §fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0§.
- Mandatory verifier: §tilawa-v6-verifier-int8@2§, 13,692,713 bytes, SHA-256 §292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a§.
- Quran reference: §ref-v6-45.json§, 2,274,422 bytes, SHA-256 §09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08§.
- Combined pinned asset size: 41,697,136 bytes, excluding native runtime and APK overhead.
- SDK documentation identifies the Android SDK as experimental and specifies minSdk 24. Verify the actual Quran First minSdk and supported device matrix at each candidate build.

Any SDK, model, verifier, reference, native runtime, preprocessing, policy or adapter change requires a new versioned evidence record and targeted regression.

## 3. Capability coverage to validate

1. Runtime create/dispose, model identity, SDK version and capabilities event.
2. Free recitation and declared-passage sessions.
3. Position states: acquiring, locked, ambiguous and lost; expected/observed candidates, hypotheses, hold, relocation and withdrawn words.
4. Checker classes: wrong_word, omitted_word, added_word and skipped_passage.
5. Checker lifecycle: suspected, confirmed, resolved and uncertain, including late resolution of omitted/skipped content.
6. Session policy: confirmation timing, minimum confidence, self-correction handling, evidence window and pronunciation class filters.
7. Audio push, event collection, explicit end, mistake summary and dispose.
8. Loading progress, asset/cache recovery, typed failures and cancellation.
9. Unknown event preservation through raw JSON and forward-compatible event mapping.
10. Runtime providers CPU/XNNPACK/NNAPI only where supported and benchmarked.
11. Pronunciation Mode classes as a separate research track; product enablement remains off until DEC-013 closes.
12. Cross-surah product journeys as sequential one-surah SDK sessions with an app-owned cursor; do not assume a single SDK passage spans surahs.

## 4. Privacy and data handling

- Raw audio stays on the test device and is never uploaded for inference, transcription, scoring, debugging, model training, review or support.
- No transcript, phoneme, embedding, confidence, position, checker event, passage-linked diagnostic or raw tensor is transmitted.
- Explicitly set SDK telemetry to false on every runtime creation path.
- Do not invoke SDK report upload APIs or enable evidence recording for normal sessions.
- Initially use Quran First's app-owned 16 kHz mono microphone pipeline; capture starts only after explicit user action and visible recording UI.
- Prefer ephemeral in-memory audio. Clear buffers after push, completion, cancellation, failure and teardown.
- Use local checksum-verified assets and a local file URI; inspect merged manifest and actual runtime network traffic.
- Model asset acquisition, if later changed, is a separate inbound-only flow and must not transmit recitation data or stable user/device identifiers.
- Research recordings require informed consent, lawful basis, access controls, retention/deletion date and no secondary use without separate permission. Never add raw recordings to GitHub or CI.

## 5. Dataset governance and partitions

Collect only from consenting adults for intended Hafs 'an 'Asim use. Explain purpose, local handling, access group and deletion date before recording. Record consent separately from microphone permission.

Maintain distinct development, calibration, final held-out and critical challenge sets. Split by speaker and, where feasible, session and passage. No speaker may occur across training/development and final test in a way that leaks evaluation; document any unavoidable overlap.

Include:
- naturally occurring learner recordings with expert labels;
- correct recitations across experience levels;
- controlled omissions, substitutions, insertions, repetitions and incomplete passages;
- accepted variants, waqf/resumption and difficult but valid examples after qualified review;
- varied Indonesian voices, accents, phone microphones, distances, indoor noise and pace.

Planted errors support coverage but must not dominate the final test distribution.

## 6. Ground truth and evaluation

Use at least two qualified reviewers for ambiguous or qualification-relevant samples where feasible. Retain disagreement labels and use an adjudication process. Do not use the SDK output as ground truth.

Report:
- false-qualified and false-not-qualified rates;
- uncertain and technical-failure rates with reasons;
- precision/recall and false-flag/miss rates by checker class;
- coverage and sequence accuracy, incomplete/early-stop handling and accepted-variant handling;
- calibration method, confidence intervals and sample counts;
- speaker, session, device, noise, pace and experience subgroup results;
- mapping failures between Tilawa Hafs/Uthmani coordinates and MSI display coordinates.

Pre-register the false-qualified risk target, minimum challenge-set size and statistical method before the final test. Zero observed false accepts in a small sample is not proof of zero risk. If sample size cannot support the target risk bound, report the risk as unproven.

Position alignment, absence of checker warnings, WER/CER, or a high confidence score alone must never qualify a task.

## 7. Pronunciation and tajwid research track

The SDK exposes pronunciation classes including short_vowel, long_vowel, vowel_length, consonant_* pairs, consonant_other, missing_shadda, madd_natural, tafkheem, ghunna and qalqalah.

For each class separately require:
- precise definition and supported context approved by qualified Quran reviewers;
- separately annotated ground truth and accepted variants;
- class-specific precision, recall, false-flag and missed-error rates;
- calibration and explicit uncertain behavior;
- held-out speaker/device/noise evaluation;
- reviewed Indonesian user-facing wording.

No overall accuracy number may hide a weak class. Do not enable any class in production until its own evidence and approval are recorded under DEC-013.

## 8. Device and runtime performance

On representative low-, mid- and high-tier Android devices measure:
- cold and cached initialization time, asset preparation and package size;
- peak resident memory and storage use;
- end-to-end latency by passage length, p50/p90/p95 and worst case;
- CPU/XNNPACK/NNAPI behavior only on devices where the provider is available;
- sustained thermal behavior, battery use and memory-pressure behavior;
- offline inference with network disabled after local assets are installed;
- audio interruption, microphone revocation, process death and recovery behavior.

A result on one emulator or high-end phone is not ordinary-device compatibility evidence.

## 9. Qualification and human governance

Before production QUALIFIED can affect access or verified progress:
1. Product owner approves separate tilawah and memorization qualification rules.
2. Qualified Quran reviewers approve accepted variants, waqf/resumption, partial coverage and feedback categories.
3. The exact SDK/model/verifier/reference/runtime and app policy are pinned.
4. Held-out and critical challenge results meet pre-registered thresholds.
5. Privacy/legal review approves rights, provenance, local handling and notices.
6. Android engineering proves offline operation and supported-device performance.
7. Product owner accepts limitations and the support/recovery process.

Prototype outputs remain PROTOTYPE_MATCH, PROTOTYPE_MISMATCH, PROTOTYPE_UNCERTAIN or TECHNICAL_FAILURE. They cannot release Focus, update verified progress or be presented as religious validation. Production mapping belongs to the app qualification policy, not the SDK adapter.

## 10. Execution stages

### Stage A — SDK and asset contract
Pin exact artifacts, verify rights inventory, create adapter contract tests, validate cold/cached loading, corrupted asset recovery and offline behavior.

### Stage B — functional integration
Validate free/passage sessions, position states, checker classes/transitions, session policy, raw event preservation, stop/drain/cancel and multi-surah orchestration.

### Stage C — real-world recording validation
Use consented adult recordings across ordinary phones, rooms, distance, pace and experience levels. Conduct qualified reviewer adjudication.

### Stage D — calibration and challenge evaluation
Freeze policy and assets, calibrate only on calibration set, then run locked held-out/challenge evaluation. Report confidence intervals and subgroup limitations.

### Stage E — release decision
Issue PASS_FOR_LIMITED_SHADOW_EVALUATION, REVISE_AND_RETEST or NO_GO_FOR_AUTOMATIC_QUALIFICATION. A pass does not by itself authorize public release; legal, privacy, Quran reviewer, Android and Play gates must also pass.

## 11. Required evidence artifacts

- exact SDK/model/verifier/reference/runtime manifest with licenses, notices, sizes and hashes;
- dataset consent/governance and split manifest (metadata only in repository);
- reviewer rubric and adjudication log;
- adapter capability/contract test report;
- quality, calibration and critical challenge-set reports with confidence intervals;
- pronunciation class reports, if tested;
- Android device performance report;
- offline/network/privacy report;
- reference-to-MSI mapping coverage report;
- signed decision record with limitations and owners.

## 12. Remaining decisions and gates

- Commercial use, bundling, conversion, redistribution and provenance rights for every component.
- Final supported Android/device profile and performance budgets.
- Qualification policy approved by qualified reviewers (DEC-011, BLOCKED).
- False-qualified risk target and challenge-set statistical design (DEC-012, BLOCKED).
- Pronunciation/tajwid per-class approval (DEC-013, DEFERRED).
- Dataset access, consent, retention and deletion owners.
- Indonesian privacy/legal obligations and Play distribution review.

## 13. References

- [Tilawa Android SDK README at pinned source revision](https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android/README.md)
- [Tilawa Android API reference at pinned source revision](https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/docs/api.md)
- [ASR data partitioning / speaker generalization](https://arxiv.org/abs/2208.12888)
- [Mobile on-device Quran recitation assessment research](https://aclanthology.org/2026.arabicnlp-main.30.pdf)
- [Quranic pronunciation assessment benchmark](https://www.isca-archive.org/interspeech_2025/elkheir25b_interspeech.pdf)
- [Android AudioRecord](https://developer.android.com/reference/android/media/AudioRecord)
