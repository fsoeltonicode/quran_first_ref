# Tilawa v6 — local feasibility test

This is a DEBUG-only experiment. It does not commit model binaries, does not enable runtime downloads, and does not add model assets to RELEASE variants.

## 1. Build a local test APK

Requirements: Android SDK 36, JDK 17, Gradle 9.6, a connected Android device with a working microphone.

From the repository root:

```bash
gradle --no-daemon clean assembleDebug -PtilawaExperimentalAssets=true
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The opt-in Gradle task downloads these exact files from the official Tilawa v6 asset origin and refuses to continue if the byte length or SHA-256 differs:

| Asset | Bytes | SHA-256 |
|---|---:|---|
| Stream encoder `tilawa-v6-lite-int8@2` | 25,730,001 | `fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0` |
| Acoustic verifier `tilawa-v6-verifier-int8@2` | 13,692,713 | `292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a` |
| Reference `ref-v6-45.json` | 2,274,422 | `09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08` |

Total: 41,697,136 bytes. The task places the files under generated DEBUG assets; the three binaries are not written into the Git working tree. Do not run this opt-in task for a release build. The app copies the assets to its private no-backup directory, checks their hashes, and passes a `file://` asset base to the SDK. It does not download model files at runtime.

## 2. Device test

1. Open Quran First and select a surah and one ayah.
2. Tap **Mulai rekam bacaan** and grant microphone permission.
3. Read the selected ayah at a normal pace. The UI must show **MENDENGARKAN**, the selected ayah, and the current locked word position.
4. The highlighted word is rendered from the same `dict` + `packedAyahs` reference used by the model. The Kemenag Mushaf text remains unchanged and is not indexed using Tilawa word numbers.
5. Tap **Selesai ayat & periksa**. The session is ended and the SDK drains its verifier before the result appears.
6. Repeat with a clean recitation, a deliberate word substitution, an omitted word, silence, and a noisy/ambiguous recording. Record the device model, Android version, ayah, result, and whether the word cursor followed the audio.

A full comparison of all 6,236 Kemenag ayahs against the Tilawa packed reference found 1,848 verses with different whitespace-token counts. Therefore the Kemenag text is preserved verbatim and the live word highlight is rendered on the corresponding exact Tilawa reference word line; the model's word index is never applied directly to Kemenag whitespace tokens.\n\nThe current UX uses an explicit end-of-ayah action. The SDK does not provide a reliable automatic ayah-end signal for this flow.

## 3. Verdict contract

A result is scoped to exactly one ayah.

- **SESUAI / MATCHED** is allowed only when every 1-based word index in the pinned Tilawa reference has a locked position where the observed word equals the expected word, the final locked position reaches the reference's last word, and no confirmed mismatch, unresolved checker, or unknown event remains.
- **PERLU DIPERBAIKI / MISMATCHED** requires at least one confirmed supported checker finding (`wrong_word`, `omitted_word`, `added_word`, or `skipped_passage`).
- **BELUM DAPAT DIPASTIKAN / UNCERTAIN** is used for partial coverage, ambiguous/lost final tracking, unresolved checker events, or missing positive evidence. Absence of a warning is never enough to mark a verse correct.
- **TIDAK DINILAI / TECHNICAL_FAILURE** is used for missing/corrupt assets, runtime failures, or invalid audio.

This stage checks word/sequence errors. It does not claim to assess every tajwid, makhraj, or pronunciation rule. MATCHED means complete alignment under the SDK's supported checks; it is not a religious ruling or a qualification decision.

## 4. What counts as proof

A successful Gradle build proves only that the APK can be assembled with pinned assets. A successful device run must additionally prove:
- the actual ONNX backend is `onnxruntime-android`;
- model ID, release, SHA-256, reference version, and supported checker classes match the pins;
- the microphone's 16 kHz mono audio reaches the local SDK;
- live positions are emitted and the reference word cursor advances;
- clean, wrong, omitted, silent, and noisy cases produce the expected verdict classes;
- the merged manifest has no `INTERNET` permission and runtime telemetry remains disabled.

Do not call the feature proven from a build-only result. Preserve the test notes and repeat on at least one physical Android device; emulator microphone behaviour is not a substitute for a handset test.

## 5. Upstream and licensing notes

The upstream Tilawa v6 model card declares MIT for the stream and verifier model weights. The packed reference declares Tanzil Quran text CC-BY-3.0 and MIT for phonemization. The upstream Android SDK README identifies version 3.1.0 as experimental. Keep upstream notices and attribution with any local test package; separately review all source-dataset and distribution obligations before any public/release distribution.
