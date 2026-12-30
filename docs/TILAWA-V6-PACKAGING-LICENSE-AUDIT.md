# Tilawa v6 Packaging and Commercial Redistribution Audit

**Date:** 31 December 2026  
**Workstream:** `feat/ai-local-evaluation`  
**Status:** Source/licence desk audit complete; Quran First package build and legal clearance NOT RUN  
**Owner decision:** DEC-028 — bundle model assets with the Android application  
**Audited upstream pin:** `yazinsai/tilawa@1250b002f6dfb47dfa79adadc06a291299e9f13a`  
**Android SDK:** `dev.tilawa:tilawa-android:3.1.0`

## 1. Executive decision

Bundling is technically plausible, but **commercial redistribution is not yet cleared**. Do not place the assets in a public release, publish an APK/AAB, or describe the model package as commercially cleared until the blocking items in section 5 are closed.

Two independent gates must pass:

1. **Packaging gate:** build the real Quran First release AAB (and any direct-distribution APK) with the three exact assets, inspect per-device delivered/download/install sizes, and prove the model loads locally.
2. **Rights gate:** preserve the MIT notices for Tilawa code and v6 model weights, comply with Tanzil attribution and its no-change wording, resolve the apparent mismatch between that wording and the phonemized Quran reference, and complete the transitive dependency/training-data rights review.

This is a source audit and an executable test plan, not a completed Android packaging test. The AI branch currently contains no Android application source/build harness, and no AI-branch Actions workflow exists. The separate Android Focus branch is not used or modified for this AI task.

## 2. Asset and size inventory

Pinned source registry values:

| Asset | Exact upstream ID | Bytes | SHA-256 |
|---|---|---:|---|
| Stream model | `tilawa-v6-lite-int8@2` | 25,730,001 | `fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0` |
| Acoustic verifier | `tilawa-v6-verifier-int8@2` | 13,692,713 | `292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc9509799a2a` |
| Hafs reference | `ref-v6-45.json` | 2,274,422 | `09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08` |
| **Total** | | **41,697,136** | |

<small>Raw asset total: 41.70 MB decimal / about 39.76 MiB. This is not the compressed AAB download size or installed size.</small>

The audited upstream Android README reports the following native/runtime footprint by ABI, including the embedded engine bundle:

| ABI | Runtime/library APK footprint | Model/reference raw assets | Indicative combined subtotal |
|---|---:|---:|---:|
| arm64-v8a | 37.9 MB | 41.7 MB | **79.6 MB** |
| armeabi-v7a | 27.0 MB | 41.7 MB | **68.7 MB** |
| x86_64 | 46.6 MB | 41.7 MB | **88.3 MB** |
| x86 | 45.1 MB | 41.7 MB | **86.8 MB** |

These subtotals exclude Quran First code/resources, other native dependencies, signing/package metadata and any additional content. The model files may compress less than ordinary resources because they are quantized ONNX weights. Measure actual output; do not assume gzip/ZIP compression savings.

The upstream Android SDK README says its example minified arm64 release APK is 38.4 MB and recommends shipping per-ABI APKs or an Android App Bundle rather than a universal APK. It also identifies a reduced-operator ONNX Runtime build as a possible future size optimization. That optimization is not assumed here and must be independently validated against the model's actual operators.

## 3. Packaging recommendation and test plan

### Preferred release format

Use an Android App Bundle (AAB) for Google Play distribution, with the model/reference included as install-time assets in the application delivery. This retains the owner's bundled-at-install decision while allowing ABI-specific native libraries to be split. A direct-download APK must be measured separately for every supported ABI; avoid a universal APK.

Do not use an on-demand asset pack if the requirement is that the model be present immediately after the normal app installation. If Play Asset Delivery is used, select install-time delivery and prove the assets are available before the first recitation session, without an app-triggered model download.

Google Play's current documented limits are much higher than this estimate for AAB delivery (500 MB base module; 1.5 GB per asset pack; 4 GB cumulative install-time modules/packs), but the 200 MB mobile-data warning and user experience still matter. Legacy APK delivery has a 100 MB limit. The actual release path and Play Console calculated size remain authoritative.

### Required packaging experiment

| Test | Procedure | Evidence required | Status |
|---|---|---|---|
| P1 — asset manifest | Pin upstream commit, exact registry IDs, byte counts and SHA-256 in a controlled manifest | Checked-in text manifest; no model binaries in Git | NOT RUN |
| P2 — asset acquisition | Obtain weights/reference from the pinned upstream release/source under reviewed rights | Source URLs, retrieval date, hash verification, rights sign-off | NOT RUN |
| P3 — app bundling | Put assets into app-private install-time assets; preserve exact registry-relative paths | AAB/APK build log and archive listing | BLOCKED — no AI app source/build harness |
| P4 — ABI splits | Build AAB and generate arm64-v8a and any supported ABI APKs with bundletool | AAB, generated APK set, ABI matrix | NOT RUN |
| P5 — size report | Record AAB upload size, Play-like compressed download size per reference device, APK file size and installed bytes | bundletool output and Play Console size report when available | NOT RUN |
| P6 — first launch | Fresh install, disable network, initialize Tilawa and start a synthetic/cleared recitation test | Device/build fingerprint, model-load log, no network dependency | NOT RUN |
| P7 — persistence | Force-stop/reopen; repeat model initialization; uninstall/reinstall | Cache/asset integrity and lifecycle evidence | NOT RUN |
| P8 — integrity | Corrupt each asset; include same-length corruption; app must reject/fail closed | SHA-256 mismatch evidence; no silent fallback/download | NOT RUN |
| P9 — privacy | Capture network while starting app, initializing model, recording, inferring, cancelling and disposing | No telemetry, report, model download or user/voice data egress | NOT RUN |
| P10 — resource | Measure cold-start, model initialization, inference latency, peak memory, storage, battery and thermal state on low/mid-tier physical devices | p50/p90/p95 and device matrix | NOT RUN |

**Important SDK caveat:** the audited Android host checks cached-file length and can return a same-length cached file without re-hashing it. The integration must add a SHA-256 preflight or an upstream/fork fix before ONNX loading. A file-size check alone is insufficient.

### Expected acceptance thresholds

- Exact packaged model/reference hashes match the approved manifest.
- All required model assets are present at first launch after installation; no runtime model download.
- Tilawa initializes and performs inference with network disabled.
- Corrupt/missing assets fail closed and never trigger hosted fallback.
- No telemetry/report API use and no audio, transcript, phoneme, embedding, confidence, result, passage or user-linked data egress.
- Measured app size is accepted by the product owner after seeing actual AAB and per-device sizes.
- Performance/memory/battery thresholds are set before interpreting device results; do not invent PASS criteria after testing.

## 4. Preliminary licence and provenance inventory

| Component/material | Upstream-declared licence/terms | Commercial bundling assessment | Remaining action |
|---|---|---|---|
| Tilawa SDK source | MIT | Permissive; commercial use, modification and redistribution allowed subject to retaining copyright and permission notice | Include exact upstream LICENSE in third-party notices |
| Tilawa v6 stream and verifier weights | MIT per upstream NOTICE | Permissive; NOTICE explicitly says include MIT copyright/permission notice when redistributing weights | Preserve notice alongside both model files; confirm pinned artifact provenance |
| Quran reference `ref-v6-45.json` | Derived from Tanzil Uthmani text; upstream says CC-BY-3.0 | CC-BY 3.0 ordinarily permits commercial redistribution/adaptation with attribution, licence link and applicable change notice. Tanzil's own text page additionally says verbatim copying/distribution only and that changing the text is not allowed | **BLOCKER:** phonemization/packing means the reference is transformed; obtain written clarification/permission from Tanzil or replace with a reference whose redistribution/transformation rights are clear |
| ONNX Runtime Android | MIT per upstream NOTICE | Permissive subject to notices | Audit exact resolved AAR and all transitive/native components; include notices |
| QuickJS embedded in SDK | MIT per upstream NOTICE | Permissive subject to notices | Verify exact vendored source revision and notices |
| Zipformer/icefall-derived architecture/tooling | Apache-2.0 per upstream NOTICE | Generally commercially usable; preserve licence and NOTICE obligations for redistributed components | Establish whether any Apache-licensed code is actually included in the shipped artifact; include applicable notices |
| Training corpora listed by Tilawa | CC-BY-4.0, MIT, CC0-1.0, Apache-2.0 as itemized in upstream NOTICE | Several are commercially permissive on their stated terms, but the model publisher's MIT grant and the training-data rights chain are separate questions | Obtain the pinned model card, dataset revision manifests, source licences, contributor consent/rights attestation and any exceptions |
| Other transitive AAR/native dependencies | Not yet inventoried | Unknown | Generate and review an SBOM for the exact release artifact |

### Required attribution/notice content

At minimum, prepare a bundled `THIRD_PARTY_NOTICES` / licences screen or text file containing:

- Tilawa copyright and full MIT permission/warranty disclaimer.
- Explicit identification that the two v6 ONNX weights are distributed under MIT and the applicable copyright/permission notice.
- Tanzil Quran Text copyright (2007–2021), CC-BY-3.0 licence URL, source URL, and any required indication of adaptation; do not imply Tanzil endorses Quran First.
- Full applicable ONNX Runtime, QuickJS, Apache-2.0 and other third-party notices from the final SBOM.
- The exact versions/revisions and hashes of the shipped artifacts.

Do not use a single blanket "Quran First proprietary" licence or DRM/terms that purport to take away rights that CC-BY recipients receive in the Tanzil material. Keep the third-party assets and their licence notices identifiable.

## 5. Blocking rights questions before commercial release

1. **Tanzil reference transformation:** upstream NOTICE describes the source as Tanzil CC-BY-3.0 and says the Quran text is reproduced verbatim, but also says it is phonemized into a 45-token reference. Tanzil's own terms say changing the text is not allowed. CC-BY-3.0's general legal code allows adaptations with attribution, but the source-specific wording creates a real interpretation conflict. Obtain written confirmation that the exact transformed/phonemized `ref-v6-45.json` may be redistributed inside a paid/commercial Android app, or do not ship it.
2. **Training data and consent chain:** obtain a rights-holder attestation for the exact v6 model artifacts, confirming commercial redistribution of the weights is covered and that all consented learner recordings used in training authorized that purpose. Upstream NOTICE is a useful declaration, not a substitute for underlying source/consent evidence.
3. **Complete dependency inventory:** exact Maven POM/AAR and native library SBOM, including ONNX Runtime, QuickJS, Kotlin/coroutines and all transitive dependencies. Check each licence, version and required notice.
4. **Artifact identity:** confirm the downloaded model binaries are exactly the pinned hashes above and are the same artifacts covered by the upstream MIT declaration.
5. **Legal sign-off:** obtain a written review from the responsible legal/IP reviewer for commercial distribution in the intended markets, including Indonesia and Google Play distribution terms.

**Preliminary conclusion:** Tilawa code and v6 weights have a strong permissive MIT basis for commercial redistribution, subject to notices. The Quran reference is the principal unresolved rights issue because of Tanzil's no-change wording versus the phonemized derivative. Therefore overall status is **COMMERCIAL REDISTRIBUTION: BLOCKED / NOT CLEARED**, not PASS.

## 6. Source references

- Upstream pinned repository: https://github.com/yazinsai/tilawa/tree/1250b002f6dfb47dfa79adadc06a291299e9f13a
- Upstream MIT licence: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/LICENSE
- Upstream notices and v6 model/training-data provenance: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/NOTICE.md
- Upstream v6 registry/hashes: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-core/src/models-v6.json
- Android SDK package and per-ABI size information: https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android/README.md
- Tanzil text licence/terms: https://tanzil.net/docs/Text_License
- Creative Commons Attribution 3.0 deed/legal code: https://creativecommons.org/licenses/by/3.0/ and https://creativecommons.org/licenses/by/3.0/legalcode
- Google Play app size limits: https://support.google.com/googleplay/android-developer/answer/9859372

## 7. Evidence status

- SOURCE_LICENCE_NOTICE_REVIEW: COMPLETE (preliminary; source declarations only)
- TANZIL_DERIVATIVE_RIGHTS_CLEARANCE: BLOCKED
- TRAINING_DATA_CONSENT_ATTESTATION: NOT RECEIVED
- TRANSITIVE_DEPENDENCY_SBOM: NOT RUN
- QURAN_FIRST_AAB_BUILD: NOT RUN
- PER_ABI_APK_SIZE: NOT RUN
- BUNDLETOOL_DOWNLOAD_SIZE: NOT RUN
- DEVICE_FIRST_INSTALL_AND_INFERENCE: NOT RUN
- NETWORK_CAPTURE: NOT RUN
- LEGAL_RELEASE_SIGN_OFF: NOT RUN

No production build, binary download, model integration, device test, or legal opinion is claimed by this report.
