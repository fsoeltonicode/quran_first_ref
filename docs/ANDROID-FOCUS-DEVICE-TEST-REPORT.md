# Android Focus — Panduan Uji Perangkat & Catatan Penutupan Prototype

> **Build final prototype:** Debug APK v0.3.2 (versionCode 14)
>
> **Branch:** `feat/android-focus-prototype`
>
> **Commit:** `4949cc483cacf29fbe7bb1d8db850def10663ba8`
>
> **GitHub Actions:** [Run #412 — success](https://github.com/fsoeltonicode/quran_first/actions/runs/52941213602)
>
> **Artifact:** [quran-first-debug-412](https://github.com/fsoeltonicode/quran_first/actions/runs/52941213602/artifacts/18319014254)
>
> **Artifact ZIP SHA-256:** `ed16f3a7c0dcb35153987db6fd434a3bf827c12ed662b8fff7c5b1b5f9b40016`

## 1. Status dan ruang lingkup

Versi 0.3.2 ditetapkan sebagai versi final untuk **prototype Android Focus**. Penetapan ini menutup iterasi prototype pada branch ini; bukan persetujuan rilis Google Play atau klaim bahwa Focus merupakan penguncian OS.

Product owner melaporkan telah menguji sendiri skenario Focus yang relevan pada Samsung Galaxy A52 dan menyatakan seluruhnya berjalan sesuai harapan, termasuk penggunaan Instagram dan TikTok sebagai target, pemulihan sesi, serta pemulihan setelah reboot. Catatan ini merekam hasil uji manual yang dilaporkan oleh tester; tidak semua skenario recovery memiliki ekspor JSON terpisah sebagai bukti mesin.

## 2. Identitas build

| Properti | Nilai |
|---|---|
| Version name / code | `0.3.2` / `14` |
| Build type | `debug` |
| Git commit | `4949cc483cacf29fbe7bb1d8db850def10663ba8` |
| GitHub Actions run | `52941213602` (#412) |
| Artifact | `quran-first-debug-412` |
| Target SDK | `36` |
| Minimum SDK | `26` |

CI #412 berhasil untuk architecture/privacy quality gates, lint, unit tests, pembuatan debug APK, checksum/metadata, dan upload artifact. Optional Compose instrumentation pada emulator berstatus skipped. Hasil CI bukan pengganti pengujian perangkat fisik.

## 3. Ringkasan pengujian perangkat

Perangkat pada laporan JSON yang diterima:
- Samsung SM-A525F / Galaxy A52
- Android 14 (API 34)
- Security patch 2025-04-01
- Usage Access dan Display over other apps: GRANTED
- Dua aplikasi target dipilih; identitas aplikasi tidak dimasukkan ke laporan.

Pengamatan manual yang dilaporkan tester:
- Overlay muncul pada Instagram dan TikTok ketika Focus aktif.
- Overlay hilang ketika pengguna meninggalkan aplikasi target.
- Pengujian recovery sesi dan recovery setelah reboot dinyatakan berhasil oleh tester.
- Penghentian sesi normal menghapus checkpoint aktif dan menutup overlay.

Laporan JSON `quran-first-device-test-report.json` mencatat lima rangkaian status overlay ATTACHED / DRAW_CONFIRMED / NOT_ATTACHED dan penghentian sesi normal yang dikonfirmasi. Namun, field `foregroundProbeOutcome` dan `pickerOutcome` di JSON masih `NOT_TESTED`; event log tidak mengidentifikasi aplikasi target demi privasi. Karena itu, laporan tersebut mendukung observasi runtime, tetapi tidak secara mandiri membuktikan identitas Instagram/TikTok atau hasil recovery. Hasil recovery di atas merupakan konfirmasi manual tester, bukan hasil yang dapat disimpulkan dari file JSON tersebut.

## 4. Batasan dan interpretasi

- Focus overlay adalah penghalang tingkat layar yang best-effort, bukan penguncian OS yang tidak dapat dilewati.
- Android Home, Back, Overview, system UI, pencabutan izin, Force Stop, uninstall, dan kebijakan OEM tetap berada di bawah kendali sistem/pengguna.
- `DRAW_CONFIRMED` adalah sinyal aplikasi bahwa callback gambar/frame telah terjadi; bukan bukti independen bahwa compositor Android menampilkan setiap piksel.
- Pemulihan proses dan boot dapat dipengaruhi versi Android, pembatasan baterai, dan kebijakan OEM.
- Pengujian pada satu model perangkat tidak membuktikan kompatibilitas semua perangkat Android.
- Google Play policy/distribution review tetap terpisah dan belum dinyatakan lulus oleh laporan ini.
- Prototype tidak melakukan telemetry, analytics, atau upload diagnostik. Laporan JSON diekspor secara eksplisit oleh pengguna.

## 5. Panduan ekspor laporan

1. Buka Quran First → **Laporan Pengujian Perangkat**.
2. Tekan **Perbarui laporan**.
3. Periksa ringkasan event dan jumlah event yang tersimpan.
4. Tekan **Ekspor laporan JSON lengkap**.
5. Tinjau isi laporan sebelum membagikannya. Jangan memasukkan laporan perangkat mentah ke repository atau CI.

## 6. Riwayat penutupan

- Build #412 pada commit `4949cc4` berhasil.
- Product owner menetapkan v0.3.2 (versionCode 14) sebagai versi final prototype Android Focus dan menyatakan pengujian manual perangkat telah memuaskan.
- Pekerjaan lanjutan pada branch ini, jika diperlukan, harus berupa perbaikan terarah/bugfix baru; tidak mengubah penetapan versi final ini tanpa keputusan product owner.
- Branch `feat/android-focus-prototype` tetap terpisah. Tidak ada merge ke `main` sebagai bagian dari penutupan ini.

---

Dokumen ini berlaku untuk build v0.3.2 / versionCode 14 pada commit yang dicantumkan di atas.