# Stage A Tilawa Contract — Live Feedback and Terminal Assessment

**Status:** FROZEN CONTRACT — product-owner approved 31 December 2026  
**Scope:** Stage A passage/content matching and sequence evaluation only  
**Implementation status:** Specification and SDK-neutral Kotlin interfaces; no SDK adapter, audio capture implementation, model packaging, or qualification thresholds are approved by this document.  
**Parent documents:** [Technical Architecture](05-technical-architecture.md) · [Quran Data & Progress Specification](06-quran-data-progress-specification.md) · [AI Recitation Verification Specification](07-ai-recitation-verification-specification.md)

## 1. Frozen owner decisions

1. Stage A evaluates whether the user's recitation corresponds to the explicitly selected canonical passage and expected sequence. It does not qualify detailed pronunciation, harakat, madd, or tajwid.
2. The user receives **both**:
   - **Live feedback** while reading, as provisional guidance; and
   - **A terminal assessment** after the recording has ended and the verifier has completed its final evaluation.
3. Live feedback is never a qualification decision. It must not write verified progress, create a Focus access grant, start a timer, or call the Focus Session Controller.
4. Only the application qualification policy may produce a qualification decision, and it may do so only from a completed terminal assessment.
5. `UNCERTAIN` is a first-class outcome. It must not be coerced to pass or fail. `TECHNICAL_FAILURE` is not a reading error. User cancellation is an activity lifecycle status, not a verifier assessment.
6. The verifier is SDK-neutral at the domain boundary. SDK-specific types and behavior remain inside a platform/data adapter.
7. User audio and all user-derived recitation data remain on-device. No inference, upload, telemetry, analytics, remote diagnostics, or cloud fallback is permitted.

## 2. Stage A scope and exclusions

### Included

- Matching the submitted audio to the passage selected by the user.
- Estimating sequence/order and passage coverage.
- Producing evidence-supported provisional indications of possible omission, substitution, insertion, repetition, or unclear alignment.
- Producing a final content/sequence assessment after the recording is complete.
- Preserving exact Quran edition, reference version, passage coordinates, model identity, and policy version in the assessment/decision trace.

### Explicitly excluded

- Judging tajwid or issuing religious/legal judgements.
- Claiming letter-level pronunciation, vowel/harakat, madd, shadda, ghunnah, qalqalah, tafkhim, or other pronunciation categories are correct.
- Letting a language model autocomplete or rewrite missing spoken content as if it were heard.
- Letting partial recognition or a live event qualify the activity.
- Sending audio, transcripts, recognized words, phonemes, embeddings, confidence, findings, or activity data off-device.

Stage B pronunciation/tajwid remains a separate future capability with separate data, ground truth, qualified review, validation, and owner approval.

## 3. Component ownership and dependency direction

| Component | Owns | Must not do |
|---|---|---|
| Presentation | Start/stop interaction, visible recording state, rendering provisional and terminal UI state | Interpret model scores, decide qualification, persist progress, call SDK directly |
| Application activity coordinator | Activity ID/lifecycle, passage resolution, capture orchestration, event routing, terminal-policy invocation | Implement audio APIs or model inference |
| Audio capture adapter | User-initiated microphone capture, native conversion/resampling, bounded in-memory chunks, input-quality signals | Decide passage match or qualification |
| Quran reference repository | Resolve canonical edition/version, Hafs tradition, coordinates, canonical order and checksum | Guess text, page maps, or passage boundaries |
| Domain verifier contract | SDK-neutral request, audio, event, assessment and result types | Depend on Android, SDK/runtime, UI, database, or Focus |
| Tilawa SDK adapter (future) | Translate domain input to SDK, package/load local assets, normalize SDK output and failures | Decide app qualification, update progress, control Focus, transmit user data |
| Qualification policy | Apply approved activity-specific rules to terminal assessment | Consume provisional live feedback as proof or issue religious rulings |
| Activity/progress repositories | Store attempts and advance only approved qualified progress | Treat live feedback or uncertain/failed/cancelled attempts as completion |
| Focus Session Controller | Own access grant, overlay and timer transitions after application request | Receive audio, SDK objects, live feedback, or model output directly |

Dependency direction: Presentation → Application → Domain. Data and Android adapters implement inward-facing contracts. The verifier has no dependency on Focus.

## 4. Canonical passage reference

The verifier receives a canonical reference, not a page number or display string.

Required identity:

- `editionId` and `editionVersion`;
- recitation tradition, initially `HAFS_AN_ASIM`;
- inclusive start and end `(surahNumber, ayahNumber)` coordinates;
- inclusive canonical-order start and end positions; and
- checksum identifying the exact reference content.

A page selection must first be resolved by the Quran content repository to canonical coordinates using a verified edition-specific page map. Do not infer page mappings or combine different editions. The content source and page-map rights gates in Document 6 remain separate and unresolved.

## 5. Audio boundary contract

The domain verifier input is a stream of bounded audio chunks:

- sample rate: **16,000 Hz**;
- channels: **1 (mono)**;
- sample representation: **32-bit floating point**, normalized to the range `[-1.0, 1.0]`;
- samples are ordered, contiguous within the activity, and carry a monotonically increasing sequence number and elapsed offset;
- chunks are transient and consumed in memory; no durable recording is created by this contract.

The Android capture adapter may capture native PCM (for example, signed 16-bit) and convert/resample before crossing the domain boundary. It must validate the actual stream format and report unusable input rather than silently reinterpret samples. The 16 kHz mono float boundary is the Stage A Tilawa v6 integration target; it must be checked against the exact pinned SDK contract before adapter implementation.

Audio quality conditions include silence, clipping, insufficient level, severe noise, interruption, and unsupported format. No numerical thresholds are frozen here. Thresholds require controlled testing and approval. A technical input problem must not be reported as a Quran reading error.

## 6. Live feedback contract

Live feedback is a sequence of **provisional observations** emitted while audio is being processed.

Allowed information:
- coarse passage coverage/alignment progress;
- current processing state;
- possible sequence/content findings only when supported by the model output;
- an explicit provisional/under-review state.

Required semantics:
- every live event is marked provisional by its type and UI wording;
- an event may be revised, withdrawn, or superseded by later evidence;
- absence of a live finding is not evidence that the passage is correct;
- a possible finding is not a final error verdict;
- live feedback must not expose unvalidated pronunciation/tajwid corrections;
- live feedback cannot invoke the qualification policy or mutate progress/Focus state.

The application may throttle or coalesce UI updates, but it must preserve the ordering of the underlying event stream and must not turn an intermediate event into a terminal result.

## 7. Terminal assessment and qualification are separate

### 7.1 Verifier terminal assessment

The verifier emits exactly one terminal assessment for a completed, non-cancelled evaluation. Domain assessment outcomes:

| Outcome | Meaning |
|---|---|
| `MATCHED` | Evidence supports a match to the selected passage and sequence under the verifier's evaluated scope. This is not yet a product qualification. |
| `MISMATCHED` | Evidence supports a content/sequence mismatch under the verifier's evaluated scope. This is not a religious judgement. |
| `UNCERTAIN` | Evidence is incomplete, ambiguous, conflicting, or outside a validated operating range. |
| `TECHNICAL_FAILURE` | Capture, input validation, reference loading, model loading, runtime, or another technical step prevented a valid assessment. |

A terminal assessment includes activity ID, activity type, exact passage reference, outcome, coverage summary, supported findings, input-quality summary, model/runtime identity, reference checksum/version, and evaluation timestamp. Do not persist raw audio or unnecessary voice-derived data in the assessment.

### 7.2 Application qualification decision

The application qualification policy consumes only a terminal assessment and the activity type. It returns one of:

- `QUALIFIED`
- `NOT_QUALIFIED`
- `UNCERTAIN`
- `TECHNICAL_FAILURE`

No thresholds, allowed partial completion, pause/waqf exceptions, retry-combination rules, or activity-specific acceptance rubric are established by this contract. Those remain gated by DEC-011/DEC-012 and qualified Quran review. Until those gates are approved, the policy must not issue production `QUALIFIED`.

A `MATCHED` assessment does not automatically mean `QUALIFIED`. The policy must check the approved completion and evidence rules. `UNCERTAIN` and `TECHNICAL_FAILURE` must remain distinct and cannot advance verified progress.

### 7.3 Cancellation

Cancellation is represented by the activity/application lifecycle (for example, `CANCELLED`), not as a verifier assessment outcome. Cancellation must stop capture and inference, release transient buffers, and produce no qualification decision.

## 8. Event stream and lifecycle invariants

The domain contract exposes one ordered stream:
1. zero or more provisional live-feedback events;
2. exactly one terminal assessment when evaluation completes normally; then
3. stream completion.

If the stream ends without a terminal assessment, the application treats the attempt as interrupted/failed according to the activity lifecycle; it must never infer success. Coroutine cancellation remains cancellation and must not be converted to `MATCHED` or `QUALIFIED`.

Sequence: user explicitly starts → create activity ID → resolve canonical reference → capture visible/user-initiated audio → stream chunks to verifier → render provisional feedback → stop/end capture → await terminal assessment → apply qualification policy → persist attempt → advance only the relevant qualified progress → request Focus access release only through the existing Focus application boundary.

## 9. Data and privacy boundary

The following remain local-only: raw audio/chunks, transcripts, recognized tokens/words, phoneme sequences, embeddings, confidence/calibration values, live feedback, terminal assessment, qualification decision, passage activity/history and diagnostics tied to a user.

- No network call from the verifier or adapter.
- No telemetry or crash-report attachment containing audio or user-derived recitation data.
- No remote inference or cloud fallback.
- Clear transient buffers after completion, cancellation, or failure.
- Keep logs minimal and free of audio, transcript, recognized text, stable user/device identifiers, or detailed recitation diagnostics.
- Model/reference assets are inbound-only and separately governed; they must not include user data in requests.

## 10. Kotlin interface mapping

The SDK-neutral interfaces and immutable domain types are defined in:

`app/src/main/java/com/quranfirst/app/domain/verification/LocalRecitationVerifier.kt`

The file defines:
- `LocalRecitationVerifier` — ordered live/terminal event stream;
- `VerificationRequest`, `QuranPassageReference`, and `AudioChunk`;
- provisional live feedback types;
- terminal assessment and supported Stage A findings;
- `RecitationQualificationPolicy` and its separate decision type.

The interface file intentionally contains no Android or Tilawa SDK imports. It is a contract, not an implementation.

## 11. Deferred decisions and gates

The following remain OPEN/BLOCKED and are not silently decided by this contract:

- exact SDK/runtime version and adapter behavior;
- exact model asset revision and integrity verification implementation;
- microphone capture implementation, lifecycle and device compatibility;
- input-quality thresholds and live-update cadence;
- qualification thresholds, false-qualified risk target, challenge-set size and statistical plan;
- allowed pause/waqf/resumption, partial completion, retries and separate tilawah/memorization policy;
- reference source/page-map permissions and exact production content package;
- model/runtime licensing, distribution and production release gates;
- Stage B pronunciation/tajwid validation.

Existing DEC-029 distribution/legal blocker remains unresolved and is not reopened by this technical contract.

## 12. Acceptance checks for the contract

Before SDK integration, verify by review/tests that:
1. Domain interfaces compile without Android or Tilawa SDK dependencies.
2. Live events are typed as provisional and cannot be passed to qualification policy.
3. The policy accepts only a terminal assessment.
4. Only the application coordinator can call the policy and progress/Focus boundaries.
5. The verifier contract has no Focus, database, UI, or network dependency.
6. Stream ordering is preserved; missing terminal assessment cannot become a pass.
7. Cancellation and technical failure never become a qualification pass.
8. The exact SDK audio contract is checked before adapter implementation.
9. No SDK-specific type appears in domain packages.
10. No build/test is reported as run until the corresponding GitHub Actions evidence exists.
