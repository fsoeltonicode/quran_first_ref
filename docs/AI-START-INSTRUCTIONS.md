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

1. Akses repository melalui GitHub connector dan periksa kondisi remote secara langsung. GitHub adalah source of truth untuk pekerjaan rutin.
2. Gunakan `feat/android-focus-prototype` untuk pekerjaan Android pada sesi ini; gunakan `feat/ai-local-evaluation` hanya untuk pekerjaan evaluasi AI yang terpisah.
3. Periksa SHA/head `main` dan branch target, bandingkan ahead/behind, periksa PR terbuka, serta periksa workflow run GitHub Actions terbaru yang relevan.
4. Jangan bekerja langsung pada `main`. Jangan mencampur pekerjaan Android dengan evaluasi AI.
5. **Jangan mengandalkan local clone/worktree untuk coding, build Gradle, atau tes otomatis rutin.** Jangan meminta atau menjalankan `git status`, Gradle, atau ADB lokal sebagai pengganti pemeriksaan GitHub/CI. Jangan mengklaim working tree lokal bersih jika tidak benar-benar tersedia dan diperiksa.
6. Bila GitHub connector, izin branch, atau Actions runner tidak tersedia, berhenti pada batas tersebut dan laporkan kendalanya. Jangan diam-diam berpindah ke workflow lokal.
7. Jangan force-push, reset, menghapus, atau menimpa commit yang belum ditinjau. Sinkronisasi branch hanya boleh dilakukan dengan cara aman dan tanpa membuang pekerjaan yang ada.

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

### 4. Perlakukan ADR sebagai keputusan yang memiliki status

Periksa status aktual pada README, Decision Register, dan masing-masing ADR sebelum memilih teknologi. Status yang tercatat pada dokumen live lebih penting daripada salinan prompt lama.

Status yang terakhir didokumentasikan pada branch Android:
- ADR-0001 (Kotlin + Jetpack Compose + Material 3): **APPROVED FOR PROTOTYPE** saja; persetujuan produksi tetap memerlukan validasi.
- ADR-0002 (Room + DataStore): **PRODUCT-OWNER APPROVED IN PRINCIPLE** untuk arah penyimpanan, tetapi implementasi tetap menunggu migrasi, enkripsi, backup, penghapusan, dan validasi perangkat. ADR-0003 (manual constructor injection) dan ADR-0004 (runtime AI) tetap **PROPOSED**. ADR-0011 telah disetujui pemilik proyek untuk implementasi prototipe: SQLCipher + Android Keystore dan backup exclusion. Fondasi penyimpanan terenkripsi, repository Room, checkpoint controller/service, same-grant recovery dan boot receiver sudah ditambahkan pada branch Android. CI terbaru dan validasi fisik process-death/reboot/Force Stop/Task Manager masih harus dibuktikan; review privasi/keamanan independen dan produksi tetap terbuka.
- ADR-0005 (focus runtime/session lifecycle): disetujui untuk **device-feasibility prototype only**; bukan persetujuan Google Play atau produksi.
- ADR-0006 dan ADR-0007: persetujuan dibatasi pada prototipe pemilihan aplikasi Android sesuai ruang lingkup masing-masing.

Jangan menganggap persetujuan prototipe sebagai persetujuan produksi. Jangan memasang library, mengubah Gradle, membuat modul, atau mengimplementasikan pilihan teknologi yang masih terbuka tanpa persetujuan pemilik proyek. Bila status ADR berubah, baca keputusan terbaru langsung dari repository.

### 5. Ikuti alur kerja sesuai tugas yang diminta

Jangan menganggap setiap sesi hanya untuk audit. Kerjakan ruang lingkup yang diminta pengguna secara langsung, tanpa memperluas perubahan ke pekerjaan lain.

1. Mulai dengan membaca instruksi wajib dan memeriksa live state GitHub sebagaimana di atas.
2. Bila pengguna meminta **audit saja**, lakukan pembacaan dan pelaporan tanpa mengubah file, branch, PR, workflow, atau konfigurasi.
3. Bila pengguna secara eksplisit meminta perubahan kode atau dokumentasi, lakukan perubahan hanya pada branch fitur yang sesuai melalui GitHub. Buat perubahan kecil, terarah, dan traceable ke requirement/Decision Register.
4. Commit perubahan pada branch fitur. Jangan commit ke `main`; jangan merge PR tanpa instruksi eksplisit dari pemilik proyek.
5. Biarkan GitHub Actions menjalankan lint, unit test, build, dan APK assembly. Bukti build/test harus berasal dari workflow run yang cocok dengan commit tersebut. Jangan mengganti tes otomatis dengan Gradle/ADB lokal.
6. Compose instrumentation saat ini merupakan job GitHub-hosted emulator yang optional/manual. Jalankan melalui **Actions → Android CI → Run workflow** dengan `run_instrumented_ui=true` bila dibutuhkan; laporkan status sebenarnya. Jika runner tidak stabil atau tes tidak dijalankan, catat NOT RUN/BLOCKED, bukan PASS.
7. Unduh APK hanya dari artifact run yang berhasil. Cocokkan commit SHA, `build-info.txt`, versi/build, dan checksum SHA-256 sebelum membagikannya.
8. Validasi fisik pada perangkat/OEM adalah bukti terpisah. Pemilik proyek dapat menginstal APK hasil CI dan memberikan ringkasan non-identifying. Jangan unggah file diagnostic mentah, audio, transkrip, identitas aplikasi, atau data pengguna ke GitHub/CI.
9. Jika build atau job wajib gagal, jangan bagikan APK dari run itu sebagai kandidat tervalidasi. Periksa log Actions, perbaiki sumber di branch yang sama, commit, lalu verifikasi run baru.

### 6. Batas tindakan tanpa izin

- Permintaan pengguna yang eksplisit memberi izin untuk mengerjakan ruang lingkup yang disebutkan. Jangan meminta persetujuan ulang untuk langkah-langkah yang memang termasuk dalam permintaan tersebut.
- Jangan memperluas perubahan ke modul, branch, workflow, atau dokumen lain yang tidak terkait tanpa alasan dan persetujuan yang sesuai.
- Jangan bekerja langsung pada `main` atau merge PR tanpa instruksi eksplisit.
- Jangan mengubah status ADR/Decision Register, arsitektur, permission, dependency, atau alur data yang memerlukan keputusan pemilik proyek.
- Jangan membuat, membagikan, atau mengunggah secret, credential, rekaman pribadi, dataset privat, diagnostics, atau data pengguna.
- Bila ada blocker akses GitHub/Actions, atau perubahan yang diminta bertentangan dengan aturan arsitektur/privasi, berhenti pada bagian yang terdampak dan jelaskan blocker secara spesifik.

### 7. Format laporan pekerjaan

Sampaikan hasil dalam bahasa Indonesia dengan struktur yang sesuai tugas:

1. **GitHub dan branch** — repository, branch kerja, SHA/commit, perbandingan dengan `main`, dan PR yang relevan.
2. **Perubahan** — file yang dibuat/diubah dan ringkasan substansinya.
3. **CI dan pengujian** — link workflow run, status setiap job, tes yang benar-benar berjalan, serta tes yang NOT RUN/BLOCKED.
4. **Artefak APK** — nama artifact, commit yang dibangun, versi/build metadata, checksum, dan status unduhan bila tersedia.
5. **Validasi perangkat** — pisahkan hasil emulator GitHub-hosted dari observasi perangkat fisik/OEM.
6. **Risiko dan batasan** — isu arsitektur, privacy/network, ADR, kebijakan distribusi, dan validasi yang belum ada.
7. **Langkah berikutnya** — satu tindakan prioritas berikutnya; jangan merge atau mengubah ruang lingkup tanpa instruksi.

Jangan menyatakan tes berhasil tanpa bukti run yang sesuai. Bila tugas yang diminta sudah selesai, laporkan hasilnya dan jangan menunggu persetujuan tambahan untuk pekerjaan yang memang sudah diotorisasi.

---

**Catatan:** Instruksi ini adalah prompt awal untuk sesi audit. Jika instruksi ini berbeda dengan aturan wajib di `AGENTS.md`, jangan diam-diam memilih salah satunya; jelaskan konflik tersebut kepada saya.
