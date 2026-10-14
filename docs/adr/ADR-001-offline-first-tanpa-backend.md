# ADR-001: Offline-first, tanpa server

**Status:** Accepted
**Tanggal:** 2026-10-14
**Pemutus:** Derza Andreas

## Context
Smart Money menyimpan data keuangan pribadi. Pengembangnya satu orang. Aplikasi harus bisa dipakai tanpa internet. Fitur AI memakai API key milik pengguna sendiri.

## Decision
Semua data disimpan **di perangkat**. Tidak ada backend, akun, atau sinkronisasi. Satu-satunya lalu lintas jaringan adalah permintaan ke provider AI (atas aksi pengguna) langsung dari ponsel.

## Options Considered

### Opsi A: Lokal saja (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Kompleksitas | Rendah |
| Biaya | Rp 0 infrastruktur |
| Privasi | Terbaik: data tidak meninggalkan perangkat |
| Skalabilitas | Cukup (puluhan ribu baris per pengguna) |

**Pro:** privat, cepat, tanpa biaya, bekerja offline.
**Kontra:** tidak ada sinkron antar perangkat; data hilang bila perangkat hilang tanpa backup.

### Opsi B: Backend (Firebase/Supabase/sendiri)
| Dimensi | Penilaian |
|---------|-----------|
| Kompleksitas | Tinggi (auth, keamanan server, migrasi) |
| Biaya | Berjalan terus |
| Privasi | Data keuangan di server pihak lain |

**Pro:** sinkron multi-perangkat, pemulihan otomatis.
**Kontra:** biaya, risiko privasi, beban operasional untuk satu orang.

## Trade-off Analysis
Privasi dan kesederhanaan lebih penting daripada sinkronisasi pada tahap ini. Risiko kehilangan data dijawab lewat **Backup/Restore** (ADR-007), bukan lewat server.

## Consequences
- Mudah: semua fitur non-AI jalan offline; tidak ada akun/kata sandi server.
- Sulit: pindah perangkat butuh Backup/Restore manual; tidak ada pemulihan jika pengguna lupa PIN dan tak punya backup.
- Ditinjau ulang bila: pengguna meminta sinkron multi-perangkat atau ada rencana monetisasi.

## Action Items
1. [x] Tidak menambahkan izin selain `INTERNET`.
2. [ ] Pastikan tidak ada analitik/crash reporting aktif diam-diam.
3. [ ] Tulis Backup/Restore (ADR-007) sebelum rilis 1.0.0.
