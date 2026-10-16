# 02 — Data dan Database

> **Intinya:** satu database SQLite terenkripsi berisi delapan tabel (skema versi 2: `income_plans`, `debt_plans`, `debts` ditambahkan untuk Future dan Hutang, lihat [09](09-future-dan-hutang.md)). Uang disimpan sebagai bilangan bulat. Saldo tidak disimpan; saldo dihitung dari transaksi.
> Dokumen ini adalah **sumber kebenaran** untuk nama tabel dan kolom.

## 1. Peta tabel

```
┌──────────┐ 1     * ┌───────────────┐ *     1 ┌────────────┐
│ wallets  │◄─────────│ transactions  │────────►│ categories │
└──────────┘          └───────────────┘         └────────────┘
     ▲  (walletId, dan toWalletId untuk transfer)

┌─────────────────┐        ┌────────────────────┐
│ ai_credentials  │        │ ai_provider_configs│   (konfigurasi AI, tidak terhubung ke tabel di atas)
└─────────────────┘        └────────────────────┘
```

Satuan: semua nominal dalam **minor unit**. Untuk IDR, Rp 35.000 disimpan sebagai `35000`.
Waktu: epoch **milidetik UTC**.

## 2. Definisi tabel

### 2.1 `wallets`

| Kolom | Tipe | Aturan |
|-------|------|--------|
| `id` | INTEGER PK AUTOINCREMENT | |
| `name` | TEXT NOT NULL | 1–40 karakter, tidak kosong setelah di-trim |
| `type` | TEXT NOT NULL | `CASH`, `BANK`, `EWALLET`, `SAVINGS`, `OTHER` |
| `initialBalance` | INTEGER NOT NULL DEFAULT 0 | Boleh negatif (mis. utang kartu kredit) |
| `currency` | TEXT NOT NULL DEFAULT 'IDR' | v1 hanya `IDR` |
| `colorHex` | TEXT NULL | `#RRGGBB` atau null |
| `isArchived` | INTEGER NOT NULL DEFAULT 0 | 0/1 |
| `createdAt` | INTEGER NOT NULL | |

Aturan arsip: **wallet hanya boleh diarsipkan jika saldonya tepat 0.** (Kalau tidak, uangnya "hilang" dari Total Kekayaan.) Wallet yang punya transaksi tidak boleh dihapus permanen; hanya diarsipkan.

### 2.2 `categories`

| Kolom | Tipe | Aturan |
|-------|------|--------|
| `id` | INTEGER PK AUTOINCREMENT | |
| `name` | TEXT NOT NULL | 1–30 karakter |
| `kind` | TEXT NOT NULL | `INCOME` atau `EXPENSE` |
| `iconKey` | TEXT NOT NULL | Kunci ke `IconCatalog` (bagian 6), **bukan** resource ID |
| `colorHex` | TEXT NULL | null = warna default dari tema |
| `systemKey` | TEXT NULL UNIQUE | Terisi untuk kategori bawaan, null untuk kustom |
| `isArchived` | INTEGER NOT NULL DEFAULT 0 | |
| `sortOrder` | INTEGER NOT NULL DEFAULT 0 | |
| `createdAt` | INTEGER NOT NULL | |

Indeks unik: `(kind, name COLLATE NOCASE)` — nama tidak boleh kembar dalam jenis yang sama, huruf besar-kecil dianggap sama.

### 2.3 `transactions`

| Kolom | Tipe | Aturan |
|-------|------|--------|
| `id` | INTEGER PK AUTOINCREMENT | |
| `type` | TEXT NOT NULL | `INCOME`, `EXPENSE`, `TRANSFER` |
| `amount` | INTEGER NOT NULL | **Selalu > 0**; arah ditentukan `type` |
| `walletId` | INTEGER NOT NULL → `wallets.id` ON DELETE RESTRICT | Sumber (atau satu-satunya wallet) |
| `toWalletId` | INTEGER NULL → `wallets.id` ON DELETE RESTRICT | Hanya untuk `TRANSFER` |
| `categoryId` | INTEGER NULL → `categories.id` ON DELETE RESTRICT | Null untuk `TRANSFER` |
| `note` | TEXT NOT NULL DEFAULT '' | Maks 200 karakter |
| `occurredAt` | INTEGER NOT NULL | Kapan transaksi terjadi |
| `createdAt` | INTEGER NOT NULL | |
| `updatedAt` | INTEGER NOT NULL | |
| `source` | TEXT NOT NULL DEFAULT 'USER' | `USER` atau `AI` (cadangan untuk fitur nanti) |

**Aturan keadaan yang sah** (dijaga kode `SaveTransaction`, lalu diuji):

| `type` | `toWalletId` | `categoryId` | Syarat lain |
|--------|--------------|--------------|-------------|
| `INCOME` | harus null | wajib, `kind = INCOME` | |
| `EXPENSE` | harus null | wajib, `kind = EXPENSE` | |
| `TRANSFER` | wajib | harus null | `toWalletId ≠ walletId` |

> **Catatan jujur:** Room tidak mendukung batasan `CHECK` lewat anotasi. Jadi aturan di atas dijaga di Kotlin (`SaveTransaction`) dan DAO (`insertValidated`), dan diuji. Jangan menambah `CHECK` secara manual karena skema bisa dianggap tidak cocok oleh Room.

Indeks: `(occurredAt)`, `(walletId, occurredAt)`, `(toWalletId)`, `(categoryId, occurredAt)`.

### 2.4 `ai_credentials`

| Kolom | Tipe | Aturan |
|-------|------|--------|
| `id` | INTEGER PK AUTOINCREMENT | |
| `provider` | TEXT NOT NULL | `GEMINI`, `OPENAI`, `CLAUDE`, `OPENROUTER`, `CUSTOM_OPENAI` |
| `label` | TEXT NOT NULL | Nama bebas, 1–40 karakter |
| `apiKey` | TEXT NOT NULL | Rahasia. Aman karena seluruh DB terenkripsi |
| `baseUrl` | TEXT NULL | Null = alamat resmi provider |
| `priority` | INTEGER NOT NULL | Angka kecil = dicoba lebih dulu |
| `enabled` | INTEGER NOT NULL DEFAULT 1 | |
| `status` | TEXT NOT NULL DEFAULT 'ACTIVE' | `ACTIVE`, `COOLING_DOWN`, `EXHAUSTED`, `INVALID` |
| `cooldownUntil` | INTEGER NULL | Epoch ms |
| `failCount` | INTEGER NOT NULL DEFAULT 0 | |
| `lastError` | TEXT NULL | Kode singkat, **bukan** isi respons |
| `lastUsedAt` | INTEGER NULL | |
| `createdAt` | INTEGER NOT NULL | |

### 2.5 `ai_provider_configs`

| Kolom | Tipe | Aturan |
|-------|------|--------|
| `provider` | TEXT PK | |
| `model` | TEXT NULL | Model terpilih untuk provider itu |

### 2.6 Preferensi di DataStore (bukan di database)

| Kunci | Tipe | Isi |
|-------|------|-----|
| `onboardingDone` | Boolean | |
| `pinEnabled` | Boolean | |
| `wrappedDek` | String (Base64) | Kotak `W` (lihat dokumen 03) |
| `pinFailCount` | Int | Untuk throttling |
| `lockUntilElapsed`, `lockUntilWall` | Long | Untuk throttling |
| `autoLockMinutes` | Int | 0 = segera |
| `activeProvider` | String | |
| `selectedYear` | Int | Opsional, kenyamanan |
| `lastBackupAt` | Long | Untuk pengingat |

## 3. Kode Room (contoh bentuk)

```kotlin
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(WalletEntity::class,   ["id"], ["walletId"],   onDelete = ForeignKey.RESTRICT),
        ForeignKey(WalletEntity::class,   ["id"], ["toWalletId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index("occurredAt"), Index("walletId", "occurredAt"),
        Index("toWalletId"), Index("categoryId", "occurredAt"),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amount: Long,
    val walletId: Long,
    val toWalletId: Long?,
    val categoryId: Long?,
    val note: String,
    val occurredAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val source: String,
)
```

```kotlin
@Database(
    entities = [WalletEntity::class, CategoryEntity::class, TransactionEntity::class,
                AiCredentialEntity::class, AiProviderConfigEntity::class],
    version = 1,
    exportSchema = true,        // skema tersimpan di app/schemas/ -> WAJIB di-commit
)
abstract class AppDatabase : RoomDatabase() { /* daftar DAO */ }
```

`DatabaseFactory` membangun database dengan DEK (rinci di dokumen 03):

```kotlin
Room.databaseBuilder(context, AppDatabase::class.java, "smartmoney.db")
    .openHelperFactory(SupportOpenHelperFactory(passphraseBytes))   // SQLCipher, 🔎 VERIFIKASI
    .build()
```

## 4. Rumus saldo (dengan contoh angka)

Setiap transaksi punya "kaki" (leg) yang mengubah saldo wallet:

| Jenis | Wallet `walletId` | Wallet `toWalletId` |
|-------|-------------------|---------------------|
| `INCOME` | **+ amount** | – |
| `EXPENSE` | **− amount** | – |
| `TRANSFER` | **− amount** | **+ amount** |

**Saldo wallet** = `initialBalance` + jumlah semua perubahan di atas.
**Total Kekayaan** = jumlah saldo semua wallet yang tidak diarsipkan.

### Contoh

| Kejadian | Tunai (awal 1.000.000) | Bank BCA (awal 0) |
|----------|------------------------|-------------------|
| Gaji masuk ke Tunai 500.000 (INCOME) | +500.000 | |
| Makan 200.000 dari Tunai (EXPENSE) | −200.000 | |
| Transfer 300.000 Tunai → BCA | −300.000 | +300.000 |
| **Saldo akhir** | **1.000.000** | **300.000** |

Total Kekayaan = 1.000.000 + 300.000 = **1.300.000**.
Cek: awal 1.000.000 + gaji 500.000 − makan 200.000 = 1.300.000 ✔. Transfer **tidak mengubah total** (hanya memindahkan).

### Query saldo (kanonik, memakai "kaki")

```sql
WITH legs AS (
  SELECT walletId AS wid,
         CASE type WHEN 'INCOME' THEN amount ELSE -amount END AS delta   -- INCOME +, EXPENSE -, TRANSFER (sumber) -
  FROM transactions
  UNION ALL
  SELECT toWalletId AS wid, amount AS delta                              -- TRANSFER (tujuan) +
  FROM transactions
  WHERE type = 'TRANSFER'
)
SELECT w.id, w.name, w.initialBalance + COALESCE(SUM(l.delta), 0) AS balance
FROM wallets w
LEFT JOIN legs l ON l.wid = w.id
WHERE w.isArchived = 0
GROUP BY w.id;
```

Total Kekayaan = `SELECT SUM(balance)` dari hasil di atas. Dengan Room, tulis sebagai `@Query` yang mengembalikan `Flow<List<WalletBalanceRow>>`, lalu jumlahkan di Kotlin dengan `Money.plus` (memakai `addExact`).

> **Tes wajib:** contoh tabel di atas harus menjadi satu unit test persis dengan angkanya.

## 5. Pemasukan dan pengeluaran

**Definisi:** pemasukan = jumlah `INCOME`; pengeluaran = jumlah `EXPENSE`. **Transfer tidak dihitung** di keduanya.

### 5.1 Per kuartal (Dashboard)

Batas kuartal dihitung di Kotlin (agar mudah diuji dan mengikuti zona waktu perangkat), lalu dikirim sebagai parameter:

```kotlin
// core/time/QuarterRange.kt
/** Mengembalikan 5 titik batas: awal Q1, Q2, Q3, Q4, dan awal tahun berikutnya (epoch ms). */
fun quarterBoundaries(year: Int, zone: ZoneId): List<Long> =
    listOf(
        LocalDate.of(year, 1, 1), LocalDate.of(year, 4, 1),
        LocalDate.of(year, 7, 1), LocalDate.of(year, 10, 1),
        LocalDate.of(year + 1, 1, 1),
    ).map { it.atStartOfDay(zone).toInstant().toEpochMilli() }
```

```sql
-- :b0..:b4 = hasil quarterBoundaries()
SELECT
  SUM(CASE WHEN type='INCOME'  AND occurredAt >= :b0 AND occurredAt < :b1 THEN amount ELSE 0 END) AS incomeQ1,
  SUM(CASE WHEN type='INCOME'  AND occurredAt >= :b1 AND occurredAt < :b2 THEN amount ELSE 0 END) AS incomeQ2,
  SUM(CASE WHEN type='INCOME'  AND occurredAt >= :b2 AND occurredAt < :b3 THEN amount ELSE 0 END) AS incomeQ3,
  SUM(CASE WHEN type='INCOME'  AND occurredAt >= :b3 AND occurredAt < :b4 THEN amount ELSE 0 END) AS incomeQ4,
  SUM(CASE WHEN type='EXPENSE' AND occurredAt >= :b0 AND occurredAt < :b1 THEN amount ELSE 0 END) AS expenseQ1,
  SUM(CASE WHEN type='EXPENSE' AND occurredAt >= :b1 AND occurredAt < :b2 THEN amount ELSE 0 END) AS expenseQ2,
  SUM(CASE WHEN type='EXPENSE' AND occurredAt >= :b2 AND occurredAt < :b3 THEN amount ELSE 0 END) AS expenseQ3,
  SUM(CASE WHEN type='EXPENSE' AND occurredAt >= :b3 AND occurredAt < :b4 THEN amount ELSE 0 END) AS expenseQ4
FROM transactions
WHERE occurredAt >= :b0 AND occurredAt < :b4;
```

`SUM` pada tabel kosong menghasilkan `NULL`; `ELSE 0` dan `COALESCE` di Kotlin memastikan hasil `0`.

**Kasus batas yang wajib dites:** transaksi tepat `31 Des 23:59:59.999` masuk Q4; `1 Jan 00:00:00.000` masuk tahun berikutnya; Februari tahun kabisat; perangkat di zona waktu berbeda (mis. UTC+7 dan UTC).

**Daftar tahun untuk dropdown:** dari tahun `MIN(occurredAt)` sampai tahun sekarang. Jika belum ada transaksi: hanya tahun sekarang.

### 5.2 Total per wallet / seluruhnya

`observeFlowTotals(walletId: Long?, range: DateRange?)` menjumlahkan `INCOME` dan `EXPENSE`. `walletId = null` berarti semua wallet. Untuk satu wallet, hanya transaksi dengan `walletId` itu yang dihitung; transfer masuk/keluar tidak dihitung sebagai pemasukan/pengeluaran.

### 5.3 Statistik halaman Transactions

| Bagian | Cara menghitung |
|--------|-----------------|
| Total pemasukan, total pengeluaran | `SUM` per jenis dalam rentang |
| Selisih (arus kas bersih) | pemasukan − pengeluaran |
| Rata-rata pengeluaran harian | total pengeluaran ÷ jumlah hari dalam rentang yang sudah berjalan (maksimum sampai hari ini, minimal 1) |
| Transaksi terbesar | `MAX(amount)` untuk `EXPENSE` |
| Jumlah transaksi | `COUNT(*)` |
| Pengeluaran per kategori | di bawah |
| Grafik per bulan | panggil ringkasan per rentang bulan (12 rentang) lalu `combine` di Kotlin |

```sql
SELECT c.id, c.name, c.iconKey, c.colorHex, SUM(t.amount) AS total
FROM transactions t
JOIN categories c ON c.id = t.categoryId
WHERE t.type = 'EXPENSE' AND t.occurredAt >= :from AND t.occurredAt < :to
GROUP BY c.id
ORDER BY total DESC;
```

Kategori terarsip **tetap ikut** dihitung (riwayat tidak boleh berubah).

## 6. Kategori dan ikon

### 6.1 Kategori bawaan (seed)

| `systemKey` | Nama | `kind` | `iconKey` |
|-------------|------|--------|-----------|
| `expense_food` | Makan | EXPENSE | `food` |
| `expense_transport` | Transport | EXPENSE | `transport` |
| `expense_shopping` | Belanja | EXPENSE | `shopping` |
| `expense_bills` | Tagihan | EXPENSE | `bills` |
| `expense_entertainment` | Hiburan | EXPENSE | `entertainment` |
| `expense_health` | Kesehatan | EXPENSE | `health` |
| `expense_education` | Pendidikan | EXPENSE | `education` |
| `expense_other` | Lainnya | EXPENSE | `other` |
| `income_salary` | Gaji | INCOME | `salary` |
| `income_bonus` | Bonus | INCOME | `bonus` |
| `income_gift` | Hadiah | INCOME | `gift` |
| `income_other` | Lainnya | INCOME | `other` |

Seed memakai `INSERT ... ON CONFLICT(systemKey) DO NOTHING` agar boleh dijalankan berulang (idempoten).

### 6.2 `IconCatalog`

`IconCatalog` adalah satu objek Kotlin: peta dari `iconKey` (String) ke resource ikon vektor bawaan aplikasi.

```kotlin
object IconCatalog {
    val keys: List<String> = listOf(
        "food","coffee","groceries","transport","car","fuel","shopping","clothes","bills",
        "electricity","water","internet","phone","rent","home","entertainment","movie","game",
        "music","health","fitness","education","book","work","salary","bonus","gift","savings",
        "investment","travel","pet","baby","family","charity","insurance","tax","repair",
        "beauty","subscription","other",
    )
    fun resOf(key: String): Int = map[key] ?: R.drawable.ic_cat_other   // kunci tak dikenal -> ikon generik
}
```

Aturan emas katalog: **kunci boleh ditambah, tidak boleh dihapus atau diganti namanya.** Kalau tidak, data lama dan backup lama kehilangan ikon.

### 6.3 Aturan hapus kategori

| Situasi | Hasil |
|---------|-------|
| Kategori bawaan | Boleh diubah nama/ikon/warna dan **diarsipkan**, tidak boleh dihapus |
| Kategori kustom, belum dipakai | Boleh dihapus |
| Kategori kustom, sudah dipakai | Pengguna memilih: **pindahkan** semua transaksinya ke kategori lain dengan `kind` sama, **atau arsipkan** |
| Kategori terarsip | Tidak muncul di pemilih; tetap tampil pada transaksi lama dan statistik |
| Mengubah `kind` | Hanya boleh bila belum dipakai transaksi |

## 7. Aturan penulisan data

1. Setiap penulisan lebih dari satu baris dibungkus `@Transaction` (atau `db.withTransaction`).
2. `updatedAt` diubah setiap `update`.
3. Menghapus transaksi: simpan salinannya di memori (`DeletedTransaction`) untuk "Urungkan" sebelum menghapus.
4. **Tidak ada penghapusan beruntun otomatis**: semua foreign key `RESTRICT`.

## 8. Migrasi

1. `exportSchema = true`; berkas JSON skema di `app/schemas/` **di-commit**. Perbedaan versi skema database dan versi format cadangan dijelaskan di dokumen 04 §5.3. Riwayat: v1 → v2 menambah tiga tabel Future dan Hutang (`MIGRATION_1_2`, lihat 09 §3).
2. Setiap perubahan skema: naikkan `version`, tulis `Migration` eksplisit, tulis tes dengan `MigrationTestHelper`.
3. **Dilarang** `fallbackToDestructiveMigration()`.
4. Sebelum migrasi yang mengubah data penting, pertimbangkan menawarkan backup.

## 9. Ukuran dan kinerja

| Perkiraan | Nilai |
|-----------|-------|
| 10 transaksi per hari | ≈ 3.650 per tahun, ≈ 36.000 per 10 tahun |
| Dashboard | Satu query agregat + satu query ringan (≈ 5 baris) |
| Daftar transaksi | `LazyColumn` dengan Flow; Paging 3 baru dipertimbangkan bila >10.000 baris terlihat sekaligus |

Aturan praktis: jangan memuat semua transaksi ke memori hanya untuk menjumlah; biarkan SQL yang menjumlah.

## 10. Daftar tes untuk lapisan data

- Contoh angka bagian 4 (Tunai/BCA) memberi 1.000.000 / 300.000 / total 1.300.000.
- Transfer tidak mengubah Total Kekayaan.
- Batas kuartal (bagian 5.1) termasuk tahun kabisat dan dua zona waktu.
- Seed dijalankan dua kali tidak menggandakan kategori.
- Nama kategori kembar (beda huruf besar-kecil) ditolak.
- Wallet dengan saldo ≠ 0 tidak bisa diarsipkan.
- Hapus kategori terpakai → dipindah atau diarsipkan sesuai pilihan.
- Migrasi dari versi N ke N+1 mempertahankan data (`MigrationTestHelper`).
- Berkas database mentah tidak mengandung teks polos (mis. nama wallet) — tes instrumented.
