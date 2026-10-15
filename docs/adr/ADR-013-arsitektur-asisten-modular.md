# ADR-013: Arsitektur asisten modular (kemampuan, pemahaman, pengaman dipisah)

**Status:** Proposed
**Tanggal:** 2026-10-15
**Pemutus:** Derza Andreas (usulan: asisten kode)

## Context
ADR-012 memasang perintah suara pertama. Pemilik berencana menjadikan aplikasi ini asisten pribadi yang jauh lebih besar. Versi pertama menaruh pengenalan kalimat di dalam setiap tool dan keselamatan (`writes`) sebagai satu boolean, sehingga: tool tidak bisa dipakai oleh resolver berbasis LLM tanpa menyalin logika, ada satu jalan memakai fungsi menulis lewat kode yang lupa konfirmasi, privasi hanya janji di dokumen, dan modul data selain keuangan tidak punya tempat.

## Decision
1. **Pisahkan tiga hal**: *kemampuan* (`Tool`), *pemahaman* (`IntentResolver`), dan *pengaman* (`Assistant` + `ToolCallValidator` + `ConfirmationPolicy`). Tool hanya tahu apa yang dikerjakan; cara mengenalinya dari kalimat ada di resolver.
2. **Dua jenis tool di tingkat tipe**: `QueryTool` (baca) dan `ActionTool` (`prepare` lalu `commit`). `commit` hanya dapat dicapai lewat `Assistant.confirm`, dan `NeedsConfirmation` hanya dapat dibuat oleh `Assistant`.
3. **`Risk` {READ, WRITE, DESTRUCTIVE}** menggantikan boolean. Registry memaksa jenis tool cocok dengan `Risk`; `DESTRUCTIVE` selalu konfirmasi `STRICT`; kebijakan hanya bisa memperketat.
4. **`ResolverChain` dengan `DataBoundary`** {ON_DEVICE, REMOTE}: resolver lokal dicoba dulu; resolver jarak jauh tidak pernah dipanggil tanpa izin eksplisit. Privasi (ADR-012) menjadi sifat yang diuji, bukan janji.
5. **Validasi skema terpusat**: keluaran resolver apa pun dicek terhadap `ToolSpec` sebelum tool disentuh.
6. **`AssistantContext` modular** (`FinanceSnapshot` sekarang, potongan lain nanti) dan **`AssistantObserver`** untuk audit tanpa isi ucapan.
7. **Paket**: `domain/assistant` (kontrak, orkestrator, `tools/`, `understanding/`), `domain/speech` (port suara), `data/speech` (Android), `feature/voice` (UI). Menggantikan `domain/voice` dari versi pertama.
8. **Tes kontrak** atas seluruh registry (contoh menuju tool-nya sendiri, dokumentasi lengkap, konfirmasi, cakupan aturan) supaya penambahan tool otomatis diperiksa.

## Options Considered

### Opsi A: Pisahkan modul seperti di atas (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Perluasan | Resolver LLM, bahasa lain, modul data baru tanpa menyentuh tool |
| Keamanan | Invarian dijaga tipe dan tes |
| Biaya | Lebih banyak berkas dan konsep untuk tiga tool yang ada |

### Opsi B: Tetap seperti versi pertama, refaktor saat LLM datang
**Pro:** lebih sedikit kode sekarang. **Kontra:** refaktor justru saat taruhannya lebih tinggi (data keluar ke pihak ketiga); kebiasaan tool menyimpan logika bahasa mengeras.

### Opsi C: Pakai kerangka agen pihak ketiga
**Kontra:** kontrol privasi dan konfirmasi berkurang, ketergantungan besar; bertentangan dengan semangat ADR-008 (Opsi B).

## Trade-off Analysis
Sedikit kode tambahan sekarang ditukar dengan jaminan bahwa jalur berisiko (menulis, mengirim data keluar) punya satu pintu yang bisa diaudit dan diuji. Pemisahan tool dan resolver membuat kemampuan bisa dipakai ulang oleh model bahasa nanti.

## Consequences
- Mudah: menambah tool, resolver, bahasa, atau modalitas; menguji semuanya tanpa Android.
- Sulit: aturan Bahasa Indonesia tetap terbatas; satu ucapan hanya satu `ToolCall` (belum ada rencana multi-langkah atau percakapan).
- Ditinjau ulang bila: percakapan multi-giliran/memori dibutuhkan, atau resolver LLM ditambahkan (butuh ADR tentang persetujuan pengguna dan data yang boleh dikirim).

## Action Items
1. [x] Pindahkan ke `domain/assistant`, pisahkan tool dan aturan, tambah validator, kebijakan, pengamat, rantai resolver.
2. [x] Tes kontrak dan tes invarian (`AssistantContractTest`, `AssistantArchitectureTest`).
3. [x] Dokumen [08-asisten-ai.md](../architecture/08-asisten-ai.md).
4. [ ] ADR berikutnya sebelum resolver `REMOTE` pertama: pengaturan izin, data yang boleh dikirim, penyaringan nominal/nama.
5. [ ] Putuskan bentuk state sesi bila percakapan multi-giliran dibutuhkan.
