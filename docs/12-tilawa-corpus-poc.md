# Tilawa Quran Corpus Proof of Concept

**Status:** Development-only integration in `feat/tilawa-quran-integration`  
**Purpose:** Prove that Quran First can package, read, align, and display the Indonesian Mushaf Standar Indonesia text and Indonesian Ministry of Religious Affairs translation offline.

## 1. Selected source snapshots

### Arabic text

- Script: Qur'an Kemenag, Mushaf Standar Indonesia (MSI), Rasm Usmani, Hafs numbering.
- Source authority: Kementerian Agama RI / Lajnah Pentashihan Mushaf Al-Qur'an (LPMQ).
- Snapshot mirror: [risan/quran-json](https://github.com/risan/quran-json), file `data/kemenag/quran.json`.
- Original source identified by the dataset manifest: [Qur'an Kemenag](https://quran.kemenag.go.id/).
- Expected corpus: 114 surahs and 6,236 ayahs.
- SHA-256 pin: `01788dff3f4eeae066238f54a2f5ad111a088dd526fdd49fdbb780570c5d10c1`.

### Indonesian translation

- Edition: `indonesian_affairs`.
- Publisher/author shown in the source catalogue: Ministry of Religious Affairs of the Republic of Indonesia.
- Version: `1.0.1`.
- Source: [QuranEnc Indonesian Affairs](https://quranenc.com/id/browse/indonesian_affairs/).
- Snapshot mirror: [risan/quran-json](https://github.com/risan/quran-json), file `data/quranenc/indonesian_affairs.json`.
- Expected corpus: 114 surahs and 6,236 ayahs, including available footnotes.
- SHA-256 pin: `5990a1522965daef7fd721d21e4f9c3d7ac77404060cf1343a8fedc07cc72406`.

The Arabic corpus file also contains other Kemenag metadata fields, including transliteration and a translation field. The current reader deliberately displays the `text` field for Arabic and takes the Indonesian translation/footnotes from the separately versioned `indonesian_affairs` edition.

## 2. Build-time acquisition and offline runtime

The Android Gradle build task `downloadAndVerifyTilawaCorpus`:

1. Downloads the two pinned JSON snapshots from the upstream public repository.
2. Verifies each file against its SHA-256 pin before using it.
3. Parses both JSON files and checks the 114 chapter keys.
4. Checks that each chapter has matching verse counts and that each Arabic/translation entry has the same explicit chapter and verse identifiers.
5. Rejects blank verse text and requires exactly 6,236 entries in each corpus.
6. Places the verified files under generated Android assets for APK packaging.

The task is attached to Android `preBuild`. It requires network access in the build environment, but this is a build-time dependency only. The APK reads the packaged files from Android assets. The app's merged manifest must continue to exclude `android.permission.INTERNET`; Quran text is not fetched over the network during app use.

The generated assets are:
- `tilawa/quran-kemenag-msi.json`
- `tilawa/translation-indonesian-kemenag.json`

Attribution and the dataset project's CC BY-SA 4.0 licence text are included in `app/src/main/assets/tilawa/`.

## 3. Application integration

- `QuranCorpusRepository` reads the local JSON assets.
- It joins Arabic and translation by the explicit `(chapter, verse)` key, not by relying solely on array position.
- It preserves the source text and footnote strings without normalization or rewriting.
- The Tilawa landing screen starts at surah 1 and can move sequentially through all 114 surahs.
- Each verse card displays Arabic text, Indonesian translation, and the source footnote when present.
- Android Focus remains a separate bottom-navigation destination.

## 4. MSI display and Tilawa word-index alignment

The reader displays the original MSI Arabic string as its only Arabic text. It does not render the SDK's Uthmani reference as a second line.

Tilawa emits 1-based word positions against its pinned `ref-v6-45` reference. Those positions are not MSI token indexes. The presentation layer uses `QuranWordAligner` to map reference characters to ranges in the original MSI string:

- Normalization is used only to compare characters. The MSI source string is never rewritten.
- Harakat, Quranic annotation marks, tatweel and small orthographic signs are ignored for matching; common alef/ya/waw variants are normalized.
- A bounded edit-distance alignment accounts for orthographic and token-boundary differences.
- A displayed word is highlightable only when every normalized character in that reference word maps to an identical character in the MSI string.
- Unmapped or low-confidence words remain unhighlighted. The UI does not guess a word position, alter the MSI text, or substitute the SDK reference text.

The runtime test checks all 6,236 ayahs, verifies that mapped ranges are within the original source string and do not overlap, and requires at least 98% of reference words to have a safe display range. This is a presentation-alignment check, not proof that the two editions are textually identical, a scholarly validation, or a Quran content approval.

## 5. Proof and acceptance gates

The normal Android CI build is expected to prove:
- both source downloads succeed;
- both pinned checksums match;
- all 114 surahs and 6,236 ayahs are structurally present and aligned;
- the application compiles, passes lint/unit tests, and produces a debug APK;
- the merged APK manifest still has no INTERNET permission.

An instrumented Compose test is included to prove that the first surah and its translation appear and that the reader can move to surah 2. That emulator test is a separate opt-in workflow run; it must be executed and its result inspected before claiming UI runtime success.

## 5A. Recitation activity and ayah-end detection (hybrid, feasibility)

The app-owned controller now distinguishes microphone readiness from detected speech and can propose the end of one selected ayah:

- Microphone open transitions to a waiting/listening state; it is not itself treated as recitation start.
- A conservative local PCM energy gate (two consecutive 100 ms chunks above the configured RMS/peak thresholds) can mark speech start. A locked Tilawa word-position event is a second, independent speech-start signal if the energy gate is conservative for a device.
- Ayah-end detection requires the selected ayah's final expected word to be locked by Tilawa and then a sustained 1.2 second low-energy interval. Silence before the final locked word cannot finish the ayah.
- The controller stops capture normally only after that conjunction; the SDK session end operation then drains the SDK and emits the normal terminal assessment.
- The UI exposes an optional “Lanjut otomatis” switch, off by default. When enabled, it advances after an automatically detected end and after the terminal assessment has arrived. Manual stop and manual navigation remain available.
- The end detector is deliberately independent of the model's correctness assessment. It does not convert uncertain/mismatched output into a successful recitation or qualification.

This is a heuristic endpoint detector, not an SDK-native completion event. The thresholds require physical-device calibration across speakers, microphones, noise conditions, recitation pace, and waqf pauses. If the final word is not locked, the app will keep listening until the user manually stops. A long pause after the final locked word may be interpreted as ayah completion; false starts/noisy environments may delay start detection. Do not treat the UI completion signal as a scholarly or production-quality judgment.

## 6. Explicit limitations

This proof of concept does **not** establish:
- LPMQ confirmation, Tashih, or public distribution approval for this app package;
- that QuranEnc edition 1.0.1 is byte-for-byte the same as the official LPMQ Terjemah Edisi Penyempurnaan 2019;
- a verified page-to-ayah mapping, juz/hizb navigation, or printed mushaf page layout;
- final Arabic font/glyph coverage across all Indonesian waqf marks and Android devices;
- production-qualified microphone segmentation or robust ayah-end detection across devices; the current local VAD/endpoint heuristic is feasibility-only and requires physical-device calibration;
- scholarly validation of every displayed ayah/translation by a qualified reviewer.

Do not describe this development corpus as a production-cleared or Tashih-approved Quran package. Keep the content edition and version visible in the app and preserve all source attribution/translation conditions. Before a public release, complete the separate LPMQ and content-distribution gates in [Quran Data & Progress Specification](06-quran-data-progress-specification.md).
