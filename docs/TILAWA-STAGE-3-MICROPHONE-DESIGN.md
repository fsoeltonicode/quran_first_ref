# Tahap 3 — Integrasi Mikrofon Android Lokal

**Status:** Implementasi tersedia; validasi dan penerimaan Tahap 3 masih berlangsung  
**Branch:** `feat/tilawa-mainline-adapter`  
**SDK:** `dev.tilawa:tilawa-android:3.1.0`  
**Privasi:** foreground-only, local processing, no audio persistence, no runtime network access.

## 1. Tujuan dan batas ruang lingkup

Menghubungkan input mikrofon Android ke adapter Tilawa melalui pipeline audio lokal yang terbatas, dapat dihentikan, dan dapat diuji. Tahap ini memvalidasi jalur mikrofon → PCM → adapter → sesi Tilawa; bukan klaim akurasi bacaan atau kesiapan produksi.

Termasuk:
- Runtime permission diminta hanya setelah pengguna menekan Mulai Tilawah.
- AudioRecord mono signed PCM16 pada 16.000 Hz.
- Konversi Float32 finite dalam rentang [-1, 1].
- Chunk lengkap 1.600 sampel / 100 ms, urut dan kontigu.
- Backpressure terbatas melalui sink sinkron tanpa antrean audio tambahan.
- Stop manual, penghentian saat Activity meninggalkan foreground, dan fail-closed saat error/interupsi.
- Status UI untuk izin, persiapan, mikrofon aktif, berhenti dan gagal.

Tetap dilarang:
- Menyimpan audio, membuat evidence recording, mengirim audio atau metadata ke jaringan.
- Telemetry, report creation/upload, Focus unlock, verified progress, qualification, pronunciation/tajwid, dan automatic end-of-ayah.
- Background recording atau foreground service.
- Menganggap event posisi SDK sebagai bukti bacaan benar.

## 2. Arsitektur yang diimplementasikan

```text
User taps Start
      |
Runtime RECORD_AUDIO permission
      |
LocalMicrophoneSource (AudioRecord)
      |
PCM16 mono / 16 kHz
      |
Pcm16ToFloatConverter + 1,600-sample chunker
      |
AudioChunkTimeline (sample-index clock)
      |
Synchronous bounded sink / backpressure
      |
RecitationSessionAdapter.pushAudio()
      |
Tilawa SDK session
```

- `LocalMicrophoneSource` memiliki AudioRecord, audio focus, recording-configuration callback dan route-change listener.
- `AudioCaptureCoordinator` memiliki worker capture tunggal dan mengoordinasikan stop, join serta exactly-once release.
- `RecitationSessionAdapter` tetap satu-satunya batas aplikasi ke SDK.
- Blocking audio read berjalan pada worker, bukan UI thread.
- Lifecycle callbacks hanya meminta stop; penghentian blocking dan join dilakukan di thread cleanup.
- Audio focus loss, input route change, capture silencing atau format input yang berubah menghentikan sesi. Tidak ada recovery diam-diam; pengguna harus memulai ulang.

## 3. Kontrak audio

- Input: mono, PCM signed 16-bit, 16 kHz.
- SDK ingress: Float32 mono 16 kHz, finite, rentang [-1.0, 1.0].
- Ukuran chunk: 1.600 sampel (100 ms).
- Timeline memakai indeks sampel kumulatif, bukan akumulasi durasi ms yang dibulatkan.
- Gap, overlap, overflow, read error, sink error dan discontinuity menyebabkan sesi berhenti.
- Chunk tidak lengkap tidak dikirim, tidak dipadding dan tidak dibuat-buat. Jumlah sampel tail yang tidak dikirim ditampilkan pada status stop normal; jika terjadi interupsi/error, jumlah tail ikut dicantumkan pada kegagalan.
- Tidak ada antrean tanpa batas: worker tidak membaca sumber berikutnya sebelum sink menyelesaikan chunk saat ini.

## 4. Permission dan lifecycle

1. Permission runtime hanya diminta setelah tindakan eksplisit pengguna.
2. Penolakan izin tidak membuat sesi atau AudioRecord. Penolakan permanen mengarahkan pengguna ke pengaturan aplikasi setelah tindakan Mulai berikutnya.
3. Setelah izin tersedia, runtime dan sesi Tilawa dibuat sebelum AudioRecord.
4. Jika inisialisasi gagal, resource yang sudah dibuat dibersihkan.
5. Tombol Berhenti tersedia selama capture berlangsung.
6. `onPause()`, `onStop()`, dan `onDestroy()` meminta penghentian; cleanup berlangsung pada thread non-UI.
7. Stop/dispose/release memiliki perlindungan idempotensi.
8. Audio focus loss, rute input berubah, format input berubah atau framework membisukan capture menyebabkan sesi dihentikan dan pengguna diminta memulai ulang.
9. Tidak ada rekaman di background dan tidak ada foreground service.

## 5. Privasi dan keamanan

- Tidak ada file audio, cache rekaman, log sampel, dump PCM atau analytics.
- SDK dibuat dengan `telemetry = false` dan `recordEvidence = false`.
- SDK report APIs tidak diekspos melalui adapter.
- Merged manifest harus tetap tanpa `INTERNET`; CI memeriksa packaged debug APK.
- `RECORD_AUDIO` boleh tercantum pada manifest, tetapi runtime grant hanya diminta setelah tap Mulai.
- Log/status hanya boleh memuat kode dan alasan teknis non-audio; jangan log sampel, teks bacaan, identitas pengguna atau lokasi ayat.
- Jangan menyatakan no-egress hanya dari source manifest; periksa merged manifest dan APK final.

## 6. Bukti pengujian dan batasannya

### Unit-tested
- Konversi PCM16 signed termasuk minimum, maksimum, nol, nilai negatif/positif, offset dan panjang.
- Pembacaan parsial digabung menjadi chunk lengkap; tail tidak dikirim.
- Coordinator meneruskan chunk lengkap, menghentikan pipeline pada sink failure dan release idempotent.
- Audio timeline, PCM contract dan Position timing tests Tahap 2.

### Emulator-tested
- CI #743 lulus pada commit sebelumnya `4c184a9`, termasuk build, JVM tests, debug APK permission assertion dan instrumentation SDK dengan synthetic audio.
- Synthetic audio tidak menguji microphone permission prompt atau AudioRecord.
- CI #750 (push) dan #751 (PR) memvalidasi commit kode `7d9a8bd`; keduanya masih berjalan pada saat dokumentasi terakhir diperbarui.

### Physical-device-tested
- **Belum dilakukan.** Emulator bukan bukti kompatibilitas mikrofon perangkat fisik.
- Wajib dua perangkat fisik (versi Android lebih lama yang didukung dan versi lebih baru), kondisi ruangan tenang/biasa, sesi berkelanjutan, panggilan masuk, background, layar mati, headset/Bluetooth, stop manual, dan pengukuran stabilitas/resource.

### Belum diuji / blocker
- Dedicated Activity instrumentation untuk grant/deny/permanent-deny belum ada.
- Dedicated microphone instrumentation untuk start/read/stop/release dan interupsi belum ada.
- Audio focus, route callback dan capture-silencing callback perlu verifikasi runtime.
- CPU, memori, thermal, baterai dan sesi panjang di perangkat fisik belum diukur.
- Release APK/merged release manifest belum diperiksa.

## 7. Kriteria penerimaan

Tahap 3 hanya dapat dinyatakan selesai jika:
1. Audit lifecycle dan race condition ditutup dengan bukti.
2. Seluruh unit tests lulus pada head commit.
3. Instrumentation permission dan microphone lifecycle lulus.
4. Merged manifest/APK final tidak memiliki INTERNET; RECORD_AUDIO hanya diminta melalui tindakan eksplisit.
5. Tidak ada audio persistence, telemetry, upload atau network egress.
6. Stop manual, background, interupsi, route change dan error menghentikan capture secara aman.
7. Pengujian fisik pada dua perangkat dan seluruh matriks kondisi selesai serta terdokumentasi.

Jika salah satu kriteria belum terpenuhi, status tetap **TAHAP 3 BELUM SELESAI**. Build sukses saja tidak cukup.

## 8. Pekerjaan tersisa

- Verifikasi CI #745 untuk commit yang tepat dan perbaiki kegagalan bila ada.
- Tambahkan dedicated instrumentation untuk permission flow dan AudioRecord lifecycle/interruption.
- Periksa merged manifest dan APK final pada commit terbaru.
- Selesaikan pengujian dua perangkat fisik dan dokumentasikan hasil aktual.
- Perbarui status implementasi berdasarkan bukti; jangan membuat klaim recognition accuracy dari synthetic input.
