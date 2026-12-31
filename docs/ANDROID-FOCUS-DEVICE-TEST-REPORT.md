# Android Focus — Panduan Uji Perangkat & Laporan Otomatis

> **Build yang diuji:** Debug APK v0.3.1 (versionCode 13)
>
> **Branch:** `feat/android-focus-prototype`
>
> **Commit APK:** `49d5a5eed0a9dee67e2b3e9306cf530bd882ea45`

## 1. Unduh APK

APK berasal dari GitHub Actions run yang berhasil:

- **[Unduh artifact APK (quran-first-debug-330)](https://github.com/fsoeltonicode/quran_first/actions/runs/52829843729/artifacts/18274092284)**
- [Lihat hasil GitHub Actions #330](https://github.com/fsoeltonicode/quran_first/actions/runs/52829843729)
- Nama artifact: `quran-first-debug-330`
- Berlaku sampai: **13 Januari 2027** (artifact GitHub akan kedaluwarsa setelah tanggal ini).

Setelah mengunduh ZIP, ekstrak lalu pasang file `quran-first-debug.apk`.

**Identitas build untuk dicocokkan di aplikasi/laporan:**

| Properti | Nilai |
|---|---|
| Version name / code | `0.3.1` / `13` |
| Build type | `debug` |
| Git commit | `49d5a5eed0a9dee67e2b3e9306cf530bd882ea45` |
| GitHub Actions run | `52829843729` (#330) |
| APK SHA-256 | `7e75a9f5ce36131d246115d30f90be8d87d4f259bfea4e9d54d6c328480f5176` |
| Target / compile SDK | `36` / `36` |

## 2. Tujuan pengujian

Pengujian ini memeriksa prototipe Android Focus pada perangkat nyata, terutama pencatatan aktivitas otomatis, Focus normal, pemulihan proses pada boot yang sama, pemulihan setelah reboot, serta perilaku fail-closed setelah Force Stop atau Task Manager Stop.

**Pengguna tidak perlu mengisi formulir hasil pengujian.** Aplikasi membuat jurnal peristiwa secara otomatis. Pengguna hanya menjalankan skenario, lalu mengekspor laporan JSON dari aplikasi.

## 3. Persiapan perangkat

1. Instal APK hasil unduhan. Jika Android meminta izin instalasi dari sumber tersebut, izinkan sementara sesuai pengaturan perangkat.
2. Buka Quran First, lalu masuk ke **Laporan Pengujian Perangkat**.
3. Tekan **Perbarui laporan**.
4. Pastikan informasi versi/commit sesuai bagian 1 dan status penyimpanan jurnal menunjukkan tersedia.
5. Berikan izin yang diminta prototipe saat menjalankan Focus: Usage Access, tampil di atas aplikasi lain/overlay, dan notifikasi bila diminta Android.
6. Pilih satu aplikasi uji yang aman dan tidak berisi pekerjaan penting, misalnya Calculator.

Jangan uninstall aplikasi atau menghapus data aplikasi selama rangkaian pengujian. Jurnal disimpan di penyimpanan privat aplikasi dan akan hilang jika data aplikasi dihapus.

## 4. Skenario uji

Lakukan berurutan. Ekspor laporan setelah setiap kelompok skenario agar bukti tiap tahap tidak tercampur.

### A — Instalasi, pembukaan aplikasi, dan jurnal

1. Buka Quran First setelah instalasi.
2. Masuk ke **Laporan Pengujian Perangkat** dan tekan **Perbarui laporan**.
3. Pastikan metadata perangkat, versi aplikasi, commit, dan status jurnal tampil.
4. Periksa apakah event awal aplikasi muncul pada timeline.

**Bukti yang diharapkan:** event `APP_PROCESS_STARTED` dan status jurnal tersedia. Event tertentu dapat berbeda menurut versi Android.

### B — Focus normal

1. Kembali ke halaman utama.
2. Pilih Calculator sebagai aplikasi uji.
3. Mulai sesi Focus singkat.
4. Buka Calculator dan amati perilaku Focus/overlay.
5. Kembali ke Quran First.
6. Hentikan sesi melalui kontrol normal di aplikasi.
7. Buka kembali laporan dan tekan **Perbarui laporan**.

**Periksa:** event service dibuat, permintaan/mulai sesi, timer, perubahan overlay/foreground yang teramati, dan permintaan/konfirmasi berhenti. Pastikan sesi tidak terus berjalan setelah dihentikan secara normal.

### C — Pemulihan proses pada boot yang sama (bukan Force Stop)

Skenario ini berbeda dari Force Stop. Tujuannya memeriksa checkpoint ketika proses aplikasi berakhir tetapi Android tidak menandainya sebagai penghentian eksplisit oleh pengguna.

1. Mulai sesi Focus baru dan pastikan sesi benar-benar aktif.
2. Hentikan proses aplikasi melalui mekanisme pengujian proses sistem yang tidak menggunakan tombol **Force stop**. Jika tidak memiliki cara yang aman untuk melakukannya, lewati tahap ini dan jangan menggantinya dengan Force Stop.
3. Buka Quran First kembali bila diperlukan.
4. Perbarui laporan dan ekspor JSON.

**Periksa:** apakah checkpoint dibaca dan sesi yang sama dipulihkan dengan deadline asli, atau pemulihan ditolak secara aman. Jangan menyimpulkan pemulihan berhasil hanya dari aplikasi yang bisa dibuka kembali.

### D — Pemulihan setelah reboot normal

1. Mulai sesi Focus baru dan pastikan masih aktif.
2. Lakukan reboot perangkat secara normal (menu daya Android).
3. Setelah perangkat menyala dan selesai dibuka kuncinya, tunggu sebentar agar broadcast dan layanan sistem yang diizinkan Android berjalan.
4. Buka Quran First secara manual bila aplikasi tidak terbuka sendiri.
5. Buka laporan, perbarui, lalu ekspor JSON.

**Periksa:** event `BOOT_COMPLETED`, keputusan pemulihan boot, hasil pembacaan checkpoint, serta apakah grant yang sama dipulihkan atau dinyatakan kedaluwarsa/ditolak. Deadline wall-clock asli harus tetap menjadi acuan; sesi yang sudah kedaluwarsa tidak boleh hidup kembali.

### E — Force Stop dan Task Manager Stop (uji terpisah)

1. Mulai sesi Focus baru dan pastikan aktif.
2. Lakukan **Force stop** dari Android Settings, bukan dari tombol Stop normal di aplikasi.
3. Buka Quran First secara manual.
4. Pastikan Focus lama **tidak** otomatis berjalan kembali. Mulai sesi baru hanya melalui tindakan eksplisit pengguna.
5. Ekspor laporan.
6. Jika perangkat menyediakan **Task Manager Stop**, ulangi sebagai skenario terpisah dan ekspor laporan lagi.

**Ekspektasi:** penghentian eksplisit oleh pengguna tidak boleh dilewati atau diakali. Sistem harus meminta pengguna memulai Focus baru secara sadar. Tidak semua perangkat menyediakan event diagnostik yang sama untuk skenario ini.

## 5. Cara membuat dan mengirim laporan

1. Buka Quran First → **Laporan Pengujian Perangkat**.
2. Tekan **Perbarui laporan**.
3. Periksa ringkasan event tersimpan dan event yang sudah tergeser dari batas jurnal.
4. Tekan **Ekspor laporan JSON lengkap**.
5. Pilih lokasi penyimpanan melalui pemilih file Android dan simpan file JSON.
6. Unggah file JSON ke percakapan ini agar urutan event dan hasil tiap skenario dapat dianalisis.

Ekspor satu file setelah tahap B, lalu ekspor lagi setelah setiap skenario C, D, dan E. Jika memungkinkan, gunakan nama file yang membedakan tahap, misalnya `focus-test-B-normal.json` dan `focus-test-D-reboot.json`.

## 6. Cara membaca hasil

- `NOT_RUN` / `NOT_OBSERVED`: belum ada bukti yang tercatat untuk skenario tersebut; bukan berarti lulus.
- `OBSERVED`: event tercatat; bukan otomatis berarti skenario lulus.
- `RESTORED`, `EXPIRED`, atau `NOT_RESUMED`: hasil pemulihan yang dilaporkan aplikasi; cocokkan dengan urutan event dan ekspektasi skenario.
- Event yang tidak tercatat tidak selalu membuktikan tindakan tidak terjadi. Android/OEM dapat tidak mengirim callback tertentu.
- `onDestroy` bukan bukti bahwa proses mati secara normal atau bahwa semua jenis process death teramati.
- Tidak adanya `BOOT_COMPLETED` di jurnal bukan bukti pasti bahwa perangkat tidak reboot.
- Kategori `ApplicationExitInfo` adalah informasi yang disediakan Android, bukan identifikasi pasti tindakan pengguna.

Jurnal dibatasi hingga **300 event terbaru**. Event yang lebih lama dapat tergeser; jumlahnya ditampilkan pada layar laporan.

## 7. Privasi dan batasan

- Jurnal disimpan lokal di direktori privat aplikasi.
- Tidak ada telemetry, analytics, upload server, cloud sync, atau remote crash reporting.
- Laporan tidak menyimpan nama paket aplikasi yang dipilih/berada di foreground, riwayat penggunaan aplikasi, audio, transkrip, atau identitas serial perangkat.
- Data perangkat yang dicantumkan terbatas pada metadata diagnostik seperti pabrikan/model, versi Android/API, security patch, serta versi/build aplikasi.
- Focus overlay adalah penghalang tingkat layar yang best-effort, bukan penguncian OS yang tidak dapat dilewati.
- Force Stop, Task Manager Stop, pencabutan izin, dan kontrol sistem/OEM tidak dapat dan tidak boleh dilewati.
- Hasil CI (build, lint, unit test) berbeda dari bukti pengujian emulator dan bukti perangkat fisik.
- Laporan ini merupakan bukti diagnostik prototipe, bukan sertifikasi keamanan atau persetujuan produksi.

## 8. Status validasi build

GitHub Actions run #330 pada commit `49d5a5eed0a9dee67e2b3e9306cf530bd882ea45` selesai dengan **success** untuk job build, lint, dan unit test. Job Compose instrumentation pada run push ini **skipped**, sehingga belum menjadi bukti uji UI emulator. Pengujian perangkat fisik tetap harus dilakukan dan dibuktikan dengan JSON hasil dari perangkat.

---

Dokumen ini berlaku untuk APK dan commit yang dicantumkan di bagian 1. Jika APK diperbarui, periksa kembali commit, nomor run, checksum, dan masa berlaku artifact sebelum menggunakannya.
