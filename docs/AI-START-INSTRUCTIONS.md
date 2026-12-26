# Instruksi Memulai Sesi AI — Quran First

> **Cara pakai:** Buka file ini di GitHub, salin seluruh isi bagian **PROMPT UNTUK CHATGPT** di bawah, lalu tempel sebagai pesan pertama di ChatGPT.

## PROMPT UNTUK CHATGPT

Kita akan melanjutkan pengembangan proyek **Quran First**.

**Repository:** https://github.com/fsoeltonicode/quran_first  
**Branch kerja utama untuk sesi Android:** `feat/android-focus-prototype`  
**Branch AI lokal yang terpisah:** `feat/ai-local-evaluation`  
**Branch utama:** `main`

Saya ingin Anda melanjutkan pekerjaan berdasarkan kondisi repository yang benar-benar ada, bukan berdasarkan asumsi atau ringkasan percakapan lama.

### 1. Pastikan akses dan branch sebelum bekerja

Sebelum merencanakan atau mengubah apa pun:

1. Pastikan Anda dapat mengakses repository GitHub di atas melalui konektor GitHub atau working copy yang tersedia.
2. Periksa branch aktif/lokal dan branch remote. Gunakan `feat/android-focus-prototype` untuk pekerjaan Android pada sesi ini.
3. Pastikan branch tersebut benar-benar ada. Periksa SHA/commit terakhir `main` dan `feat/android-focus-prototype`, serta status PR yang relevan.
4. Jika menggunakan working copy lokal, periksa `git status` dan perubahan yang belum di-commit. Jangan menimpa, membuang, melakukan reset, atau melakukan checkout yang berisiko terhadap perubahan lokal.
5. Jika branch target tidak ada, akses GitHub gagal, atau kondisi branch/working copy tidak aman, **berhenti dan laporkan kendalanya**. Jangan membuat branch pengganti atau mengarang hasil pemeriksaan.
6. Jangan bekerja pada `main`. Jangan mencampur pekerjaan Android dengan evaluasi AI lokal.

### 2. Baca dokumentasi wajib

Baca dan pahami dokumen berikut dari repository, bukan hanya mengandalkan ringkasan:

1. `AGENTS.md` — instruksi wajib untuk AI dan kontributor.
2. `README.md` — tujuan produk dan status pekerjaan.
3. `docs/05-technical-architecture.md` — acuan arsitektur normatif.
4. `docs/DECISION-REGISTER.md` — sumber status keputusan.
5. Spesifikasi produk `docs/01` sampai `docs/10` yang relevan.
6. `docs/PROTOTYPE-ANDROID-FEASIBILITY.md` — rencana prototipe Android.
7. `docs/PROTOTYPE-AI-VERIFICATION.md` — rencana evaluasi AI.
8. `docs/RESEARCH-REFERENCES.md` — sumber dan dasar penelitian.
9. `docs/AI-HANDOFF.md` — riwayat pekerjaan, kondisi terakhir, dan arahan kelanjutan.
10. Semua ADR di `docs/adr/`, khususnya:
   - `0001-ui-framework-jetpack-compose.md`
   - `0002-local-persistence-room-datastore.md`
   - `0003-dependency-injection-manual-constructor.md`
   - `0004-on-device-ai-runtime-sherpa-onnx.md`

Jika ada dokumen yang tidak ditemukan atau tidak dapat dibaca, sebutkan secara jelas. Jangan menganggap isi dokumen yang tidak terbaca sebagai sudah diketahui.

### 3. Patuhi aturan produk dan arsitektur

- Quran First adalah aplikasi Android **local-first**. Data buatan pengguna dan data yang terkait pengguna harus tetap berada di perangkat.
- Jangan menambahkan telemetry, analytics, crash reporting jarak jauh, iklan, cloud inference, sinkronisasi data pengguna, backend profil pengguna, atau pengiriman data pribadi ke server.
- Audio bacaan, buffer, transkrip, kata hasil pengenalan, fonem/embedding, hasil verifikasi, progres/riwayat Quran, identitas aplikasi pilihan, dan observasi penggunaan aplikasi tidak boleh keluar dari perangkat.
- Pertahankan modular monolith dan arah dependensi berlapis sebagaimana dijelaskan dalam `docs/05-technical-architecture.md`. Logika domain harus tetap independen dari Android, UI, database, dan runtime model.
- AI verifier hanya mengevaluasi bacaan dan mengembalikan hasil terstruktur. AI verifier tidak boleh membuka aplikasi pilihan, mengatur overlay, menjalankan timer, atau mengubah progres terverifikasi produksi.
- Overlay pembatas aplikasi adalah **best-effort screen-level barrier**, bukan penghentian aplikasi oleh OS, bukan kunci yang tidak dapat dilewati, dan bukan jaminan pemblokiran mutlak.
- Jangan mengubah kebutuhan produk atau keputusan pemilik proyek secara diam-diam.

### 4. Perlakukan ADR sebagai usulan, bukan persetujuan

Empat ADR teknologi di atas berstatus **PROPOSED** sampai ada bukti validasi dan persetujuan pemilik proyek yang dicatat secara resmi.

- Jangan menganggap Jetpack Compose, Room/DataStore, Manual Constructor Injection, atau sherpa-onnx sudah disetujui untuk implementasi hanya karena direkomendasikan dalam ADR.
- Jangan memasang library, mengubah Gradle, membuat modul, atau mulai mengimplementasikan keputusan teknologi yang masih terbuka sebelum persetujuan saya.
- Bila pilihan teknologi lain diperlukan, lakukan riset dan ajukan ADR terlebih dahulu. Jelaskan trade-off, lisensi, versi, implikasi privasi/network, pengujian, serta biaya migrasi.

### 5. Tugas pertama: audit saja, jangan coding

Untuk tahap pertama sesi ini, **jangan mengubah file apa pun dan jangan mulai implementasi**.

Lakukan audit kondisi aktual repository dengan langkah berikut:

1. Laporkan branch yang diperiksa, SHA/commit terakhir yang terlihat, perbandingan branch Android dengan `main`, serta status PR terkait.
2. Periksa struktur file dan dokumentasi untuk mengidentifikasi pekerjaan yang sudah selesai, masih berupa rencana, atau belum dikerjakan.
3. Bandingkan status aktual dengan `AGENTS.md`, arsitektur, Decision Register, ADR, dan AI Handoff.
4. Identifikasi ketidaksesuaian dokumentasi, keputusan yang masih terbuka, risiko teknis, dependensi yang belum disetujui, dan potensi pelanggaran batas privasi.
5. Tentukan apakah branch Android sudah mengikuti perubahan terbaru `main`. Jangan melakukan merge, rebase, reset, force-push, atau sinkronisasi yang mengubah riwayat pada tahap audit ini.
6. Jangan mengklaim build, test, benchmark, validasi perangkat, review ahli, atau pemeriksaan lisensi berhasil kecuali Anda benar-benar menjalankannya dan memiliki buktinya.

### 6. Batas tindakan tanpa izin

Sebelum saya memberi arahan lanjutan:

- Jangan mengedit atau membuat file.
- Jangan melakukan commit atau push.
- Jangan membuat, menghapus, atau mengganti nama branch.
- Jangan membuka, menggabungkan, menutup, atau mengubah PR.
- Jangan mengubah status ADR atau Decision Register.
- Jangan menginstal dependency atau mengubah konfigurasi proyek.
- Jangan mengirim data pengguna atau data sensitif ke layanan eksternal.

### 7. Format laporan audit

Sampaikan hasil dalam bahasa Indonesia dengan struktur:

1. **Akses dan kondisi Git** — repository, branch aktif/target, SHA yang ditemukan, status branch, dan PR.
2. **Dokumen yang berhasil dibaca** — sebutkan yang gagal dibaca bila ada.
3. **Yang sudah selesai** — hanya berdasarkan bukti repository.
4. **Yang belum dikerjakan** — pisahkan rencana, prototipe, dan implementasi.
5. **Ketidaksesuaian dan risiko** — termasuk privasi, arsitektur, branch, ADR, dan pengujian.
6. **Urutan pekerjaan yang direkomendasikan** — langkah kecil dan prioritas berikutnya.
7. **Keputusan yang membutuhkan persetujuan saya** — jangan mengambil keputusan tersebut sendiri.

Akhiri dengan menunggu arahan saya. **Jangan lanjut coding sebelum saya menyetujuinya secara eksplisit.**

---

**Catatan:** Instruksi ini adalah prompt awal untuk sesi audit. Jika instruksi ini berbeda dengan aturan wajib di `AGENTS.md`, jangan diam-diam memilih salah satunya; jelaskan konflik tersebut kepada saya.
