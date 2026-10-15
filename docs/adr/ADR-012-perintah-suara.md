# ADR-012: Perintah suara on-device dengan registry fungsi ala tool calling

**Status:** Proposed (belum diuji di perangkat fisik)
**Tanggal:** 2026-10-15
**Pemutus:** Derza Andreas (usulan: asisten kode)

## Context
Pengguna ingin bicara ke aplikasi ("catat pengeluaran 25 ribu untuk makan siang") dan melihat aplikasi menjalankan fungsi yang sesuai, mirip tool calling / MCP. Transkrip ucapan tentang uang adalah data sensitif, sedangkan ADR-001 menyatakan aplikasi offline-first tanpa backend dan ADR-008 membatasi AI pada tombol Tes API key di 1.0.0.

## Decision
1. **Suara menjadi teks di perangkat.** Hanya `SpeechRecognizer.createOnDeviceSpeechRecognizer` (API 31+) dengan `EXTRA_PREFER_OFFLINE` dan bahasa `id-ID`. Pengenal bawaan sistem tidak dipakai karena bisa mengirim audio ke server. Bila pengenal on-device atau paket bahasa tidak ada, tombol bicara dinonaktifkan dan pengguna tetap bisa mengetik perintah di kolom yang sama.
2. **Teks menjadi fungsi tanpa model bahasa.** `RuleBasedResolver` (lihat ADR-013) memberi skor tiap `RuleMatcher` terhadap teks dan memilih yang tertinggi. Pencocokan memakai aturan (kata kunci, pembaca nominal Bahasa Indonesia, nama dompet dan kategori milik pengguna), jadi tidak ada data yang keluar dari ponsel dan tidak memakai API key AI.
3. **Registry ala MCP.** Setiap fungsi punya `ToolSpec` (nama, deskripsi, parameter bertipe, `Risk`, contoh ucapan) dan didaftarkan di `DefaultTools.registry`. Menambah fungsi: lihat [08-asisten-ai.md](../architecture/08-asisten-ai.md) §4.
4. **Fungsi yang menulis data wajib dikonfirmasi.** `Assistant.interpret` tidak pernah menjalankan `ActionTool`; ia hanya mengembalikan `NeedsConfirmation` berisi ringkasan. Hanya `confirm` (dipanggil setelah pengguna menekan Simpan) yang menjalankannya, dengan data dibaca ulang. Fungsi baca-saja dijawab langsung.
5. **Fungsi awal:** `catat_transaksi` (menulis, pemasukan/pengeluaran), `lihat_ringkasan` (baca), `lihat_saldo` (baca). Transfer antar dompet belum ada lewat suara.
6. **Izin `RECORD_AUDIO`** diminta saat pertama kali tombol bicara ditekan, bukan saat aplikasi dibuka. Jika ditolak permanen, layar menjelaskan dan mengarahkan ke pengaturan aplikasi; mengetik perintah tetap berfungsi.

## Options Considered

### Opsi A: On-device + router aturan (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Privasi | Audio dan transkrip tidak keluar dari ponsel |
| Kompleksitas | Sedang; aturan bahasa perlu dirawat |
| Cakupan | Terbatas pada pola yang dikenal; ucapan bebas bisa gagal |
| Perangkat | Butuh Android 12+ dan paket bahasa Indonesia terpasang |

### Opsi B: Pengenal suara sistem (bisa cloud) + router aturan
**Pro:** jalan di Android 10–11 dan akurasi lebih baik. **Kontra:** audio bisa dikirim ke Google; tidak bisa dijamin dari kode aplikasi.

### Opsi C: LLM penyedia aktif (ADR-008) memilih fungsi lewat tool calling sungguhan
**Pro:** memahami ucapan bebas. **Kontra:** transkrip keuangan dikirim ke pihak ketiga setiap perintah, butuh API key dan jaringan, bertentangan dengan janji "data tidak keluar"; bisa menjadi opsi lanjutan dengan persetujuan eksplisit dan ADR baru.

## Trade-off Analysis
Privasi dan kesederhanaan dipilih di atas jangkauan perangkat dan fleksibilitas bahasa. `ToolSpec` sengaja dibuat berbentuk skema fungsi sehingga Opsi C nanti hanya menambah `IntentResolver` tanpa mengubah fungsi dan aturan konfirmasi (ADR-013).

## Consequences
- Mudah: menambah fungsi; menguji resolver dan alur konfirmasi tanpa Android (`domain/assistant`, tanpa mikrofon).
- Sulit: ucapan di luar pola gagal dengan pesan "belum dikenali"; kualitas pengenalan bergantung pada mesin on-device ponsel.
- Ponsel Android 10–11 atau tanpa paket bahasa hanya bisa mengetik perintah.
- Ditinjau ulang bila: pengguna meminta ucapan bebas (Opsi C) atau dukungan Android < 12.

## Action Items
1. [x] `domain/assistant` (registry, resolver, orkestrator, tiga fungsi) dan tesnya; strukturnya disempurnakan di ADR-013.
2. [x] `data/speech/AndroidSpeechToText` (on-device saja) dan layar `feature/voice`.
3. [ ] Uji di perangkat fisik: izin mikrofon, pengenalan id-ID on-device, paket bahasa belum terpasang, kualitas aturan pada ucapan nyata.
4. [ ] Pertimbangkan `checkRecognitionSupport` / `triggerModelDownload` (API 33+) untuk mengunduh paket bahasa dari dalam aplikasi.
