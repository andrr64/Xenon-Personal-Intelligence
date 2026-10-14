# ADR-007: Backup logis (JSON), enkripsi opsional, restore atomik

**Status:** Accepted (fitur dan alur); rincian kripto *Proposed* (menunggu spike M0)
**Tanggal:** 2026-10-14
**Pemutus:** Derza Andreas

## Context
Database terikat kunci Keystore perangkat (ADR-003), sehingga Auto Backup dan penyalinan berkas tidak berguna di perangkat baru. Pemilik meminta: saat backup/restore data didekripsi, lalu pengguna ditanya mau dienkripsi atau tidak; bila ya, memakai rahasia khusus. Pemilik juga mendelegasikan pilihan yang lebih aman.

## Decision
1. **Backup = berkas logis** (JSON berversi) dari data yang sudah didekripsi; bukan salinan berkas database.
2. Setelah itu pengguna ditanya **"Enkripsi cadangan?"**:
   - Ya → rahasia khusus cadangan (bukan PIN aplikasi): **Kode Pemulihan** acak 160 bit (disarankan) atau **kata sandi** ≥ 10 karakter (angka-saja ditolak). Kunci = Argon2id(rahasia); isi dienkripsi dengan **Tink AEAD streaming** atas `gzip(JSON)`; header menjadi associated data.
   - Tidak → `.json` polos dengan peringatan jelas.
3. **API key** tidak pernah ada di berkas polos; di berkas terenkripsi hanya bila dicentang. Key hasil restore `enabled=false`.
4. **Restore = mode "ganti semua"**, dilakukan dalam **satu transaksi database** (atomik; gagal = rollback). Berkas divalidasi ketat sebagai input tak tepercaya.
5. Auto Backup dimatikan sepenuhnya (`allowBackup=false`).

## Options Considered

### Opsi A: JSON logis + enkripsi opsional (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Portabilitas | Terbaik (tidak terikat Keystore/SQLCipher) |
| Keamanan | Bergantung rahasia yang dipilih; dikuatkan Argon2id + AEAD |
| Kompleksitas | Sedang |

### Opsi B: Salin berkas database terenkripsi
**Kontra:** terikat Keystore ⇒ tidak bisa dipulihkan di perangkat baru.

### Opsi C: Auto Backup Android
**Kontra:** sama seperti B, dan menyalurkan data ke cloud tanpa kontrol.

### Opsi D: PIN 6 digit sebagai kunci berkas
**Kontra:** hanya 1 juta kemungkinan, berkas keluar dari perangkat tanpa pelindung Keystore/throttling — ditolak.

### Opsi E: Restore dengan menukar berkas database sementara
**Kontra:** mengelola berkas `-wal/-shm` dan rollback manual; transaksi tunggal SQLite lebih sederhana dan sama atomiknya.

## Trade-off Analysis
Pengguna harus menyimpan satu rahasia tambahan, tetapi itulah harga berkas yang aman di luar perangkat. Restore "ganti semua" menghindari konflik penggabungan.

## Consequences
- Mudah: pindah perangkat; format berversi dan bisa dibaca ulang di masa depan; restore tidak merusak data lama bila gagal.
- Sulit: rahasia hilang = cadangan tak terbuka; mode gabung tidak ada di v1.
- Ditinjau ulang bila: butuh gabung dua dataset; cadangan otomatis terjadwal; format perlu `version` baru.

## Action Items
1. [ ] `BackupCodec`, `RecoveryCode`, `BackupCrypto` (🔎 verifikasi API Tink), `RestoreApplier` (M7).
2. [ ] Wizard Backup/Restore dengan dialog "Enkripsi?", pratinjau, konfirmasi.
3. [ ] Semua tes di dokumen 04 §12.
4. [ ] Pengingat "terakhir backup N hari lalu".
