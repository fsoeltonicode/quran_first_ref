# Tahap 3 — Rancangan Integrasi Mikrofon Lokal

**Status:** Proposal desain — belum diimplementasikan  
**Branch sasaran:** `feat/tilawa-mainline-adapter`  
**Baseline:** Tahap 2 CI hijau pada commit `d77f346cbbe7dc9d554bd7bf751833946cf02a3b`  
**SDK:** `dev.tilawa:tilawa-android:3.1.0`

## 1. Tujuan

Menghubungkan input mikrofon Android ke adapter Tilawa melalui pipeline audio lokal yang terbatas, dapat dihentikan, dan dapat diuji. Tahap ini menguji jalur **mikrofon → PCM → adapter → sesi Tilawa**, bukan menjanjikan akurasi pengenalan bacaan atau kesiapan produksi.

## 2. Batas ruang lingkup

### Termasuk dalam Tahap 3

- Meminta izin `RECORD_AUDIO` hanya setelah pengguna menekan tombol mulai.
- Membuka `AudioRecord` dengan konfigurasi mono PCM 16-bit, 16.000 Hz.
- Mengubah PCM16 menjadi Float32 ternormalisasi pada rentang [-1, 1].
- Membentuk chunk tetap 100 ms (1.600 sampel pada 16 kHz), dengan penanganan pembacaan parsial.
- Mengirim chunk secara berurutan melalui `RecitationSessionAdapter.pushAudio`.
- Menghentikan dan melepaskan mikrofon secara deterministik saat pengguna berhenti, sesi berakhir, layar meninggalkan foreground, atau terjadi error.
- Status UI yang jelas: menunggu izin, siap, merekam, berhenti, dan gagal.
- Unit test untuk konversi PCM, chunking, backpressure, dan state lifecycle; instrumentation test untuk permission dan pengelolaan resource.

### Tidak termasuk / tetap dilarang

- Tidak menyimpan audio mentah, rekaman, atau file sementara.
- Tidak mengirim audio, event, atau metadata ke jaringan.
- Tidak menambah telemetry, evidence recording, laporan, atau upload.
- Tidak mengaktifkan Focus, verified progress, penilaian kelulusan, pronunciation, atau tajwid.
- Tidak membuat automatic end-of-ayah atau menganggap event posisi sebagai bukti bacaan benar.
- Tidak merekam di background atau ketika aplikasi tidak aktif.
- Tidak mengklaim akurasi pengenalan bacaan dari tes sintetis atau sekadar berhasil membuka mikrofon.

## 3. Arsitektur yang diusulkan

```text
User taps Start
      |
Runtime RECORD_AUDIO permission
      |
LocalMicrophoneSource (AudioRecord)
      |
PCM16 mono / 16 kHz
      |
Pcm16ToFloatConverter
      |
AudioChunker (1,600 samples / 100 ms)
      |
Bounded channel (preserve order; no unbounded queue)
      |
PcmAudioContract + AudioChunkTimeline
      |
RecitationSessionAdapter.pushAudio()
      |
Tilawa SDK session
      |
App-owned events (informational only)
```

Komponen yang disarankan:

- **LocalMicrophoneSource:** satu pemilik tunggal `AudioRecord`; bertanggung jawab atas start, read, stop, dan release.
- **Pcm16ToFloatConverter:** konversi signed PCM16 little-endian ke Float32 dengan normalisasi yang konsisten; tidak melakukan AGC atau noise suppression pada tahap pertama.
- **AudioChunker:** menggabungkan pembacaan parsial menjadi chunk 1.600 sampel; chunk terakhir yang tidak lengkap tidak dikirim sebagai chunk valid.
- **AudioCaptureCoordinator:** mengatur permission, sesi Tilawa, aliran chunk, cancellation, error, dan stop.
- **RecitationSessionAdapter:** tetap menjadi satu-satunya batas aplikasi ke SDK; jangan bocorkan tipe SDK ke UI.

Gunakan satu coroutine/dispatcher khusus untuk operasi blocking audio. Gunakan channel berkapasitas terbatas. Jika konsumen tertinggal, jangan menimbun audio tanpa batas atau mengirim ulang chunk lama; hentikan sesi dengan status error yang dapat dipahami dan catat hanya kode error non-audio.

## 4. Kontrak audio

- Input perangkat: mono, PCM signed 16-bit, 16 kHz.
- Format ingress SDK: Float32 mono, 16 kHz, finite, rentang inklusif [-1.0, 1.0].
- Target chunk: 1.600 sampel (100 ms).
- Timeline memakai indeks sampel kumulatif, bukan penjumlahan durasi milidetik yang dibulatkan per chunk.
- Chunk harus berurutan dan kontigu. Gap, overlap, overflow, read error, atau kehilangan sampel yang tidak dapat dipulihkan menyebabkan sesi dihentikan; jangan menyamarkan diskontinuitas.
- Jangan melakukan resampling diam-diam. Jika perangkat tidak dapat menyediakan konfigurasi yang disepakati, tampilkan kegagalan yang jelas.

## 5. Permission dan lifecycle

1. Permission diminta hanya setelah tindakan eksplisit pengguna.
2. Jika ditolak, jangan membuat sesi mikrofon; jelaskan bahwa fitur membutuhkan izin untuk berjalan.
3. Jika ditolak permanen, arahkan pengguna ke pengaturan aplikasi tanpa mengulang dialog terus-menerus.
4. Setelah izin diberikan, buat sesi Tilawa dan sumber mikrofon; jika salah satu gagal, bersihkan resource yang sudah dibuat.
5. Saat stop, hentikan pembacaan lebih dahulu, batalkan producer/consumer secara terkoordinasi, panggil finish bila sesi masih valid, lalu release AudioRecord.
6. Saat aplikasi masuk background atau layar recitation meninggalkan foreground, hentikan capture. Tidak ada foreground service pada tahap ini.
7. Tangani audio focus/interruption, device disconnect, perubahan route, dan error read sebagai kondisi penghentian yang eksplisit.
8. Semua jalur keluar harus idempotent: stop, cancel, dispose, dan release tidak boleh meninggalkan mikrofon aktif.

## 6. Privasi dan keamanan

- Manifest boleh menambahkan `RECORD_AUDIO` hanya pada implementasi Tahap 3 setelah rancangan ini disetujui.
- Tetap hapus `INTERNET` dari merged APK.
- Tidak ada file audio, cache rekaman, log sampel, dump PCM, atau analytics.
- Log hanya kode status/error teknis yang tidak mengandung audio, teks bacaan, lokasi ayat, atau identitas pengguna.
- Indikator UI harus selalu terlihat ketika mikrofon aktif; tombol stop harus tersedia.
- Permission mikrofon tidak boleh diminta saat startup aplikasi.
- Tidak ada klaim “offline terjamin” hanya berdasarkan tidak adanya permission INTERNET; validasi konfigurasi SDK dan dependency tetap diperlukan.

## 7. Rencana pengujian

### Unit test

- PCM16 minimum, maksimum, nol, nilai positif/negatif, dan konversi endian.
- Konversi menghasilkan nilai finite dan berada pada [-1, 1].
- Pembacaan parsial digabung menjadi chunk tepat 1.600 sampel.
- Chunk terakhir tidak lengkap ditangani sesuai kebijakan (tidak dikirim).
- Backpressure tidak menghasilkan antrean tak terbatas.
- Gap/overlap/overflow dan read error menghentikan pipeline.
- Start/stop/cancel/release berulang tetap idempotent.
- Error pada pembukaan sumber atau pembuatan sesi membersihkan resource pasangannya.

### Instrumentation test

- Permission belum diberikan: tidak ada AudioRecord yang berjalan.
- Permission ditolak: sesi capture tidak dimulai.
- Permission diberikan: source dapat start dan stop, lalu resource dilepas.
- Stop, cancellation, background, dan error memastikan capture berhenti.
- Manifest final memiliki RECORD_AUDIO dan tetap tidak memiliki INTERNET.
- Tidak ada file rekaman yang dibuat oleh pipeline.

### Uji perangkat fisik — wajib sebelum klaim perangkat nyata

- Minimal satu perangkat Android fisik pada API minimum yang didukung dan satu perangkat Android versi lebih baru.
- Uji ruangan tenang dan kondisi lingkungan biasa.
- Uji panggilan/interupsi, layar mati, perpindahan aplikasi, headset/Bluetooth route change, dan low-memory.
- Verifikasi konsumsi CPU/memori, suhu, stabilitas sesi, dan keterlambatan pipeline.
- Catat model perangkat, versi OS, hasil, dan error code; jangan menyimpan audio pengguna.

Emulator CI tidak dianggap sebagai bukti mikrofon fisik bekerja.

## 8. Gerbang penerimaan Tahap 3

Tahap 3 hanya dapat diterima jika seluruh syarat berikut terpenuhi:

1. Unit test konversi/chunking/lifecycle lulus.
2. Instrumentation permission/resource lifecycle lulus.
3. APK final tidak memiliki permission INTERNET dan hanya meminta RECORD_AUDIO pada alur yang dirancang.
4. Tidak ada file audio atau jalur jaringan/telemetry yang diperkenalkan.
5. Penghentian capture terbukti pada stop, cancel, background, dan error.
6. Uji perangkat fisik selesai dan hasilnya terdokumentasi.
7. Tidak ada integrasi Focus, verified progress, penilaian, pronunciation, tajwid, atau automatic end-of-ayah.

Kegagalan satu gerbang berarti Tahap 3 belum diterima; jangan lanjut ke fitur penilaian atau pengalaman belajar berbasis hasil pengenalan.

## 9. Risiko dan keputusan yang perlu dikunci sebelum coding

| Topik | Rekomendasi awal |
|---|---|
| Strategi sample rate | Wajib native 16 kHz; tidak melakukan resampling pada increment pertama |
| Ukuran chunk | 100 ms / 1.600 sampel |
| Buffer penuh | Fail closed dan hentikan sesi, jangan drop diam-diam |
| Lifecycle | Foreground-only, tanpa foreground service |
| Interupsi audio | Stop dan minta pengguna memulai ulang secara eksplisit |
| Audio terakhir tidak lengkap | Jangan kirim sebagai chunk penuh; tutup sesi secara aman |
| UI hasil Tilawa | Informasional saja; tidak menjadi status kelulusan/progress |

## 10. Urutan implementasi setelah persetujuan

1. Tambahkan desain interface dan fake audio source tanpa permission.
2. Implementasikan converter dan chunker dengan unit test.
3. Implementasikan coordinator dan bounded channel dengan fake source.
4. Tambahkan AudioRecord dan permission runtime.
5. Integrasikan ke sesi Tilawa tanpa mengubah batas adapter.
6. Tambahkan instrumentation test dan pemeriksaan manifest.
7. Jalankan CI; lanjutkan ke uji perangkat fisik.
8. Perbarui status implementasi dan matriks kapabilitas berdasarkan bukti yang benar-benar diperoleh.

**Keputusan yang diminta:** persetujuan atas ruang lingkup Tahap 3 sebagai integrasi mikrofon lokal foreground-only dengan penghentian manual, tanpa penyimpanan audio dan tanpa fitur penilaian. Dokumen ini belum mengubah kode aplikasi atau meminta permission mikrofon.
