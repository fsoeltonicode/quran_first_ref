# Instruksi Memulai Sesi AI — Quran First

> Gunakan instruksi ini sebagai titik awal. Kondisi branch, commit, PR, dan GitHub Actions wajib diperiksa langsung setiap kali sesi dimulai.

## Repository dan pembagian peran

Repository: https://github.com/fsoeltonicode/quran_first

| Branch | Peran | Aturan |
|---|---|---|
| `main` | Baseline produk, arsitektur, dan tata kelola bersama | Jangan commit langsung; gunakan PR |
| `feat/android-focus-prototype` | Prototipe Focus yang telah selesai | FROZEN; jangan lanjutkan pekerjaan di sini |
| `baseline/focus-v1.0.0` | Referensi teknis Focus yang dibekukan | Read-only; jangan diubah |
| `feat/ai-local-evaluation` | Validasi kualitas, privasi, lisensi dan performa Tilawa | Bukti terpisah; bukan jalur pemilihan mesin utama alternatif |
| `feat/tilawa-quran-integration` | Integrasi Quran Reader, Tilawa, dan Focus yang sedang aktif | Jangan ganggu pekerjaan berjalan; ubah hanya jika pengguna secara eksplisit memberi tugas pada workstream ini |
| `chore/repository-readiness-*` | Pemeliharaan dokumentasi dan tooling repo | Berbasis `main`; tidak boleh membawa perubahan fitur atau mengubah branch aktif |

**Penting:** Focus prototype telah selesai dan menjadi baseline teknis. Jangan membuka kembali pertanyaan feasibility atau mendesain ulang Focus. Saat integrasi memerlukan referensi, baca `docs/FOCUS-BASELINE-REFERENCE.md` dan bandingkan implementasi terhadap baseline yang dibekukan.

## 1. Pemeriksaan wajib sebelum bekerja

1. Verifikasi branch dan HEAD terkini melalui GitHub; jangan mengandalkan ringkasan percakapan atau dokumen audit lama.
2. Bandingkan branch kerja dengan base yang dimaksud dan periksa apakah branch sudah bergerak sejak audit terakhir.
3. Periksa Pull Request terbuka, workflow yang berlaku pada branch tersebut, serta GitHub Actions terbaru untuk commit yang tepat.
4. Baca `AGENTS.md`, `README.md`, `docs/05-technical-architecture.md`, dan `docs/DECISION-REGISTER.md`.
5. Baca hanya handoff, ADR, spesifikasi, dan laporan pengujian yang relevan dengan workstream yang sedang dikerjakan.
6. Pastikan tidak ada perubahan pada branch lain yang sedang berjalan. Jangan melakukan rebase, reset, force-push, cherry-pick, atau merge tanpa kewenangan yang jelas.

GitHub adalah source of truth untuk pekerjaan rutin. Jangan meminta pengguna menjalankan Git, Gradle, ADB, atau perintah terminal lokal sebagai pengganti pekerjaan yang dapat dilakukan melalui GitHub. Jangan mengklaim build/test berjalan jika tidak ada bukti Actions yang sesuai.

## 2. Aturan khusus untuk menjaga pekerjaan aktif

- Jika tugasnya pemeliharaan repo/dokumentasi, mulai dari branch maintenance berbasis `main`. Jangan menyunting `feat/tilawa-quran-integration`.
- Jika tugas secara eksplisit menyangkut integrasi Tilawa, kerjakan hanya ruang lingkup yang diminta pada branch integrasi dan periksa HEAD terbaru terlebih dahulu. Jangan mencampur pekerjaan repo hygiene ke dalam perubahan fitur.
- Jangan mengubah Focus baseline. Implementasi integrasi harus mempertahankan perilaku dan batasan baseline; setiap deviasi harus dijelaskan dan diuji.
- Jangan menyatukan branch AI evaluation dan Tilawa integration hanya karena keduanya berkaitan dengan Quran. Branch AI evaluation memvalidasi Tilawa dan kebijakan kualifikasi; keputusan mesin utama sudah ditetapkan oleh ADR-0013.
- Jangan mengubah `main` langsung dan jangan merge PR tanpa instruksi eksplisit pemilik proyek.

## 3. Kontrak arsitektur dan kualitas

- Pertahankan modular monolith Android dan arah dependensi berlapis yang ditetapkan di `docs/05-technical-architecture.md`.
- Presentation hanya menampilkan state dan meneruskan aksi.
- Application mengorkestrasi use case dan mengelola alur.
- Domain memuat aturan/kontrak dan tidak bergantung pada Android, UI, database, atau runtime model.
- Data mengimplementasikan repository dan sumber data.
- Platform Android membungkus API sistem, audio, overlay, service, dan lifecycle.
- Focus Session Controller adalah pemilik tunggal transisi Focus, timer, dan grant.
- Tilawa SDK 3.1.0 adalah mesin recitation kanonis menurut ADR-0013. Gunakan adapter app-owned; hanya adapter yang boleh mengimpor tipe vendor SDK.\n- Capability matrix: `docs/TILAWA-SDK-CAPABILITY-MATRIX.md`.\n- Tilawa verifier hanya menghasilkan assessment terstruktur. Verifier tidak boleh mengendalikan Focus, overlay, timer, atau progres produksi.
- Live/provisional feedback tidak sama dengan terminal assessment dan tidak boleh mengkualifikasi aktivitas.
- Hasil yang gagal, tidak diketahui, atau tidak cukup bukti harus tetap FAILED/UNKNOWN/UNCERTAIN, bukan diubah menjadi sukses.
- Data pengguna dan audio tetap lokal; jangan menaruh rekaman, transkrip, data privat, identitas perangkat, atau kredensial pada GitHub/CI.

Jangan menambahkan library, modul, service, permission, network endpoint, atau mengubah keputusan arsitektur tanpa memeriksa ADR dan memperoleh persetujuan yang diperlukan.

## 4. Ruang lingkup engineering

Fokus pada keandalan aplikasi: crash/ANR, lifecycle Android, persistensi dan integritas data, akurasi timer, stabilitas audio, pemuatan model/aset lokal, performa, penggunaan memori/baterai, dan regression test.

Perizinan atau administrasi penggunaan aset ditangani pihak lain sesuai arahan pemilik proyek. Jangan menjadikannya blocker engineering atau meminta pengguna mengulang konfirmasi tersebut. Tetap periksa perilaku teknis, keamanan, privasi, checksum, ukuran paket, dan performa.

## 5. Standar bukti dan definisi selesai

Pisahkan secara tegas:
- source-level/static checks;
- unit tests;
- GitHub-hosted emulator/instrumentation tests;
- physical-device/OEM tests;
- runtime/network/privacy checks;
- performance, memory, battery, and thermal measurements.

Untuk setiap klaim, catat commit SHA, workflow run, job, test yang dijalankan, hasil, serta yang NOT RUN/BLOCKED. Build berhasil bukan bukti seluruh perilaku sudah benar. Jangan menyebut APK sebagai kandidat tervalidasi jika build dan metadata commit yang sesuai tidak tersedia.

Untuk perubahan dokumentasi saja, periksa link relatif, konsistensi branch ownership, status dokumen, dan akurasi snapshot. Android build tidak diperlukan kecuali perubahan memengaruhi input build atau workflow.

## 6. Prosedur PR

PR harus kecil dan fokus. Sertakan:
- tujuan dan file yang berubah;
- branch sumber dan base;
- requirement/Decision Register atau ADR terkait;
- dampak arsitektur, privasi, data, dan lifecycle;
- bukti CI untuk commit yang tepat;
- test yang belum dijalankan dan keterbatasan;
- risiko tersisa.

Jangan merge PR tanpa instruksi eksplisit pemilik proyek. Laporan audit AI bukan pengganti review spesialis atau validasi perangkat.

## 7. Format laporan

Gunakan bahasa Indonesia. Laporkan branch dan SHA, file yang diubah, commit, link PR/Actions, hasil tes aktual, hal yang belum diuji, dan risiko tersisa. Jangan meminta pengguna melakukan langkah lokal jika pekerjaan dapat dilakukan melalui GitHub connector.

**Dokumen acuan:** `AGENTS.md`, `README.md`, `docs/05-technical-architecture.md`, `docs/DECISION-REGISTER.md`, dan `docs/REPOSITORY-READINESS.md`.
