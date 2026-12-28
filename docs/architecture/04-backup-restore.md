# 04 — Backup dan Restore

> **Intinya:** Backup membuat berkas portabel dari data yang sudah **dibuka (didekripsi)**. Lalu aplikasi bertanya: *"Mau dienkripsi?"* Kalau ya, berkas dikunci dengan **kata sandi cadangan** atau **Kode Pemulihan** acak. Restore membaca berkas itu dan menaruh isinya ke database aplikasi yang tetap terenkripsi.

## 1. Mengapa Backup buatan sendiri?

Database terkunci dengan kunci yang terikat chip Keystore **ponsel ini**. Jika berkas database disalin ke ponsel baru, ia tidak bisa dibuka. Auto Backup bawaan Android juga **dimatikan** (`allowBackup=false`). Jadi satu-satunya jalan memindahkan atau menyelamatkan data adalah fitur ini.

Analogi: buku besar (database) ada di brankas ponsel. Backup = **fotokopi isi buku** yang dimasukkan ke **koper berkunci** (berkas terenkripsi) atau amplop terbuka (berkas JSON polos).

## 2. Dua jenis berkas

| Jenis | Ekstensi | Isi | API key |
|-------|----------|-----|---------|
| Polos | `.json` | JSON terbaca | **Tidak pernah** disertakan |
| Terenkripsi | `.smbk` | Header + aliran terenkripsi | Boleh, hanya jika pengguna mencentang |

## 3. Rahasia cadangan

Berkas cadangan keluar dari ponsel dan **tidak dijaga chip Keystore**. Kekuatannya hanya sebesar rahasia yang dipilih. Karena itu **PIN 6 digit tidak dipakai** untuk berkas.

| Pilihan | Bentuk | Aturan |
|---------|--------|--------|
| **Kode Pemulihan** *(disarankan)* | 160 bit acak, ditulis sebagai 8 kelompok × 4 karakter Base32 (mis. `K7QF-M2XD-…`) | Dibuat aplikasi, ditampilkan **sekali**; pengguna wajib mengetik ulang 2 kelompok yang diminta untuk membuktikan sudah menyimpannya |
| **Kata sandi cadangan** | ≥ 10 karakter, atau frasa ≥ 4 kata | Meter kekuatan; kata sandi angka-saja ditolak; diketik dua kali |

Rahasia **tidak pernah disimpan**. Hanya ada di memori selama proses, lalu diisi nol. Peringatan wajib: *"Tanpa rahasia ini, cadangan tidak bisa dibuka siapa pun, termasuk kami."*

## 4. Alur Backup

```
Setting › Data › Backup
 1. PIN aplikasi aktif?  ya → minta PIN dulu (verifikasi ulang)
 2. Baca semua data dari database → ubah ke JSON (BackupCodec)
 3. Dialog: "Enkripsi cadangan?"
      ├─ YA    → pilih Kode Pemulihan atau Kata sandi
      │          [ ] Sertakan API key  (bawaan: mati; hanya tampil di jalur ini)
      │          → Argon2id(rahasia, salt) → kunci 32 byte
      │          → gzip(JSON) → enkripsi aliran (Tink AEAD streaming) → berkas .smbk
      └─ TIDAK → peringatan: "Berkas ini berisi seluruh data keuangan dan bisa dibaca siapa pun"
                 → konfirmasi → berkas .json  (tanpa API key)
 4. Simpan lewat Storage Access Framework (ACTION_CREATE_DOCUMENT) — tidak perlu izin penyimpanan
 5. Catat lastBackupAt di DataStore
```

Nama berkas bawaan: `xenon-AAAA-MM-DD.smbk` (atau `.json`).

## 5. Format berkas

### 5.1 JSON (isi, setelah didekripsi)

```json
{
  "format": "smartmoney-backup",
  "version": 2,
  "createdAt": "2026-10-14T08:00:00Z",
  "appVersion": "0.2.1",
  "data": {
    "wallets": [
      {"id":1,"name":"Tunai","type":"CASH","initialBalance":0,"currency":"IDR",
       "colorHex":null,"isArchived":false,"createdAt":1760000000000}
    ],
    "categories": [
      {"id":1,"name":"Makan","kind":"EXPENSE","iconKey":"food","colorHex":null,
       "systemKey":"expense_food","isArchived":false,"sortOrder":0,"createdAt":1760000000000}
    ],
    "transactions": [
      {"id":1,"type":"EXPENSE","amount":35000,"walletId":1,"toWalletId":null,"categoryId":1,
       "note":"Makan siang","occurredAt":1760000000000,"createdAt":1760000000000,
       "updatedAt":1760000000000,"source":"USER"}
    ],
    "incomePlans": [],
    "debtPlans": [],
    "debts": [],
    "credentials": null
  }
}
```

- `id` **dipertahankan** supaya hubungan antar tabel tetap benar.
- `version` 3 menambah `recurringRules` dan `recurringPostings` (dokumen 09 §4). Berkas v3 yang tidak memuat keduanya ditolak. Berkas v1 atau v2 dibuka dengan kedua daftar itu dianggap kosong.
- `version` 4 menambah `expensePlans` dan `inactiveMonths` pada `incomePlans` (dokumen 09 §2.3a, §2.3b). Berkas v4 yang tidak memuat `expensePlans` ditolak. Berkas v3 atau lebih lama dibuka dengan rencana pengeluaran kosong dan bulan nonaktif kosong.
- `version` 2 menambah `incomePlans`, `debtPlans`, dan `debts` (dokumen 09 §4). Berkas v1 tetap dibuka dan ketiga tabel itu dianggap kosong. Berkas v2 yang tidak memuat salah satunya ditolak sebagai tidak lengkap. Berkas dengan versi lebih baru ditolak.
- Tautan hutang ke data lain memakai ID dari berkas: `planId` ke `debtPlans`, serta `debtPayments` ke `debts`, `transactions`, dan `debtPaymentBatches`. Semuanya diperiksa saat validasi. Berkas v5 dan sebelumnya punya `paymentTransactionId` di tiap hutang. Saat dibuka, tautan itu diubah menjadi satu aksi bayar dengan satu bagian, dan validasi v6 dijalankan pada hasilnya.
- `version` 7 menstandarisasi seluruh 16 tabel wajib (tidak boleh `null`) dan menambahkan blok `metadata` (`BackupMetadata` di `BackupMetadata.kt`): `backupId`, `appId`, `appVersion`, `appVersionCode`, `dbSchemaVersion`, `minAppVersionCode`, `minDbSchemaVersion`, `buildType`, `platform`, `baseCurrency`, `createdAtIso`, `encrypted`, `includesCredentials`, `requiredFeatures`, `optionalFeatures`, `tables`, `counts`, `checksumAlgorithm` (`"SHA-384"` — standar NSA CNSA 2.0), dan `payloadChecksum` (96 karakter hex SHA-384 streaming dari JSON `BackupData`).
- **Hardening & deteksi kompatibilitas (`BackupCompatibilityEvaluator`)**:
  - Blokir keras: `appId` berbeda (`BACKUP_APP_MISMATCH`), `version > 7` / `minAppVersionCode` / `minDbSchemaVersion` lebih tinggi (`BACKUP_VERSION_NEWER`), `requiredFeatures` asing (`BACKUP_FEATURE_UNSUPPORTED`), checksum `SHA-384` tidak cocok atau algoritma diturunkan (`BACKUP_CHECKSUM_MISMATCH` / `BACKUP_METADATA_INVALID`), `counts`/`tables`/`encrypted`/`includesCredentials` tidak cocok (`BACKUP_METADATA_MISMATCH`), berkas polos memuat `credentials` (`BACKUP_PLAIN_HAS_CREDENTIALS`).
  - Peringatan non-blokir (`COMPATIBLE_WITH_WARNINGS` di `BackupPreview`): `LEGACY_FORMAT` (`v1`–`v6`), `NEWER_APP_VERSION`, `NEWER_DB_SCHEMA`, `OLDER_DB_SCHEMA`, `DIFFERENT_BUILD_TYPE`, `UNKNOWN_OPTIONAL_FEATURES`, dan `FUTURE_TIMESTAMP`.
  - Validasi lengkap semua tabel tambahan (`goals` + foto Base64, `spendLimits` + keunikan kategori + siklus custom, mata uang/FX, dan integritas referensi `monthReductions`).
- `credentials` berisi daftar hanya jika berkas terenkripsi dan pengguna memilihnya; selain itu `null`.
- Memakai `kotlinx.serialization`. Field tak dikenal diabaikan (agar versi lama tahan terhadap field baru); field wajib yang hilang = berkas ditolak.

### 5.2 Berkas terenkripsi `.smbk`

Header (29 byte) lalu aliran terenkripsi:

| Offset | Panjang | Isi |
|--------|---------|-----|
| 0 | 4 | Magic `"SMBK"` |
| 4 | 1 | `version` = 1 (versi kontainer, terpisah dari versi JSON di 5.1) |
| 5 | 1 | `kdfId` (1 = Argon2id, 2 = PBKDF2) |
| 6 | 4 | `param1` (Argon2id: m dalam KiB) |
| 10 | 1 | `param2` (t) |
| 11 | 1 | `param3` (p) |
| 12 | 16 | `salt` |
| 28 | 1 | `secretKind` (1 = Kode Pemulihan, 2 = kata sandi) |
| 29 | … | Aliran AEAD (Tink, blok 4 KB) dari `gzip(JSON)` |

- Header menjadi *associated data*: mengubah satu byte header membuat dekripsi gagal.
- Aliran per-blok mendeteksi **pemotongan, penyusunan ulang blok, dan perubahan bit**.
- 🔎 **VERIFIKASI** API Tink untuk memakai kunci mentah (mis. `AesGcmHkdfStreaming` di paket `subtle`) atau cara membuat keyset dari 32 byte hasil Argon2id. Jangan menulis format enkripsi berkas sendiri.
- Parameter KDF cadangan lebih berat daripada untuk PIN aplikasi (Argon2id m = 64 MiB, t dikalibrasi ke ≈ 1–2 detik), karena tidak ada pepper chip.

### 5.3 Versi dan kompatibilitas

Ada empat angka versi yang berbeda. Jangan tertukar:

| Yang diversi | Konstanta di kode | Nilai sekarang | Naik saat |
|--------------|-------------------|----------------|-----------|
| Skema database Room | `DB_SCHEMA_VERSION` (`AppDatabase.kt`) | 14 | Tabel atau kolom database berubah. Wajib ada `Migration` dan berkas `app/schemas/*.json` (dokumen 02 §8) |
| Isi cadangan JSON (§5.1) | `BACKUP_JSON_VERSION` (`Backup.kt`) | 7 | Ada tabel, kolom, atau perubahan metadata standar di berkas cadangan |
| Kontainer terenkripsi `.smbk` (§5.2) | `CONTAINER_VERSION` (`Backup.kt`) | 1 | Cara bungkus atau enkripsi berubah |
| Versi aplikasi | `versionName` / `versionCode` di `app/build.gradle.kts` | 3.4.1 (versionCode 50) | Setiap rilis. Dicatat di header JSON dan `metadata` untuk deteksi kompatibilitas |

**Aturan membaca cadangan:**

- Berkas JSON dengan versi dari `MIN_SUPPORTED_JSON_VERSION` (1) sampai `BACKUP_JSON_VERSION` diterima. Tabel yang belum ada di berkas lama dianggap kosong. Pemulihan tetap mengganti semua data, sesuai peringatan yang ditampilkan.
- Berkas dengan versi JSON yang lebih baru ditolak dengan pesan "perbarui aplikasi". Kontainer dengan versi yang tidak dikenal juga ditolak.
- Berkas JSON yang sudah memuat tabel baru (versi ≥ `JSON_VERSION_WITH_DEBT`) tetapi kehilangan salah satu tabelnya dianggap rusak, bukan berkas lama.

**Cara menambah versi (langkah wajib):**

1. *Menambah versi JSON:* tambahkan field baru di `BackupData` sebagai nullable, naikkan `BACKUP_JSON_VERSION`, dan catat versi pertama yang memuat field itu. Tambahkan tes: berkas versi lama tetap terbaca, dan berkas yang kehilangan field baru ditolak.
2. *Menambah kontainer:* tambahkan cabang baca untuk kontainer lama di `decrypt`, dan tes untuk kedua kontainer.
3. *Menambah skema database:* ikuti dokumen 02 §8, lalu tulis `Migration` dan naikkan `DB_SCHEMA_VERSION`.

**Penurunan versi (downgrade) tidak didukung.** Setelah basis data memakai skema yang lebih baru, aplikasi versi lama tidak bisa membukanya, karena tidak ada migrasi turun dan `fallbackToDestructiveMigration` dilarang (dokumen 02 §8). Sebelum memasang versi lama, buat cadangan dari versi yang sekarang.

## 6. Alur Restore

```
Setting › Data › Restore
 1. Pilih berkas (ACTION_OPEN_DOCUMENT). Baca 4 byte pertama:
      "SMBK" → terenkripsi,  '{' → JSON polos,  lainnya → ditolak "bukan berkas Xenon"
 2. Terenkripsi → minta Kode Pemulihan / kata sandi
      salah atau berkas rusak → pesan: "Rahasia salah atau berkas rusak" (tidak dibedakan)
 3. VALIDASI (berkas = input tak tepercaya, lihat bagian 7)
 4. PRATINJAU: tanggal backup, jumlah wallet/kategori/transaksi, rentang tanggal,
               Total Kekayaan hasil hitung. Tombol: [Batal] [Ganti semua data]
 5. Peringatan: "Data di aplikasi ini akan DIGANTI." + tawaran "Backup data saat ini dulu"
 6. TERAPKAN dalam SATU transaksi database (bagian 8)
 7. Jika PIN aplikasi belum aktif → tawarkan mengaktifkannya
```

Mode v1: hanya **"Ganti semua"**. (Menggabungkan dua dataset butuh penyelesaian konflik ID; ditunda.)

## 7. Validasi berkas (urutan)

| # | Pemeriksaan | Gagal → pesan |
|---|-------------|---------------|
| 1 | Ukuran berkas ≤ 64 MiB (dan setelah gzip ≤ 256 MiB; batasi saat membaca) | "Berkas terlalu besar" |
| 2 | Parameter KDF di header dalam batas: m ≤ 256 MiB, t ≤ 10, p ≤ 4 | "Berkas tidak valid" (mencegah berkas jahat menghabiskan memori) |
| 3 | `format == "smartmoney-backup"` | "Bukan berkas Xenon" |
| 4 | `version ≤` versi yang didukung | "Berkas dari versi aplikasi yang lebih baru. Perbarui aplikasi" |
| 5 | Semua `amount > 0` dan ≤ `MAX_PER_TRANSACTION` | "Data tidak valid" |
| 6 | `type` ∈ {INCOME, EXPENSE, TRANSFER}; aturan keadaan sah (dokumen 02 §2.3) | "Data tidak valid" |
| 7 | Semua `walletId`, `toWalletId`, `categoryId` merujuk baris yang ada di berkas | "Data tidak lengkap" |
| 8 | `id` unik per tabel; nama kategori unik per `kind` | "Data bentrok" |
| 9 | `iconKey` tak dikenal → **diterima**, ditampilkan sebagai ikon generik | – |
| 10 | Jumlah baris wajar (≤ 1.000.000 transaksi) | "Berkas terlalu besar" |

## 8. Menerapkan Restore secara atomik

Seluruh penggantian terjadi **di dalam satu transaksi SQLite**. Jika ada kegagalan, SQLite membatalkan semuanya dan data lama utuh. Tidak perlu memindah-mindah berkas database.

```kotlin
database.withTransaction {
    // 1. hapus dengan urutan yang menghormati foreign key (anak dulu)
    debtDao.deleteAll()
    debtPlanDao.deleteAll()
    incomePlanDao.deleteAll()
    transactionDao.deleteAll()
    categoryDao.deleteAll()
    walletDao.deleteAll()
    // 2. masukkan dengan ID dari berkas (induk dulu; urutan nyata ada di RESTORE_INSERT_ORDER)
    walletDao.insertAll(backup.wallets)
    categoryDao.insertAll(backup.categories)
    transactionDao.insertAll(backup.transactions)
    incomePlanDao.insertAll(backup.incomePlans)
    debtPlanDao.insertAll(backup.debtPlans)
    debtDao.insertAll(backup.debts)
    // 3. cek konsistensi SEBELUM commit; jika gagal, lempar -> rollback otomatis
    check(balanceAudit() == backup.expectedNetWorth) { "Total tidak cocok" }
    check(foreignKeyCheck().isEmpty()) { "Referensi rusak" }
}
```

- Kredensial AI (jika ada di berkas dan dipilih): dimasukkan dengan `enabled = false`. Restore **tidak menghapus** kredensial yang sudah ada kecuali pengguna memilih menimpa.
- Preferensi DataStore (tahun terpilih, dll.) tidak dipulihkan.
- Setelah sukses: segarkan semua `Flow` (otomatis) dan tampilkan ringkasan "Berhasil memulihkan N transaksi".
- Bagian `expectedNetWorth` dihitung saat validasi dari data berkas (saldo awal + semua kaki), bukan dipercaya dari berkas.

## 9. Aturan API key

1. Berkas `.json` polos: tidak pernah ada API key.
2. Berkas `.smbk`: ada hanya bila dicentang saat Backup.
3. Key hasil Restore selalu `enabled = false`; **base URL-nya ditampilkan**; pengguna harus mengaktifkan dan menekan **Tes** sendiri. Alasan: berkas jahat tidak boleh mengarahkan key/prompt ke host asing secara diam-diam.

## 10. Pengingat

Layar Data menampilkan "Terakhir backup N hari lalu" (dari `lastBackupAt`). Ajakan membuat backup juga muncul setelah PIN diaktifkan dan setelah Restore.

## 11. Pesan untuk pengguna (ringkas, ramah)

| Situasi | Pesan |
|---------|-------|
| Pilihan polos | "Berkas ini tidak dilindungi. Siapa pun yang memegangnya bisa membaca seluruh keuangan Anda." |
| Setelah Kode Pemulihan dibuat | "Simpan kode ini di tempat aman (pengelola kata sandi atau kertas). Kode tidak akan ditampilkan lagi." |
| Rahasia salah | "Rahasia salah atau berkas rusak." |
| Restore sukses | "Selesai. N transaksi, M wallet dipulihkan." |
| Restore gagal | "Pemulihan dibatalkan. Data Anda tidak berubah." |

## 12. Tes wajib

- Backup → Reset → Restore menghasilkan data **identik** (polos dan terenkripsi), termasuk ID, ikon, dan warna kategori.
- Rahasia salah ditolak; kata sandi angka-saja/lemah ditolak saat membuat.
- Mengubah satu bit pada header atau isi → gagal. Berkas dipotong → gagal. Blok disusun ulang → gagal.
- Parameter KDF di luar batas → ditolak sebelum menjalankan Argon2id.
- Versi berkas lebih baru → ditolak dengan pesan jelas.
- Referensi yatim (`walletId` tak ada) → ditolak, data lama utuh.
- Kegagalan sengaja di tengah penyisipan → rollback; data lama utuh.
- Berkas polos tidak pernah memuat API key; key hasil restore `enabled = false`.
- Restore berkas ±36.000 transaksi selesai dalam waktu wajar (target < 5 detik tanpa Argon2id).
