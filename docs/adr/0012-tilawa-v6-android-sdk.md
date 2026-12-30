# ADR-0012: Tilawa v6 Android SDK and Bundled Local Assets

- **Status:** PRODUCT-OWNER APPROVED FOR FEASIBILITY INTEGRATION — not production qualification or release approval
- **Date:** 31 December 2026
- **Decision owner:** Product owner
- **Technical implementation:** Android/ML lead
- **Scope:** Stage A passage/content and sequence evaluation on Android
- **Related decisions:** DEC-025 (candidate priority), DEC-027 (local-only user data), DEC-028 (bundled model direction), DEC-030 (Stage A contract), DEC-011/DEC-012 (qualification and quality gates)

## Decision

Use **Tilawa Android SDK 3.1.0** (`dev.tilawa:tilawa-android:3.1.0`) with the **Tilawa v6 Lite model set** as the primary Stage A feasibility implementation.

Tilawa v6 has one model tier, `lite`; the former `full` tier belongs to older model generations and was removed in the v6 / SDK 3.0 line. Do not mix older full-tier models, verifiers, references, phoneme inventories, or event assumptions with v6.

The selected, version-matched assets are:

| Asset | Exact identity | Bytes | SHA-256 |
|---|---|---:|---|
| Streaming encoder | `tilawa-v6-lite-int8@2` / `model.onnx` | 25,730,001 | `fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0` |
| Acoustic verifier | `tilawa-v6-verifier-int8@2` / `verifier.onnx` | 13,692,713 | `292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a` |
| Quran reference | `ref-v6-45.json` (`tilawa-hafs-v6-45`) | 2,274,422 | `09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08` |

Total model and reference payload: 41,697,136 bytes (~41.70 MB decimal), excluding the Android SDK, ONNX Runtime, native libraries, and app resources.

The Android SDK is marked **experimental** upstream. Its documented Android floor is API 24; Quran First currently has minSdk 26. It embeds the Tilawa engine in QuickJS and uses ONNX Runtime Android. The SDK documents 16 kHz mono Float32 input; other rates are resampled in JavaScript and are not acceptable for the real-time app path. Native capture/resampling must deliver the frozen domain contract without blocking audio callbacks.

## Runtime configuration and privacy constraints

The adapter must:

1. Pin the SDK to `3.1.0`; no dynamic versions or unreviewed upgrades.
2. Set `tier = "lite"`, `telemetry = false`, `recordEvidence = false`, and use the CPU provider as the reproducible baseline with one ONNX Runtime thread initially.
3. Keep pronunciation mode disabled. Stage A consumes only content/sequence observations. Stage B pronunciation/tajwid is out of scope.
4. Never call SDK report recording, report construction, or `Tilawa.sendReport` APIs.
5. Never call the microphone helper inside Tilawa. Quran First owns user-initiated Android capture and passes bounded mono 16 kHz Float32 chunks through `pushAudio`.
6. Bundle the exact stream model, verifier and reference in the application package. Runtime model download, runtime reference download, remote fallback, telemetry, reports and all user-data egress are prohibited.
7. Pass an app-owned local `file://` asset base to the SDK. Preflight packaged and cached asset lengths and SHA-256 against the pins above before inference. A corrupt/missing asset must fail closed; it must not fall back to the default `https://tilawa.dev/v6/` URL.
8. Remove the SDK's transitive `android.permission.INTERNET` from the merged application manifest using the manifest merger and add a CI check against the **merged** manifest. The SDK declares INTERNET for its optional downloads/telemetry; local-only app configuration must not inherit that capability. If the permission cannot be removed safely, block SDK integration rather than weaken the privacy requirement.
9. Keep SDK classes, events, exceptions, model metadata, and Android types inside the platform/data adapter. No SDK import may enter domain, application, or presentation packages.
10. Treat SDK output as evidence, not qualification. The adapter maps live position/checker events to provisional Stage A feedback and maps completed session results to one terminal assessment. SDK event types and fields must be handled leniently; unknown or unsupported output becomes `UNCERTAIN`, not success.
11. Preserve `UNCERTAIN`, technical failure, interruption and cancellation as distinct states. A session ending without a valid final result never becomes a match.
12. Do not connect the verifier to the Focus controller or progress persistence. The application policy remains the only qualification authority and cannot issue production `QUALIFIED` while DEC-011/012 are blocked.

## Architecture mapping

- `LocalRecitationVerifier` remains the only domain-facing verifier API.
- A platform/data adapter owns `Tilawa.create`, session lifecycle, passage mapping, event translation, local asset preparation and SDK disposal.
- The application coordinator owns user-started capture, activity lifecycle, event routing and terminal-policy invocation.
- A native Android audio adapter owns microphone permission, capture, mono conversion, resampling to 16 kHz, chunk ordering and transient-buffer cleanup.
- The canonical Quran repository owns edition/version, Hafs coordinates, canonical order and reference identity. Do not infer page maps from the Tilawa internal reference.
- Focus remains a separate application boundary and has no dependency on Tilawa.

## SDK compatibility audit (31 December 2026)

The pinned upstream source at commit `1250b002f6dfb47dfa79adadc06a291299e9f13a` was checked against the app-owned contract:

- Android `Passage` accepts one `surah` with `fromAyah..toAyah`; cross-surah Quran First passages cannot be represented and must fail closed rather than be truncated.
- The SDK exposes `Position`, `Checker`, `Capabilities` and `Other` events. It has no separate positive terminal-completion event; `session.end()` drains inference and returns final events. The adapter must synthesize one app-owned terminal assessment after `end()`, and deduplicate events also received through `session.events`.
- `Tilawa.model` exposes the streaming model identity, but the public Android model/capability objects do not expose a separate verifier checksum. The verifier and reference therefore require local packaged/cache size and SHA-256 verification.
- The SDK cache helper skips a cached file when its byte length matches; it does not recompute SHA-256 on that fast path. Quran First must hash-check cached files before inference.
- The Android SDK README documents 16 kHz mono Float32 input, sequential suspendable `pushAudio`, and warns not to call it from a real-time audio callback. The app must collect `session.events` before pushing audio.
- The local `file://` asset base is used with telemetry disabled. The AAR's transitive INTERNET permission is removed by the app manifest and checked after manifest merging.
- The current domain `ModelIdentity` has only one `assetChecksumSha256` field. This increment records the streaming model hash there and verifies the verifier/reference hashes locally; the terminal assessment does not yet carry the complete three-asset identity. Extend the domain identity before persisting quality evidence or enabling any production qualification.
- The current audio `Flow<AudioChunk>` has no explicit end-reason value. Cancellation is propagated separately, but microphone interruption cannot yet be distinguished from another stream failure in a terminal assessment. Define an explicit interruption/end signal before native capture is wired.
- SDK position events identify observed words, not completed ayahs or a positive passage-completion result. The adapter therefore leaves `matchedAyahs` empty, reports no estimated coverage, and does not emit `MATCHED` until complete positive evidence can be established.

**Pin correction:** the verifier SHA-256 above is the 64-character value from the pinned upstream v6 registry. This corrects a 63-character transcription in the initial ADR text; model, verifier, reference, SDK version and tier decisions are unchanged.

## Validation gates before implementation is considered complete

- SDK artifact and transitive dependencies resolve from pinned Maven coordinates.
- Gradle/CI build, lint, unit tests, and APK assembly pass on the integration branch.
- Merged manifest proves INTERNET is absent; runtime network audit proves no telemetry, model/reference fetch, report or other egress.
- Asset package contains all three exact pinned files; preflight tests detect truncation, corruption and version mismatch.
- SDK capabilities report the expected streaming-model ID/version/hash, reference version and backend; the app preflight verifies the verifier ID/version/hash and all cached asset bytes.
- Contract tests prove provisional live events cannot qualify; terminal event is emitted once; cancellation, stream-without-terminal, unknown events and SDK exceptions fail closed.
- Native audio tests prove sample rate, channel count, finite normalized Float32 values, ordering, lifecycle cleanup and no blocking work on the capture callback.
- Instrumentation and physical device evidence measure initialization, inference latency, memory, thermal behavior, battery and lifecycle on representative devices.
- Comparative evaluation against Abdou Quran-ASR Small uses the same governed, speaker/session-disjoint test splits. Vendor-reported metrics are not Quran First validation.
- No production qualification claim until DEC-011/012 and qualified Quran review are complete.

## Consequences and limitations

- The v6 Lite stack includes both a streaming model and a mandatory local acoustic verifier, not just a generic ASR model.
- The combined model/reference assets are about 41.70 MB before native runtime libraries. The upstream Android SDK reports substantial ABI-dependent native-library overhead; measure the actual Quran First APK/AAB rather than assuming the upstream example size transfers directly.
- Upstream documents the SDK as experimental. Compatibility, performance, accuracy, and failure semantics must be verified in Quran First.
- Vendor evaluation numbers are self-reported and are not independently reproduced. The model can produce false warnings and miss mistakes; ordinary phone audio, noise, echo, recitation speed and ambiguous repeated passages remain risks.
- Existing legal/distribution rights work remains deferred as previously directed; this ADR does not declare distribution rights or production release clearance.

## Implementation audit and next jobs

The detailed branch-specific implementation audit, CI findings, engineering risks, acceptance criteria and sequenced work plan are maintained in [Tilawa v6 Technical Audit and Next Jobs](../TILAWA-V6-TECHNICAL-AUDIT-NEXT-JOBS.md). This report does not amend the approved SDK/model decision or the BLOCKED qualification gates.

## Sources audited

- Upstream repository: https://github.com/yazinsai/tilawa
- Android SDK README: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android/README.md
- Android SDK source: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android/tilawa/src/main/kotlin/dev/tilawa/Tilawa.kt
- v6 registry: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-core/src/models-v6.json
- Reference identity: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-core/src/defaults.ts
