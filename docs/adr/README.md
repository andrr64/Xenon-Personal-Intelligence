# Catatan Keputusan Arsitektur (ADR)

ADR = *Architecture Decision Record*: satu berkas, satu keputusan penting. Tujuannya menjawab pertanyaan **"kenapa dibuat begini, dan apa alternatifnya?"** supaya keputusan tidak diulang-ulang atau dibatalkan tanpa sengaja.

## Daftar

| # | Keputusan | Status |
|---|-----------|--------|
| [ADR-001](ADR-001-offline-first-tanpa-backend.md) | Offline-first, tanpa server | Accepted |
| [ADR-002](ADR-002-sqlite-room-sqlcipher.md) | SQLite via Room dengan SQLCipher, selalu terenkripsi | Accepted (diuji di emulator) |
| [ADR-003](ADR-003-hierarki-kunci.md) | Hierarki kunci: Argon2id (argon2kt) + pepper Keystore + HKDF | Accepted (perangkat fisik belum) |
| [ADR-004](ADR-004-uang-dan-saldo.md) | Uang sebagai `Long`, saldo dihitung, transfer satu baris | Accepted |
| [ADR-005](ADR-005-arsitektur-berlapis.md) | MVVM berlapis, satu modul, DI manual, `UnlockedScope` | Proposed |
| [ADR-006](ADR-006-ui-material3.md) | UI Material 3, grafik Canvas, navigasi type-safe | Accepted |
| [ADR-007](ADR-007-backup-restore.md) | Backup logis (JSON), enkripsi opsional, restore atomik | Accepted (rincian kripto Proposed) |
| [ADR-008](ADR-008-abstraksi-provider-ai.md) | `AiProvider`, satu provider aktif, 3 adapter | Accepted |
| [ADR-009](ADR-009-pool-key-failover.md) | Pool API key dan failover | Accepted |
| [ADR-010](ADR-010-kategori-dinamis.md) | Kategori dinamis dengan `IconCatalog` | Accepted |
| [ADR-011](ADR-011-identitas-proyek.md) | Identitas proyek: Smart Money, `com.andreas.smartmoney` | Accepted |

**Status:** *Proposed* = usulan; *Accepted* = disetujui pemilik (Derza Andreas) atau terbukti lewat spike; *Superseded* = digantikan ADR lain.

## Cara menambah ADR baru

1. Salin bentuk dari ADR yang ada; nomor berikutnya (mis. `ADR-012-…md`).
2. Isi: Context, Decision, Options (minimal 2), Trade-off, Consequences, Action items.
3. Jangan menghapus ADR lama. Jika keputusan berubah, tulis ADR baru dan ubah status yang lama menjadi *Superseded by ADR-0xx*.
