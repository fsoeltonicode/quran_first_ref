# Audit Teknis Tilawa v6 dan Rencana Pekerjaan Berikutnya

**Tanggal audit:** 31 Desember 2026
**Repository:** fsoeltonicode/quran_first
**Branch kerja:** feat/tilawa-quran-integration
**Baseline implementasi yang diaudit:** 9546eea0ca62d593b69baa3f31cda8fbf8f4a510
**Status dokumen:** Audit teknis dan rekomendasi engineering; bukan persetujuan produk baru.

> **Batas kewenangan:** Dokumen ini tidak mengubah keputusan produk yang telah disetujui dan tidak membuka kembali keputusan yang berstatus BLOCKED atau DEFERRED. Tidak ada perubahan pada main, tidak ada penggabungan branch, dan tidak ada keputusan kelulusan AI yang ditambahkan.

## 1. Ringkasan eksekutif

Branch ini sudah memiliki fondasi integrasi awal Tilawa v6: dependency SDK dipatok, adapter awal berada di data layer, pemeriksaan aset lokal disiapkan, dan pemeriksaan statis arsitektur/privasi ditambahkan ke CI.

Namun, branch **belum build-green dan belum siap dihubungkan ke alur produk**. GitHub Actions run #338 gagal pada compileDebugKotlin. Quality gate arsitektur dan pemeriksaan whitespace lulus, tetapi tes unit, APK, serta pemeriksaan merged manifest tidak selesai karena kompilasi gagal.

Rekomendasi urutan kerja:

1. Perbaiki error kompilasi yang sudah terbukti pada run #338.
2. Tuntaskan audit semantik adapter terhadap API SDK, terutama pemetaan jenis aktivitas, passage, event dan akhir sesi.
3. Tambahkan contract tests untuk alur normal, kegagalan, cancellation, dan event yang tidak dikenal.
4. Rapikan kontrak identitas model/aset dan status akhir audio melalui proposal perubahan teknis yang tidak mengubah kebijakan produk.
5. Implementasikan native audio capture/resampling secara terpisah dan teruji.
6. Buktikan merged manifest serta tidak adanya network egress.
7. Selesaikan hak distribusi aset sebelum memasukkan file model/reference.
8. Lakukan uji perangkat dan evaluasi komparatif yang terkendali.
9. Pertahankan DEC-011 dan DEC-012 sebagai BLOCKED sampai syarat reviewer dan bukti statistik dipenuhi.

**Tidak direkomendasikan menghubungkan adapter ke UI, progress, atau Focus sekarang.** Koneksi itu baru boleh dimulai setelah kontrak dan adapter stabil, seluruh test gate minimum lulus, dan tidak ada jalan yang mengubah provisional feedback menjadi qualification.

## 2. Snapshot branch dan bukti validasi

| Item | Kondisi yang terverifikasi |
|---|---|
| Branch | feat/tilawa-quran-integration |
| Head yang diaudit | 9546eea0ca62d593b69baa3f31cda8fbf8f4a510 |
| Perbandingan dengan main | 269 commit ahead, 0 behind pada saat audit |
| PR terbuka dari branch | Tidak ditemukan |
| GitHub Actions | Run #338 — FAILURE |
| Architecture/privacy quality gate | PASS |
| git diff --check | PASS |
| Gradle compile | FAIL pada :app:compileDebugKotlin |
| Unit test / APK | Tidak selesai karena compile failure |
| Merged-manifest check | SKIPPED |
| Instrumentation test | SKIPPED |

Bukti: [GitHub Actions run #338](https://github.com/fsoeltonicode/quran_first/actions/runs/52830733915) · [Commit baseline](https://github.com/fsoeltonicode/quran_first/commit/9546eea0ca62d593b69baa3f31cda8fbf8f4a510) · [Branch](https://github.com/fsoeltonicode/quran_first/tree/feat/tilawa-quran-integration).

### 2.1 Error kompilasi yang harus diperbaiki terlebih dahulu

Log run #338 menunjukkan:

1. TilawaLocalAssetBundle.kt:114: properti internal mengekspos tipe argumen PinnedAsset yang masih private-in-class.
2. TilawaLocalRecitationVerifier.kt:335 dan :358: unresolved reference RecitationAssessment.
3. TilawaLocalRecitationVerifier.kt:364: compiler tidak dapat menginferensikan tipe parameter; periksa kembali setelah error simbol RecitationAssessment diperbaiki karena bisa merupakan error turunan.

Ini adalah blocker aktual, bukan dugaan. Perbaikannya harus kecil dan tidak mengubah hasil kebijakan penilaian.

### 2.2 Apa yang sudah terbukti dan belum terbukti

**Sudah terbukti:**
- GitHub Actions berhasil menjalankan architecture/privacy quality gate.
- SDK dan dependency native berhasil melewati tahap metadata/dependency checks dan masuk ke proses merge native library; log menyebut libtilawa.so dan ONNX Runtime.
- Pemeriksaan whitespace commit lulus.

**Belum terbukti:**
- Build Kotlin, lint, unit tests dan APK lengkap.
- Tidak adanya permission INTERNET pada manifest hasil merger.
- Tidak adanya koneksi keluar saat runtime.
- Akurasi dan ketepatan temuan pada bacaan nyata.
- Performa, memori, suhu, baterai dan lifecycle pada perangkat fisik.
- Hak distribusi model, verifier, dan reference.

Jangan menyebut SDK sudah lolos integrasi hanya karena dependency berhasil di-resolve.

## 3. Keputusan yang harus dipertahankan

| Keputusan | Batas yang wajib dipertahankan |
|---|---|
| DEC-025 | Tilawa v6 kandidat utama Stage A; Abdou Quran-ASR Small tetap comparator independen. Ini bukan persetujuan kualitas produksi. |
| DEC-030 | Dua fase: live feedback provisional dan satu terminal assessment setelah rekaman selesai. Live feedback tidak boleh mengkualifikasi, menambah progress atau memicu Focus. |
| DEC-031 | SDK dev.tilawa:tilawa-android:3.1.0, v6 Lite, verifier wajib dan ref-v6-45; telemetry/evidence/pronunciation nonaktif; aset lokal; INTERNET dihapus dari merged manifest. |
| DEC-011 — BLOCKED | Rubrik qualification tilawah dan memorisasi memerlukan persetujuan reviewer Quran yang memenuhi kualifikasi. |
| DEC-012 — BLOCKED | Target false-qualified risk, ukuran challenge set, metode statistik, confidence interval, subgroup dan calibration report serta approval tertulis belum ditutup. |
| DEC-013 — DEFERRED | Tajwid/pronunciation tidak masuk Stage A. |
| DEC-029 / hak distribusi | Tidak boleh mengemas atau mendistribusikan aset sebelum gerbang hak dan lisensi yang berlaku diselesaikan. |
| DEC-006/007 | Sumber Quran dan page map tetap mengikuti hak/otorisasi terpisah; jangan menganggap reference internal SDK menggantikan sumber Quran canonical produk. |

**Larangan eksplisit:** tidak membuat policy yang mengeluarkan production QUALIFIED, tidak mengubah Focus unlock, tidak menyimpan progress terverifikasi, tidak membuat angka threshold sementara seolah-olah telah disetujui, dan tidak mengaktifkan Stage B.

## 4. Hasil audit teknis mendalam

### 4.1 ADR-0012 dan pin SDK

Keputusan teknis yang terdokumentasi:
- SDK: dev.tilawa:tilawa-android:3.1.0.
- Model: tilawa-v6-lite-int8@2.
- Verifier: tilawa-v6-verifier-int8@2.
- Reference: ref-v6-45.json / tilawa-hafs-v6-45.
- Total ukuran payload yang dipatok: 41,697,136 bytes, sekitar 41.70 MB, belum termasuk SDK, ONNX Runtime, native libraries dan resource aplikasi.
- Audio SDK: mono 16 kHz Float32.
- Runtime lokal: CPU baseline, satu thread; telemetry dan evidence recording nonaktif.

SDK upstream ditandai experimental. Oleh sebab itu kompatibilitas API bukan bukti stabilitas, akurasi, atau kelayakan produksi. Setiap peningkatan versi harus menjadi perubahan terpisah dengan audit ulang.

### 4.2 Kompatibilitas API dan semantik adapter

Temuan yang perlu ditangani:

1. **Passage satu surah.** API Passage Android memakai satu nomor surah dan rentang ayat. Passage Quran First lintas-surah harus ditolak secara eksplisit; jangan memotong atau mengubah passage diam-diam.
2. **Terminal event.** SDK tidak menyediakan event positif khusus yang membuktikan passage selesai cocok. session.end() menguras inference dan mengembalikan event akhir. Adapter harus menghasilkan satu terminal assessment app-owned setelah end, dengan deduplikasi event yang juga muncul di stream.
3. **Tidak ada bukti positif lengkap.** Position menunjukkan posisi kata, bukan bukti bahwa seluruh ayat atau passage telah selesai dibaca. Implementasi sekarang sengaja mengosongkan matchedAyahs, tidak mengisi estimated coverage dan tidak mengeluarkan MATCHED. Pertahankan perilaku konservatif ini sampai ada bukti yang sah dan tervalidasi.
4. **Unknown event.** Event atau state yang tidak dikenal harus menghasilkan UNCERTAIN, bukan dianggap cocok.
5. **Jenis aktivitas.** Adapter saat ini memanggil startMemorization() tanpa membedakan request.activityType. Sebelum wiring, verifikasi dokumentasi/API apakah entry point ini memang benar untuk TILAWAH dan MEMORIZATION. Jika SDK membedakan keduanya, buat pemetaan eksplisit dan tes; jangan mengasumsikan keduanya identik.
6. **Audio lifecycle.** SDK meminta event stream dikoleksi sebelum pushAudio(). Audio harus dikirim berurutan melalui operasi suspendable, bukan dari callback real-time.
7. **Error stream.** Kegagalan event collector harus menjadi technical failure yang eksplisit. Cancellation tetap cancellation, tidak boleh diubah menjadi assessment yang tampak berhasil.

### 4.3 Asset integrity dan penyimpanan

Adapter asset saat ini:
- Memeriksa ukuran dan SHA-256 dari aset yang dipaketkan.
- Menyalin ke direktori privat noBackupFilesDir.
- Memeriksa cache SDK jika file cache ada.
- Menggunakan local file URI dan gagal tertutup jika aset tidak tersedia.
- Tidak menyediakan fallback download HTTPS.

Catatan:
- File biner belum dimasukkan ke repository. README aset menjelaskan bahwa penambahan menunggu gerbang hak distribusi.
- Pemeriksaan lokal file tidak membuktikan runtime SDK tidak mencoba jaringan. Bukti network audit tetap wajib.
- Simpan hanya aset yang hak pakainya sudah jelas. Jangan memasukkan private corpus, rekaman pengguna, transcript, atau data evaluasi sensitif ke GitHub/CI.
- Pastikan asset preflight berjalan sebelum engine menginisialisasi atau menggunakan cache. Uji cache yang ukuran filenya benar tetapi hash salah.

### 4.4 Kontrak Kotlin domain

Kontrak saat ini telah memisahkan:
- LiveFeedback provisional;
- TerminalAssessment;
- AssessmentOutcome (MATCHED, MISMATCHED, UNCERTAIN, TECHNICAL_FAILURE);
- QualificationDecision dan QualificationStatus;
- AudioChunk mono 16 kHz Float32;
- passage canonical dengan edisi, versi, tradisi, koordinat dan checksum reference.

Dua celah kontrak yang sudah dicatat di ADR-0012:

**A. Identitas aset belum lengkap.** ModelIdentity.assetChecksumSha256 hanya menampung satu checksum. Assessment belum membawa identitas streaming model, verifier, reference dan konfigurasi runtime secara lengkap. Sebelum bukti kualitas disimpan, siapkan proposal additive untuk struktur identitas aset yang eksplisit. Jangan mengubah makna keputusan produk atau mengklaim model identity lengkap saat ini.

**B. Akhir audio belum eksplisit.** Flow<AudioChunk> tidak membawa alasan akhir stream. Cancellation sudah dapat dipisahkan, tetapi interupsi mikrofon, stop normal dan kegagalan capture perlu dibedakan secara tegas. Siapkan proposal kontrak additive untuk end reason/status input; minta review sebelum mengubah kontrak Stage A yang sudah dibekukan.

Tambahan yang perlu diuji: urutan sequence, kontinuitas offset berdasarkan jumlah sampel, empty stream, stream berakhir tanpa terminal, double terminal, dan cleanup buffer saat cancellation/failure.

### 4.5 Arsitektur dan privasi

Batas arsitektur yang harus dijaga:
- SDK hanya di data/platform adapter.
- Domain dan application tidak boleh mengimpor Android atau Tilawa.
- Adapter tidak memanggil Focus controller, UI, atau progress repository.
- Capture mikrofon hanya dimulai setelah aksi eksplisit pengguna dan status perekaman terlihat.
- Audio dan semua data turunan tetap lokal.
- Tidak ada telemetry, analytics, crash upload, report submission, remote inference, asset download runtime, atau fallback cloud.
- Tidak menyimpan rekaman mentah secara permanen.
- Merged manifest harus diperiksa, bukan hanya manifest sumber.

Quality gate statis saat ini lulus, tetapi itu tidak menggantikan merged-manifest scan, runtime network capture, SBOM, threat-model dan privacy/security review.

## 5. Rencana pekerjaan berikutnya — urutan wajib

Pekerjaan disusun berdasarkan dependency. Jangan melompati gate yang gagal.

### JOB-01 — Pulihkan build hijau (P0, wajib pertama)

**Scope**
- Perbaiki visibility PinnedAsset / PINNED_ASSETS agar tidak mengekspos private type.
- Tambahkan import domain RecitationAssessment yang hilang.
- Evaluasi ulang error inferensi tipe di baris 364 setelah simbol domain tersedia.
- Jangan mengubah output policy, asset pin, atau keputusan produk.

**Acceptance criteria**
- Architecture/privacy gate PASS.
- compileDebugKotlin PASS.
- lintDebug, testDebugUnitTest, assembleDebug PASS.
- CI run terikat pada commit yang benar dan dapat dibuka.
- Tidak ada private data dalam artifact/log.

**Output:** commit perbaikan build dan CI hijau.

### JOB-02 — Kunci semantik SDK adapter (P0)

**Scope**
- Konfirmasi pemakaian startMemorization() untuk kedua activity type atau petakan entry point yang tepat.
- Uji passage satu surah dan penolakan lintas-surah.
- Uji urutan event, deduplikasi event stream vs hasil end(), dan tepat satu terminal event.
- Uji state/event unknown sebagai UNCERTAIN.
- Pastikan SDK exception menjadi TECHNICAL_FAILURE; cancellation tetap cancellation.
- Pastikan temuan checker hanya berlaku pada passage yang diminta.
- Pastikan tidak ada kondisi kosong/diam yang disimpulkan sebagai MATCHED.

**Acceptance criteria**
- Contract tests untuk normal, mismatch, unknown, error, cancellation, empty audio, missing terminal, duplicate terminal dan multi-surah rejection.
- Tidak ada event provisional yang dapat mencapai qualification policy.
- Tidak ada side effect ke Focus/progress.

**Output:** adapter behavior yang teruji, tanpa wiring UI.

### JOB-03 — Proposal penguatan domain contract (P1)

**Scope**
- Usulkan struktur identitas yang dapat mencatat model, verifier, reference, runtime, tier, konfigurasi relevan dan checksum masing-masing.
- Usulkan representasi akhir stream yang membedakan normal stop, user cancellation, capture interruption, dan technical failure.
- Pertahankan interface SDK-neutral dan inward dependency.
- Buat catatan kompatibilitas/migrasi serta test cases.

**Approval boundary**
- Ini perubahan pada kontrak Stage A yang sudah dibekukan. Siapkan proposal terlebih dahulu; jangan diam-diam mengubah semantik kontrak atau status keputusan produk.
- Tidak ada angka threshold atau aturan qualification baru dalam pekerjaan ini.

**Acceptance criteria**
- Review arsitektur dan owner untuk perubahan kontrak additive.
- Domain tetap bebas dari Android/SDK.
- Serialization/evidence shape dapat diuji dan tidak memuat audio/transcript.

**Output:** proposal kontrak, lalu implementasi setelah review yang diperlukan.

### JOB-04 — Native Android audio capture (P1, setelah JOB-01/02)

**Scope**
- Adapter mikrofon Android terpisah dari Tilawa adapter.
- Permission dan user consent; visible recording state.
- Capture PCM, konversi/resampling mono 16 kHz Float32.
- Chunk bounded, ordered, monotonic offset dan sample validation.
- Tangani silence, clipping, low level, interruption, permission revoked, device route change dan lifecycle stop.
- Cleanup buffer saat normal end, cancellation dan failure.
- Tidak menulis rekaman ke disk.

**Acceptance criteria**
- Unit tests untuk converter/resampler dan chunk contract.
- Instrumentation test untuk permission/lifecycle.
- Tidak ada blocking inference/push pada real-time capture callback.
- Input invalid menjadi status teknis/uncertain yang sesuai, bukan mismatch bacaan.

**Output:** capture adapter teruji, belum ada UI produk penuh.

### JOB-05 — Privacy/offline proof (P1, sebelum perangkat memakai aset)

**Scope**
- Build merged manifest dan pastikan permission INTERNET benar-benar hilang setelah seluruh dependency digabung.
- Audit manifest dari SDK dan semua dependency transitif.
- Jalankan runtime network observation pada inisialisasi, inference, session end, error dan cold/warm cache.
- Buktikan telemetry/evidence/report API tidak dipanggil.
- Buat SBOM dan catatan versi dependency.
- Pastikan tidak ada audio, transcript, token, voice-derived data atau stable identifier yang keluar.

**Acceptance criteria**
- CI merged-manifest gate PASS.
- Runtime capture menunjukkan tidak ada egress selama skenario yang diuji.
- Semua endpoint/network behavior yang ditemukan dijelaskan; bila ada egress yang tidak dapat dimatikan, hentikan integrasi.
- Privacy/security reviewer dapat meninjau bukti.

**Output:** offline/privacy evidence pack.

### JOB-06 — Hak aset dan packaging (P1, berjalan paralel; gate sebelum bundling)

**Scope**
- Pastikan izin penggunaan, redistribusi, penggunaan komersial bila relevan, attribution dan batasan lisensi untuk SDK, model, verifier, reference dan native runtime.
- Verifikasi apakah bundling di APK/AAB dan distribusi melalui kanal yang direncanakan diizinkan.
- Baru setelah clearance, masukkan tiga file yang tepat dan uji hash/size.
- Ukur ukuran APK/AAB per ABI dan dampak native runtime.

**Acceptance criteria**
- Bukti tertulis dari pemilik hak/penasihat yang berwenang.
- Hash/size semua file sesuai pin.
- Corrupt/missing/mismatched asset gagal tertutup.
- Tidak ada runtime fetch.
- Tidak ada aset private atau tidak berizin di Git.

**Output:** asset provenance and packaging report. Jika hak belum jelas, tetap gunakan fail-closed stub; jangan memasukkan aset.

### JOB-07 — Device validation dan performance (P2, setelah JOB-01 sampai JOB-06)

**Scope**
- Uji perangkat Android rendah, menengah dan tinggi yang mewakili minSdk/hardware floor.
- Catat cold/warm initialization, real-time factor/latency, memory, thermal, battery, crash, lifecycle dan recovery.
- Uji noise, echo, jarak mikrofon, recitation speed, jeda, pengulangan, dan kondisi input yang wajar.
- Pisahkan hasil emulator dari perangkat fisik.

**Acceptance criteria**
- Matriks perangkat/API/ABI lengkap.
- Setiap hasil terikat commit, SDK version, asset hash, konfigurasi dan perangkat.
- Tidak ada klaim lulus akurasi hanya dari latency/performance.
- Batas operasional dan failure mode ditulis.

**Output:** device feasibility report.

### JOB-08 — Comparative AI evaluation (P2, track evaluasi terkontrol)

**Scope**
- Bandingkan Tilawa v6 dengan Abdou Quran-ASR Small sesuai DEC-025.
- Gunakan dataset yang hak dan consent-nya jelas, dengan speaker/session-disjoint partitions.
- Pre-register metode, challenge set, metrik dan confidence interval sesuai proses DEC-012.
- Analisis false-qualified, false warning, missed error, uncertainty, calibration dan subgroup.
- Dataset/audio pribadi tetap di lingkungan evaluasi yang disetujui, tidak di GitHub atau CI.

**Acceptance criteria**
- Reproducible evaluation manifest tanpa data pribadi.
- Train/dev/test leakage dicegah.
- Hasil kedua model memakai test split yang sama.
- Hasil vendor tidak diperlakukan sebagai validasi independen.

**Output:** comparative evaluation report untuk ditinjau ML, Product dan reviewer Quran.

### JOB-09 — Qualified Quran review dan policy gate (BLOCKED; bukan pekerjaan AI yang dapat menyetujui sendiri)

**Scope**
- Reviewer Quran yang memenuhi kualifikasi menyusun dan menyetujui rubrik tilawah dan memorisasi terpisah: completion, partial reading, accepted variants, waqf/resumption, retries dan feedback.
- Product/ML/Quran reviewers menetapkan target false-qualified risk, ukuran challenge set, metode statistik, confidence intervals, subgroup dan calibration reports.
- Catat nama/peran approver, tanggal, versi rubric, evidence dan approval tertulis sesuai Decision Register.

**Acceptance criteria**
- DEC-011 ditutup hanya oleh reviewer/owner yang berwenang.
- DEC-012 ditutup dengan protokol dan bukti yang telah disetujui.
- Tanpa closure tersebut, tidak ada production QUALIFIED, progress advancement, atau Focus unlock dari AI.

**Output:** signed policy and quality-gate record. Sampai itu ada, status tetap BLOCKED.

### JOB-10 — Application orchestration/UI (P3, terakhir)

**Scope**
- Integrasikan capture dan verifier melalui application coordinator.
- Tampilkan status permission, recording, provisional feedback, processing, terminal assessment, uncertain, technical failure dan cancellation secara jujur.
- Qualification policy hanya menerima terminal assessment.
- Jangan sambungkan ke progress/Focus unlock selama DEC-011/012 masih BLOCKED.
- Focus tetap hanya menerima keputusan melalui application boundary yang sudah ada; tidak ada SDK reference di Focus.

**Acceptance criteria**
- UI tidak memanggil SDK langsung.
- Live feedback tidak dapat menulis progress.
- Cancellation tidak menghasilkan assessment pass.
- Terminal assessment maksimal satu.
- Tidak ada akses Focus atau progress dari adapter.

**Output:** vertical slice Stage A untuk feasibility yang tetap fail-closed.

## 6. Dependency map dan urutan eksekusi

Urutan yang disarankan:

- JOB-01 Build green
- JOB-02 Adapter semantics + contract tests
- JOB-03 Contract proposal/review berjalan setelah temuan JOB-02
- JOB-04 Audio capture setelah JOB-01/02 dan kontrak audio direview
- JOB-05 Offline/privacy proof
- JOB-06 Rights + asset packaging gate; pemeriksaan hak dapat paralel, bundling menunggu clearance
- JOB-07 Device validation
- JOB-08 Comparative evaluation
- JOB-09 Qualified review + quality policy; tetap BLOCKED sampai approval
- JOB-10 Application/UI vertical slice setelah adapter, capture dan privacy gate siap

JOB-06 dapat berjalan paralel sebagai pemeriksaan legal/hak, tetapi bundling aset harus menunggu clearance. JOB-09 tidak boleh dilewati atau digantikan oleh keputusan teknis AI.

## 7. Risiko yang harus dipantau

| Risiko | Dampak | Mitigasi |
|---|---|---|
| SDK experimental / API berubah | Adapter rusak saat upgrade | Pin versi; upgrade hanya lewat audit dan CI baru |
| SDK tidak memberi positive completion | False pass jika ketiadaan warning dianggap cocok | Tetap UNCERTAIN sampai bukti positif lengkap tersedia |
| Model/reference mismatch | Evaluasi tidak sah | SHA-256 + ukuran + version identity untuk semua aset |
| Multi-surah passage tidak didukung | Passage dipotong diam-diam | Tolak secara eksplisit; jangan transform passage |
| Audio interupsi tidak teridentifikasi | Assessment teknis salah klasifikasi | Tambahkan explicit stream end reason melalui review kontrak |
| Transitive INTERNET / hidden egress | Melanggar local-only policy | Merged manifest gate + runtime network audit |
| Aset belum memiliki clearance | Risiko hak distribusi | Jangan bundling sebelum bukti tertulis |
| False qualification | Progress/Focus unlock yang salah | DEC-011/012 tetap BLOCKED; AI tidak memutuskan production qualification |
| Device resource overhead | Performa buruk, panas, konsumsi baterai | Uji perangkat fisik dan ABI yang ditargetkan |

## 8. Definition of done untuk increment integrasi

Increment integrasi baru boleh dinyatakan selesai bila:
- build, lint, unit tests dan APK pada GitHub Actions lulus untuk commit yang disebut;
- merged manifest check dan offline/network proof lulus;
- asset identity dan rights/provenance jelas;
- adapter tests mencakup lifecycle, cancellation, unknown events dan terminal semantics;
- audio tests mencakup format, ordering, interruption dan cleanup;
- hasil perangkat fisik dipisahkan dari emulator;
- tidak ada data pribadi atau rekaman di GitHub/CI;
- seluruh keputusan produk yang masih OPEN/BLOCKED tetap pada statusnya;
- PR berisi requirement/DEC mapping, bukti test, batas privasi, known limitations dan link commit/run;
- tidak ada merge ke main tanpa instruksi eksplisit product owner.

## 9. Next job yang direkomendasikan sekarang

**Mulai dari JOB-01 saja.** Perbaiki tiga error kompilasi yang tercatat pada run #338, lalu jalankan ulang workflow di branch yang sama. Jangan menambahkan microphone capture, UI wiring, aset biner, atau qualification logic sebelum build hijau dan hasilnya ditinjau.

Setelah JOB-01 lulus, lanjut JOB-02 untuk menguji semantik SDK adapter. Ini adalah urutan paling kecil risikonya dan menghasilkan bukti yang dapat dipakai untuk keputusan teknis berikutnya.

## 10. Referensi repository dan upstream

- [AGENTS.md](../AGENTS.md)
- [Technical Architecture](05-technical-architecture.md)
- [Decision Register](DECISION-REGISTER.md)
- [Stage A Tilawa Contract](08-stage-a-tilawa-contract.md)
- [ADR-0012](adr/0012-tilawa-v6-android-sdk.md)
- [Android CI run #338](https://github.com/fsoeltonicode/quran_first/actions/runs/52830733915)
- [Pinned Tilawa Android SDK source](https://github.com/yazinsai/tilawa/tree/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-android)
- [Pinned v6 model registry](https://github.com/yazinsai/tilawa/blob/1250b002f6dfb47dfa79adadc06a291299e9f13a/packages/tilawa-core/src/models-v6.json)

---
**Audit conclusion:** Branch ini berada pada tahap initial feasibility adapter, belum pada tahap end-to-end recitation verification. Build harus dipulihkan lebih dahulu. Tidak ada dasar teknis maupun persetujuan produk untuk menyatakan AI sudah dapat mengesahkan bacaan atau membuka Focus.


---

## Addendum — MSI reader alignment implementation (1 January 2027)

This addendum records work performed after the audit baseline above, following the product owner's instruction to proceed carefully with the reader alignment. The earlier recommendations and CI snapshot remain historical evidence for commit `9546eea`; they are not a statement of the current branch head.

### Implemented scope

- The reader now renders the original MSI Arabic source string as its only Arabic text line.
- The Tilawa reference remains internal to the verifier and is used for passage word counts and 1-based word positions; it is no longer rendered as a duplicate Arabic line.
- `QuranWordAligner` maps reference word positions onto UTF-16 ranges in the unchanged MSI string.
- Matching normalization is temporary and is never applied to the displayed Quran text.
- A word is highlighted only when every normalized reference character has one unambiguous, identical character position across all optimal alignments. A word with an unmatched or ambiguous character is left unhighlighted.
- The live position uses the primary highlight; confirmed findings and provisional findings use separate visual treatments. The underlying assessment certainty is unchanged.

### Validation added

- JVM unit tests cover exact mapping, superscript-alef/tokenization differences, partial word failure, high-difference fallback, repeated-letter ambiguity, and UTF-16 offsets.
- An opt-in Android instrumentation test checks all 6,236 bundled ayahs, in-range/non-overlapping source spans, and a minimum 98% safe reference-word mapping ratio.
- A Compose instrumentation test checks that the first reader ayah displays the MSI text and does not render the separate Tilawa reference line.
- The existing Compose corpus-ready matcher was corrected to use a stable substring because its previous exact matcher did not match the longer status text.

These tests are acceptance checks added to the branch; their execution status must be taken from the matching GitHub Actions run, not inferred from their presence.

### Product and policy boundaries unchanged

This implementation does not change the SDK adapter's assessment semantics, live-feedback/terminal-event contract, audio handling, passage coverage rules, qualification policy, Focus behavior, or progress writes. It does not introduce a production `QUALIFIED` outcome and does not close DEC-011 or DEC-012. The MSI/translation corpus remains a development-only POC and is not Tashih-approved or cleared for public distribution.


---

## Addendum — Hybrid recitation activity and ayah-end detection (1 January 2027)

### SDK finding

The pinned Tilawa Android SDK 3.1.0 exposes live Position and Checker events, but no dedicated positive “recitation started” or “ayah completed” event. The SDK session end operation is the explicit session-drain operation; it is not an automatic per-ayah completion callback. The app therefore owns endpoint detection and must not describe it as an SDK-native event.

### Implemented on feat/tilawa-quran-integration

- Added a platform-neutral RecitationActivityDetector that consumes transient 100 ms PCM chunks and estimates speech start using a conservative RMS/peak gate.
- A locked Tilawa word-position event can also confirm speech start, including when the device's microphone level falls below the energy threshold.
- Automatic ayah end requires both the selected ayah's final expected word to be locked and 1.2 seconds of subsequent low-energy audio. A pause before the final word cannot finish the ayah.
- On endpoint detection, the controller stops the microphone normally so the existing verifier calls the SDK session end operation and produces its terminal assessment. Manual stop remains available.
- The UI adds a hybrid “Lanjut otomatis” switch, default OFF. When enabled, it advances one ayah only after the auto-detected endpoint has produced the terminal assessment. End detection and correctness assessment remain separate signals.
- Unit tests cover consecutive speech chunks, background-noise rejection, silence before the final word, final-word-plus-silence completion, one-shot endpoint behavior, and SDK-position fallback.

### Limits and validation required

The detector is heuristic and feasibility-only. RMS/peak thresholds and the 1.2-second endpoint window need physical-device calibration, including low-volume recitation, speaker distance, background noise, echo, breath pauses, waqf, and device-specific audio processing. If Tilawa never locks the final word, automatic completion deliberately does not fire; the user must stop manually. A long pause after a locked final word may trigger endpoint detection. The switch is off by default.

This feature does not change the Tilawa SDK assessment mapping, finding certainty, qualification policy, progress writes, or Focus behavior. It does not create a production QUALIFIED outcome and does not close DEC-011/012.

### CI correction

The previous run #586 had a green build/lint/unit-test/APK job, but the optional Android instrumentation job failed at test compilation because the Compose test dependency does not provide assertDoesNotExist. The test now uses the supported semantics-node query with a JUnit assertion. This correction must be confirmed by a new CI run; run #586 remains failed and must not be reported as green.
