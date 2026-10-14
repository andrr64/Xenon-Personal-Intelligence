# Smart Money — System Design

> Status: draf rencana v1 · Pembuat: Derza Andreas · Target rilis: 1.0.0
> Platform: Android (Kotlin, Jetpack Compose, Material 3), minSdk 29, targetSdk 36
>
> **Dokumen ini adalah rencana dan alasan.** Rincian cara membangunnya ada di [architecture/00-baca-ini-dulu.md](architecture/00-baca-ini-dulu.md) dan catatan keputusan di [adr/](adr/README.md). Jika ada perbedaan, dokumen arsitektur dan ADR yang menang (contoh: nama tabel jamak `transactions`, Kode Pemulihan 160-bit, restore dalam satu transaksi database).

---

## 1. Ringkasan & keputusan utama

Smart Money adalah aplikasi manajemen keuangan pribadi yang **offline-first**: semua data tersimpan di perangkat (Room di atas SQLite yang **terenkripsi AES-256**, dengan PIN opsional). Fitur AI bersifat **BYOK (Bring Your Own Key)**: pengguna memasukkan satu atau lebih API key sendiri untuk satu provider aktif (dengan base URL kustom opsional), dan aplikasi memanggil provider (Gemini, OpenAI, Claude, OpenRouter) langsung dari perangkat; bila satu key kena limit, aplikasi otomatis pindah ke key berikutnya. Tidak ada backend milik kita.

| # | Keputusan | Alasan singkat |
|---|-----------|----------------|
| D1 | Local-only, tanpa backend | Tim 1 orang, data sensitif, biaya server nol |
| D2 | **SQLite** lewat Room (engine SQLCipher, yaitu SQLite + enkripsi AES-256) sebagai source of truth | Query agregasi (kuartal, total) murah, reaktif via `Flow` |
| D3 | MVVM + Unidirectional Data Flow, 3 layer (ui / domain / data), single module | Cukup untuk skala ini; modularisasi nanti jika perlu |
| D4 | Uang disimpan sebagai `Long` (satuan terkecil, mis. rupiah) | Hindari error floating point |
| D5 | Saldo wallet **diturunkan** (saldo awal + Σ transaksi), tidak disimpan | Tidak ada risiko saldo tidak sinkron |
| D6 | AI lewat satu interface `AiProvider` + 4 adapter | Tambah provider tanpa menyentuh fitur |
| D7 | API key disimpan di dalam database terenkripsi (bukan penyimpanan terpisah) dan dikeluarkan dari backup | Kunci adalah aset paling sensitif; satu mekanisme enkripsi lebih mudah diaudit |
| D11 | **Seluruh database selalu terenkripsi** (SQLCipher, AES-256) dengan DEK acak 256-bit; kunci pembungkus DEK dihasilkan dari **PIN lewat Argon2id dicampur "pepper" Keystore perangkat** (lihat 6.2) | Mengaktifkan/mengganti/mematikan PIN cukup membungkus ulang kunci, tanpa menulis ulang database |
| D12 | API key disimpan sebagai **pool terurut dalam satu provider aktif** (provider dapat diganti di Setting) dengan failover otomatis saat kena limit (lihat 7.5) | Ketahanan terhadap rate limit/kuota; data AI hanya ke satu pihak pada satu waktu |
| D13 | Backup = berkas **logis (JSON) hasil dekripsi**, lalu opsional dienkripsi AEAD AES-256-GCM dengan kunci dari **Argon2id(kata sandi cadangan atau Kode Pemulihan acak)** (lihat 6.3) | Portabel lintas perangkat, tidak terikat Keystore/SQLCipher |
| D14 | Kategori dinamis: bawaan + kustom, ikon dari katalog bawaan aplikasi dengan kunci stabil (lihat 4.1, 4.2) | Fleksibel tanpa mengunggah gambar; aman bila katalog berubah |
| D8 | Grafik digambar sendiri dengan Compose Canvas pada v1 | Hanya 2–3 jenis grafik; hindari dependensi baru |
| D9 | Manual DI (`AppContainer`) pada v1, bukan Hilt | Mengurangi jumlah plugin KSP/kapt di AGP 9 |
| D10 | UI memakai **Material Design 3** (Material You) dari Google via `androidx.compose.material3` | Sudah ada di proyek; komponen, tema, dan pola navigasi standar (lihat bagian 5.1) |

---

## 2. Persyaratan

### 2.1 Fungsional (dari gambaran umum)

**Alur awal**
- Splash screen → halaman perkenalan "Hola, amigo" → halaman fitur-fitur (pager) → inisialisasi database (buat wallet pertama + kategori bawaan) → masuk Main Program.
- Peluncuran berikutnya: splash → (jika PIN aktif: layar Kunci) → langsung Main Program (flag `onboardingDone`).

**Main Program** (bottom navigation, 5 tab)
1. **Dashboard** — Total Kekayaan; Pemasukan Q1–Q4 untuk tahun terpilih (default tahun ini, bisa ganti tahun); Pengeluaran Q1–Q4 (sama); daftar transaksi terbaru.
2. **Wallets** — Total Kekayaan; tombol aksi (tambah transaksi, tambah wallet); ringkasan pemasukan/pengeluaran; daftar wallet. Tap wallet → **Detail Wallet** (transaksi wallet itu, pemasukan/pengeluaran, tombol aksi).
3. **Transactions** — statistik penting dalam bentuk grafik dan ringkasan; tombol tambah transaksi; daftar semua transaksi.
4. **Setting** — berisi:
   - **Keamanan:** aktifkan/ubah/matikan PIN (enkripsi AES-256 berbasis PIN), kunci otomatis (batas waktu), kunci layar dari screenshot.
   - **Kategori:** kelola kategori pemasukan/pengeluaran (bawaan + kustom), masing-masing dengan ikon (dari katalog bawaan aplikasi) dan warna yang dapat diubah.
   - **AI:** satu **provider aktif** (dapat diganti kapan saja di sini), lalu daftar API key (array) milik provider itu dengan base URL kustom opsional, urutan prioritas, dan status; failover otomatis antar key saat kena limit; tombol **Tes** di setiap key. Pada 1.0.0 belum ada fitur AI pemakai: tujuannya memastikan koneksi ke API berfungsi.
   - **Data:** **Backup** dan **Restore** (data didekripsi lebih dulu, lalu pengguna ditanya mau dienkripsi dengan kata sandi cadangan / Kode Pemulihan atau tidak), reset aplikasi.
   - **Lainnya:** bagian yang belum jadi tetap menampilkan "Still under development".
5. **About** — "Smart Money", versi 1.0.0, pembuat Derza Andreas.

**AI (API key)** — Provider: Gemini, OpenAI, Claude, OpenRouter (satu provider aktif pada satu waktu). Lihat bagian 7.

### 2.2 Non-fungsional

| Aspek | Target |
|-------|--------|
| Kinerja | Dashboard tampil < 300 ms pada 10.000 transaksi; scroll 60 fps |
| Ketersediaan | Semua fitur non-AI bekerja 100% offline |
| Keamanan | Seluruh data (termasuk API key) terenkripsi AES-256 at-rest; PIN opsional; API key tidak pernah di-log dan tidak ikut backup; hanya HTTPS |
| Privasi | Data ke provider AI hanya atas aksi eksplisit pengguna, minimal dan teragregasi bila memungkinkan |
| Akurasi | Tidak ada pembulatan uang; total selalu konsisten dengan transaksi |
| Biaya | Rp0 infrastruktur; biaya AI ditanggung pengguna (BYOK) |

### 2.3 Batasan
- Satu developer, template Android Studio masih kosong (hanya `MainActivity` + `Greeting`).
- AGP 9.1.1 dengan Kotlin bawaan 2.2.10 (lihat risiko KSP di bagian 10).
- Bukan git repository saat ini — disarankan `git init` sebelum mulai coding.

### 2.4 Asumsi (koreksi bila salah)
- A1: Satu mata uang (IDR), format `id-ID`. Multi-currency di luar v1.
- A2: Transfer antar-wallet termasuk v1 (**dikonfirmasi**), tidak dihitung sebagai pemasukan/pengeluaran.
- A3: Kuartal berbasis kalender (Q1 = Jan–Mar, dst.), zona waktu perangkat.
- A4: Bahasa UI Indonesia (greeting "Hola, amigo" dipertahankan sebagai gaya brand).
- A5: Satu pengguna, tanpa login/akun.

---

## 3. Desain tingkat tinggi

### 3.1 Arsitektur layer

```
┌──────────────────────────── UI (Jetpack Compose) ───────────────────────────┐
│  Splash/Onboarding │ Dashboard │ Wallets+Detail │ Transactions │ Setting │ About │
│            └── Screen (stateless) ◄── UiState ◄── ViewModel (StateFlow) ──┐ │
└────────────────────────────────────────────────────────────────────────────┼─┘
                                            events (aksi pengguna) ────────►│
┌────────────────────────── Domain (Kotlin murni, tanpa Android) ───────────┼─┐
│  Use cases: ObserveNetWorth, ObserveQuarterlySummary, AddTransaction,     │ │
│             TransferBetweenWallets, ObserveStats, InitializeApp,          │ │
│             AskAiAboutFinances, ParseTransactionFromText                  │ │
│  Models: Money, Wallet, Transaction, Category, QuarterSummary, Period     │ │
│  Interface: WalletRepository, TransactionRepository, AiProvider,          │ │
│             CredentialPool, AppLock, KeyVault                             │ │
└───────────────────────────────────┬────────────────────────────────────────┘
┌──────────────────────────── Data ─┴────────────────────────────────────────┐
│  Room + SQLCipher (AppDatabase, DAO, tabel ai_credential)                  │
│  DataStore (prefs non-rahasia: onboarding, tahun, auto-lock)               │
│  KeyVault (Argon2id + pepper Keystore + HKDF + AES-GCM: bungkus/buka DEK)  │
│  AI adapters (OkHttp + kotlinx.serialization) + FailoverExecutor           │
└─────────────────────────────────────────────────────────────────────────────┘
```

Aturan dependensi: `ui → domain ← data`. Domain tidak mengenal Room, Compose, maupun HTTP.

### 3.2 Struktur paket (package-by-feature di dalam layer)

```
com.andreas.experimental.dumfuck   (→ rename ke com.andreas.smartmoney, lihat bagian 10)
├── SmartMoneyApp.kt               Application + AppContainer (manual DI)
├── MainActivity.kt                satu Activity, memasang NavHost
├── navigation/                    Route (type-safe), AppNavHost, BottomBar
├── core/        money/ time/ ui/ (tema, komponen bersama: AmountText, EmptyState, ChartCanvas)
├── data/
│   ├── db/      AppDatabase, entity, dao, converter, seed
│   ├── repo/    *RepositoryImpl
│   ├── prefs/   AppPreferences (DataStore)
│   ├── backup/  BackupCodec (JSON ⇄ model), BackupCrypto (Argon2id + Tink streaming AEAD), RestoreApplier (atomik)
│   ├── crypto/  KeyVault (Argon2id, Keystore HMAC, HKDF, AES-GCM), PinPolicy, DekHolder (DEK di memori), AppLock
│   └── ai/      OpenAiCompatibleClient, AnthropicClient, GeminiClient, ProviderRegistry,
│                CredentialPool, FailoverExecutor, ErrorClassifier
├── domain/      model/ repo/ usecase/
└── feature/
    ├── onboarding/   splash, intro, features, setup
    ├── dashboard/    wallets/ (list + detail)   transactions/ (list + stats + form)
    ├── lock/         layar PIN, throttling, gerbang AppLock
    ├── settings/     security/ (PIN)   categories/ (kelola + IconCatalog)
    │                 ai/ (provider aktif, pool kredensial, tombol Tes)   data/ (backup/restore)
    └── about/
```

### 3.3 Navigasi

```
Splash ──(onboardingDone?)──► false ─► Intro("Hola, amigo") ─► Features(pager) ─► Setup ─┐
                          └─► true ─► (PIN aktif?) ─► ya ─► Lock ─(PIN benar)────────────┤
                                                  └─► tidak (DEK dibuka via Keystore) ───┤
                                                                                         ▼
                                   MainScaffold  [Dashboard | Wallets | Transactions | Setting | About]
                                                       │              │
                                                       │              └─► WalletDetail(walletId)
                                                       └────────────────► TransactionForm(txId?, walletId?)  (modal/sheet)

Setting ─► Security (PIN) · Kategori (daftar ─► CategoryEditor) · AI (provider aktif, daftar kredensial ─► CredentialForm) · Data (Backup / Restore)
Kapan pun: app ke background > batas auto-lock ─► DB ditutup, DEK dihapus dari memori ─► Lock (back stack dibersihkan)
```

- Navigation Compose dengan rute type-safe (`@Serializable` object/data class).
- Splash: gunakan `androidx.core:core-splashscreen` untuk splash sistem (menghindari flash putih), lalu keputusan rute dibuat setelah flag `onboardingDone` terbaca dari DataStore. Splash tidak boleh menunggu lebih lama dari yang dibutuhkan I/O.
- Tab tidak menyimpan back stack saling bergantung (`saveState`/`restoreState`), seperti pola bottom bar Material.
- 5 tab masih dalam batas M3 NavigationBar (3–5). Alternatif jika terasa sesak: pindahkan About ke dalam Setting sebagai satu baris (tetap memenuhi isi halaman About).

### 3.4 Alur data (contoh: Dashboard)

```
Room Flow<List<Wallet+saldo>> ─┐
Room Flow<QuarterTotals>  ─────┼─► Use case (combine) ─► DashboardViewModel ─► StateFlow<DashboardUiState> ─► Compose
DataStore Flow<selectedYear> ──┘                                   ▲
                                              onYearSelected(year) ┘ (event → update state → Flow re-query otomatis)
```

Karena semua dari `Flow`, menambah transaksi di layar mana pun otomatis memperbarui Dashboard, Wallets, dan Transactions tanpa refresh manual.

---

## 4. Model data

### 4.1 ERD

```
┌────────────┐ 1       * ┌──────────────────────────┐ *       1 ┌────────────┐
│  wallet    │◄───────────│       transaction        │──────────►│  category  │
├────────────┤            ├──────────────────────────┤           ├────────────┤
│ id PK      │            │ id PK                    │           │ id PK      │
│ name       │            │ type  INCOME|EXPENSE|    │           │ name       │
│ type       │            │       TRANSFER           │           │ kind       │ (INCOME|EXPENSE)
│ initialBal │ (Long)     │ amount (Long, > 0)       │           │ iconKey    │
│ currency   │ "IDR"      │ walletId FK              │           │ colorHex?  │
│ colorHex   │            │ toWalletId FK? (TRANSFER)│           └────────────┘
│ isArchived │            │ categoryId FK? (null jika│
│ createdAt  │            │   TRANSFER)              │
└────────────┘            │ note                     │
                          │ occurredAt (epoch ms UTC)│
                          │ createdAt, updatedAt     │
                          │ source USER|AI (audit)   │
                          └──────────────────────────┘
```

Kolom tambahan `category`: `systemKey` (unik; terisi untuk kategori bawaan, `null` untuk kustom), `isArchived`, `sortOrder`, `createdAt`. `iconKey` adalah **kunci string stabil** ke `IconCatalog` (mis. `"food"`, `"transport"`), bukan resource ID, agar aman terhadap refactor dan backup lintas versi.

Tabel tambahan `ai_credential` (satu baris per API key; detail di 7.5):

```
┌───────────────────────────────────────────────┐
│ ai_credential                                 │
├───────────────────────────────────────────────┤
│ id PK · label · provider                      │
│ apiKey            (di DB terenkripsi)         │
│ baseUrl?          (null = default provider)   │
│ priority · enabled                            │
│ status ACTIVE|COOLING_DOWN|EXHAUSTED|INVALID  │
│ cooldownUntil? · failCount · lastError? · lastUsedAt? │
└───────────────────────────────────────────────┘
```

Tabel kecil `ai_provider_config` (`provider` PK, `model?`): model dipilih di tingkat **provider**, bukan per key, agar semua key dalam satu pool memakai model yang sama.

Karena seluruh database terenkripsi (6.2), tidak ada penyimpanan rahasia terpisah. DataStore hanya memuat preferensi non-rahasia (onboarding, tahun terpilih, batas auto-lock, provider AI aktif, waktu backup terakhir) dan **metadata pembungkus kunci** (salt, jumlah iterasi, blob DEK terbungkus; bukan rahasia).

### 4.2 Aturan & invarian

- `amount` selalu positif; arah ditentukan `type`. Ini menghindari ambiguitas tanda.
- `TRANSFER`: `walletId` = sumber, `toWalletId` = tujuan, `categoryId = null`. Satu baris, bukan dua, agar tidak bisa terjadi setengah-transfer.
- **Saldo wallet** = `initialBalance + Σ INCOME(walletId) − Σ EXPENSE(walletId) − Σ TRANSFER(walletId) + Σ TRANSFER(toWalletId)`.
- **Total Kekayaan** = Σ saldo semua wallet aktif. Transfer netral terhadap total (terbukti dari rumus; jadikan unit test).
- Hapus wallet: **arsipkan** (`isArchived`) jika punya transaksi; hard delete hanya untuk wallet kosong. Transaksi historis tidak pernah hilang diam-diam.
- `occurredAt` disimpan UTC; pengelompokan kuartal dihitung dengan zona waktu perangkat.
- **Kategori:**
  - Nama unik per `kind` (tanpa membedakan huruf besar/kecil).
  - Kategori bawaan (`systemKey` ≠ null) boleh diubah nama/ikon/warna dan diarsipkan, tetapi tidak dihapus permanen.
  - Kategori kustom boleh dihapus **hanya bila tidak dipakai**. Bila dipakai, pengguna memilih: *pindahkan transaksi ke kategori lain* (satu `kind`) atau *arsipkan*.
  - Kategori terarsip tidak muncul di pemilih tetapi tetap tampil pada transaksi lama dan statistik.
  - `kind` tidak bisa diubah setelah dipakai transaksi.
  - `iconKey` tidak dikenal (mis. dari backup versi lebih baru) ditampilkan dengan ikon generik, tidak error.

### 4.3 Query kunci

Pemasukan/pengeluaran per kuartal untuk satu tahun, satu query (batas kuartal dihitung di Kotlin dengan `java.time`, dikirim sebagai parameter):

```sql
SELECT
  SUM(CASE WHEN type='INCOME'  AND occurredAt >= :q1s AND occurredAt < :q2s THEN amount END) AS incomeQ1,
  SUM(CASE WHEN type='INCOME'  AND occurredAt >= :q2s AND occurredAt < :q3s THEN amount END) AS incomeQ2,
  ...
  SUM(CASE WHEN type='EXPENSE' AND occurredAt >= :q1s AND occurredAt < :q2s THEN amount END) AS expenseQ1,
  ...
FROM transactions
WHERE occurredAt >= :q1s AND occurredAt < :nextYear;
```

Mengapa bukan `strftime`: butuh konversi zona waktu di SQL dan kuartal tidak langsung tersedia. Parameter dari Kotlin lebih mudah diuji.

Daftar tahun untuk dropdown: `SELECT MIN(occurredAt)` → rentang tahun terkecil sampai tahun ini.

**Indeks:** `(occurredAt)`, `(walletId, occurredAt)`, `(toWalletId)`, `(categoryId, occurredAt)`.

### 4.4 Inisialisasi database ("init database")

`InitializeApp` dijalankan sekali di akhir onboarding:
0. Buat DEK acak 256-bit, bungkus dengan kunci Keystore, simpan; baru kemudian buat file database terenkripsi memakai DEK itu (6.2). PIN bersifat opsional dan dapat diaktifkan nanti di Setting.

Lalu, dalam satu transaksi Room:
1. Seed kategori bawaan beserta ikon bawaannya dan `systemKey` tetap, mis. pengeluaran: Makan, Transport, Belanja, Tagihan, Hiburan, Kesehatan, Pendidikan, Lainnya; pemasukan: Gaji, Bonus, Hadiah, Lainnya.
2. Buat wallet pertama dari input pengguna (nama, tipe, saldo awal) — atau "Tunai" bawaan jika dilewati.
3. Set `onboardingDone = true` **setelah** commit sukses. Jika proses mati di tengah, onboarding diulang dengan aman (idempoten: seed memakai ID tetap).

Migrasi: `exportSchema = true`, tulis `Migration` eksplisit untuk setiap perubahan skema, dan jangan pernah `fallbackToDestructiveMigration()` — data keuangan tidak boleh hilang diam-diam.

---

## 5. Desain layar

| Layar | UiState inti | Aksi utama |
|-------|--------------|------------|
| Splash | `isReady`, `startRoute` | — |
| Intro "Hola, amigo" | — | Lanjut |
| Fitur-fitur | halaman pager | Lewati / Lanjut |
| Setup | form wallet pertama | Selesai → `InitializeApp` |
| Dashboard | `netWorth`, `year`, `availableYears`, `incomeByQuarter[4]`, `expenseByQuarter[4]`, `recent: List<Tx>` | Ganti tahun, tap transaksi, FAB tambah |
| Wallets | `netWorth`, `totalIncome`, `totalExpense`, `wallets` | Tambah transaksi, tambah wallet, tap wallet |
| Wallet Detail | `wallet`, `balance`, `income`, `expense`, `transactions` | Tambah transaksi, edit/arsip wallet |
| Transactions | `summary`, `charts`, `list`, `filter` | Tambah, filter (periode/kategori/wallet), edit/hapus |
| Lock | `attemptsLeft`, `lockedUntil`, `error` | Masukkan PIN, (biometrik: nanti) |
| Setting | `pinEnabled`, `autoLockMinutes`, `activeProvider`, `lastBackupAt` | Buka Keamanan / Kategori / AI / Data; baris lain "Still under development" |
| Setting › Kategori | `expenseCategories`, `incomeCategories` (nama, ikon, warna, terarsip?, jumlah transaksi) | Tambah/ubah/arsipkan/hapus; bottom sheet editor dengan nama, `LazyVerticalGrid` pemilih ikon, deretan `FilterChip` warna |
| Setting › Keamanan | `pinEnabled`, `autoLock`, `secureScreen` | Aktifkan/ubah/matikan PIN, atur auto-lock |
| Setting › AI | `activeProvider`, `model`, `credentials: List<CredentialUi>` (label, status, sisa cooldown, `testState`), `lastEvents` | Ganti provider aktif, pilih model, tambah/edit/hapus key, reorder, enable/disable, **Tes** per key |
| Setting › Data | `backupState`, `restoreState` (pilih berkas → PIN → pratinjau → konfirmasi → proses) | Backup, Restore, reset aplikasi |
| About | konstanta | — |

**Statistik di Transactions** (diusulkan; sesuaikan):
- Summary: total pemasukan, pengeluaran, selisih (arus kas bersih), rata-rata pengeluaran harian, transaksi terbesar, jumlah transaksi.
- Grafik: (1) bar chart pemasukan vs pengeluaran per bulan/kuartal, (2) donut/horizontal bar pengeluaran per kategori, (3) garis tren saldo (opsional).

**Kategori & ikon:** `IconCatalog` berisi ± 40–60 ikon vektor bawaan aplikasi (drawable Material Symbols terpilih, dipetakan dari `iconKey` string); tidak ada unggah gambar. Pemilih kategori di form transaksi menampilkan ikon + nama dan punya aksi "+ Kategori baru" langsung di tempat. Warna kategori default diturunkan dari `colorScheme` (agar ikut dynamic color); warna kustom dipilih dari palet terbatas yang sudah lolos kontras.

**Hapus transaksi**: dengan Snackbar "Urungkan" (undo) — konfirmasi dialog tidak perlu untuk operasi yang bisa dibatalkan.

**Aksesibilitas:** grafik wajib punya `contentDescription`/tabel ringkasan teks karena Canvas tidak terbaca TalkBack secara otomatis.

---

### 5.1 Panduan Material Design 3

**Tema & warna**
- Satu `SmartMoneyTheme` membungkus `MaterialTheme` (color scheme, typography, shapes). Tidak ada warna hard-coded di layar; semua lewat `MaterialTheme.colorScheme.*`.
- **Dynamic color** (Material You) aktif di Android 12+ (`dynamicLightColorScheme`/`dynamicDarkColorScheme`). Karena minSdk 29, sediakan `lightColorScheme`/`darkColorScheme` cadangan dengan warna seed brand (bangun lewat Material Theme Builder) untuk Android 10–11.
- Mode terang/gelap mengikuti sistem.
- Warna semantik uang: pemasukan memakai `tertiary`/hijau, pengeluaran memakai `error`/merah, **selalu disertai tanda (+/−) atau ikon**, bukan hanya warna (aksesibilitas buta warna). Definisikan sebagai ekstensi tema, bukan nilai lepas.
- Typography: skala M3 (`displaySmall` untuk Total Kekayaan, `titleMedium` judul kartu, `bodyMedium` isi, `labelSmall` keterangan). Font default Roboto/sistem; font kustom opsional.

**Komponen per layar**

| Kebutuhan | Komponen Material 3 |
|-----------|---------------------|
| Kerangka layar | `Scaffold` + `TopAppBar` (`CenterAlignedTopAppBar`/`LargeTopAppBar` dengan `enterAlwaysScrollBehavior`) |
| 5 tab utama | `NavigationBar` + `NavigationBarItem` (ikon terisi saat terpilih) |
| Tambah transaksi | `FloatingActionButton` / `ExtendedFloatingActionButton` (mengecil saat scroll); form di `ModalBottomSheet` atau layar penuh |
| Total Kekayaan, kartu wallet | `ElevatedCard` / `FilledTonalCard` |
| Pilih tahun (Dashboard) | `ExposedDropdownMenuBox` atau `FilterChip`/`SingleChoiceSegmentedButtonRow` |
| Q1–Q4 | `Row` dengan 4 kartu kecil, atau `SecondaryTabRow` bila ingin per-kuartal |
| Filter transaksi | `FilterChip` + `ModalBottomSheet` |
| Daftar transaksi | `LazyColumn` dengan `ListItem` (leading ikon kategori, trailing nominal) |
| Hapus + undo | `SnackbarHost` dengan action "Urungkan" |
| Form | `OutlinedTextField`, `DatePicker`/`DatePickerDialog`, `ExposedDropdownMenu` |
| Onboarding fitur | `HorizontalPager` + indikator titik, `Button` / `TextButton` |
| Placeholder & kosong | `EmptyState` bersama (ikon + teks + aksi) |
| About | `ListItem`, `Icon` aplikasi, teks versi |

**Perilaku & kualitas**
- Edge-to-edge (`enableEdgeToEdge()`) dengan `WindowInsets` ditangani `Scaffold`; dukung gestur back prediktif (`android:enableOnBackInvokedCallback="true"`).
- Ikon: `material-icons-core` + ikon terpilih (hindari `material-icons-extended` penuh karena besar; atau pakai Material Symbols sebagai vektor drawable).
- Layar besar: gunakan `WindowSizeClass`; pada Expanded ganti `NavigationBar` dengan `NavigationRail` (opsional via `NavigationSuiteScaffold` dari `material3-adaptive-navigation-suite`). Ditandai sebagai peningkatan setelah M6, bukan blocker 1.0.0.
- Sentuh minimal 48dp, kontras mengikuti color scheme M3, grafik Canvas memakai warna dari `colorScheme` (bukan palet sendiri) agar ikut dynamic color dan mode gelap.
- Gerak: gunakan transisi bawaan M3 (fade-through antar tab, shared axis untuk push detail wallet).
- Pratinjau: setiap komponen punya `@Preview` terang & gelap.

**Tema XML:** tetap hanya tema window tanpa action bar (sesuai `CLAUDE.md`); seluruh styling di Compose.

---

## 6. Uang, waktu, dan keamanan data

### 6.1 Penanganan uang & waktu (kesalahan yang paling sering terjadi)

- `@JvmInline value class Money(val minor: Long)`; operasi tambah/kurang eksplisit, tidak ada `Double`.
- Format hanya di lapisan UI memakai `NumberFormat`/`Locale("id","ID")`.
- Input pengguna di-parse ke `Long` dari string (hapus pemisah ribuan), tolak nilai ≤ 0 dan melebihi batas wajar (cegah overflow).
- Waktu: simpan epoch ms UTC; konversi ke `LocalDate` dengan `ZoneId.systemDefault()` hanya saat tampil/agregasi. Pengguna yang pindah zona waktu tidak mengubah data, hanya cara pengelompokan.

### 6.2 Enkripsi data (AES-256) dengan PIN / kata sandi

**Database yang dipakai:** SQLite, diakses lewat **Room**, dengan engine **SQLCipher** (fork SQLite yang mengenkripsi seluruh berkas). SQL-nya tetap SQLite biasa (`SUM`, `CASE WHEN`, indeks, `@Transaction`), sehingga query kuartal di 4.3 tidak berubah. SQLCipher 4 mengenkripsi tiap halaman dengan AES-256 (mode CBC) ditambah HMAC-SHA512 per halaman (encrypt-then-MAC), jadi berkas yang diubah orang lain terdeteksi, bukan hanya tidak terbaca.

**Keputusan:** database **selalu terenkripsi sejak instalasi pertama**. PIN adalah faktor tambahan yang dapat dinyalakan/dimatikan di Setting. Mengubah database polos menjadi terenkripsi belakangan memerlukan penyalinan penuh yang berisiko gagal di tengah jalan; dengan desain ini, menyalakan/mengganti/mematikan PIN hanya membungkus ulang satu kunci kecil (cepat, atomik).

**Yang dienkripsi:** seluruh database (wallet, transaksi, kategori, API key). Enkripsi per-kolom ditolak karena merusak `SUM`/filter/indeks di SQL.

**Model ancaman (apa yang dilindungi, apa yang tidak)**

| # | Ancaman | Perlindungan |
|---|---------|--------------|
| T1 | Ponsel hilang/dicuri, data diambil dari penyimpanan | Database terenkripsi; kunci butuh Keystore perangkat **dan** PIN |
| T2 | Penyerang punya salinan berkas (adb backup, cloud, forensik) tetapi **tanpa perangkat** | Auto Backup dimatikan; tanpa "pepper" Keystore, berkas tidak dapat dibuka berapa pun panjang PIN-nya |
| T3 | Aplikasi lain tanpa root | Sandbox Android, `FLAG_SECURE`, tidak ada ekspor komponen |
| T4 | Orang yang memegang ponsel terbuka dan menebak PIN | Throttling bertingkat + auto-lock |
| T5 | **Perangkat di-root / proses disuntik** | **Di luar jaminan.** Hanya PIN yang panjang/kata sandi yang membantu (lihat tabel di bawah) |

**Hierarki kunci (versi aman)**

```
 PIN / kata sandi ──Argon2id(salt, m, t, p)──► S   (32 B, memory-hard)
 Keystore: kunci HMAC non-exportable (StrongBox bila ada, jika tidak TEE)
           ──HMAC-SHA256(salt ‖ "pepper")──► P     (32 B, hanya bisa dihitung di perangkat ini)
 KEK = HKDF-SHA256(ikm = S ‖ P, salt, info = "smartmoney/kek/v1")          ← kedua faktor wajib
 DEK (256-bit acak, SecureRandom) ──AES-256-GCM(KEK, IV 12 B acak, AAD = versi‖id)──► W   (disimpan di DataStore)

 Buka kunci:  PIN → S ; Keystore → P ; KEK ; W → DEK ──(raw key x'<64 hex>')──► SQLCipher membuka DB
 Tanpa PIN:   S = kosong,  KEK = HKDF(P)   (terbuka otomatis saat app mulai; data tetap terenkripsi at-rest)
```

Dibanding rancangan sebelumnya (PBKDF2 + pembungkusan bertingkat), ini lebih kuat dan lebih sederhana:
- **Argon2id** (memory-hard) menggantikan PBKDF2: tebakan massal di GPU/ASIC jauh lebih mahal karena tiap tebakan butuh puluhan MiB memori.
- **Pepper Keystore dicampur lewat HKDF**, bukan dibungkus berlapis: tanpa perangkat, KEK tidak dapat dihitung; tanpa PIN, KEK juga tidak dapat dihitung. Satu pembungkus saja, satu titik kegagalan.
- Tidak ada "verifier PIN" yang disimpan; PIN benar atau salah hanya diketahui dari **tag GCM** pada `W` (tidak ada hash yang bisa diserang terpisah).
- Kunci turunan dipisahkan dengan label HKDF (`info`), sehingga kunci yang sama tidak dipakai untuk dua tujuan.

| Elemen | Pilihan | Catatan |
|--------|---------|---------|
| DEK | 256-bit acak, dibuat sekali di `InitializeApp` | Tidak pernah ditulis polos ke disk; di memori hanya saat tidak terkunci |
| KDF | **Argon2id**, salt 16 B acak; awal: m = 64 MiB, t = 3, p = 1, **dikalibrasi** di perangkat (≈ 0,3–0,6 s) | Parameter + versi disimpan bersama `W`. Minimum m = 32 MiB pada perangkat berRAM kecil. Dipilih di spike M0: `argon2kt` 1.6.0 (native), sekitar 0,4 detik per turunan (lihat ADR-003). Cadangan jika bermasalah: PBKDF2-HMAC-SHA256 ≥ 600.000 iterasi (id KDF di header membuat ini dapat diganti) |
| Pepper | `HMAC-SHA256` dengan kunci Keystore non-exportable | Memerlukan Keystore perangkat yang sama; hilang bila reset pabrik → pulihkan dari backup |
| Pembungkus DEK | AES-256-GCM (`javax.crypto`), IV acak 12 B per operasi | Bungkus ulang memakai salt baru setiap PIN diubah |
| Enkripsi DB | `net.zetetic:sqlcipher-android`, `SupportOpenHelperFactory`, DEK sebagai raw key | Raw key melewati KDF internal SQLCipher agar tidak ada KDF ganda. **Verifikasi di spike M0** |
| Pustaka | `argon2kt` (Argon2id), `javax.crypto` (AES-GCM, HKDF di atas HMAC), Android Keystore, Tink (AEAD streaming untuk backup, M7) | Tidak menulis format enkripsi sendiri |

**Kebijakan PIN aplikasi** (menggantikan "tepat 6 digit")
- Mode angka **6–12 digit** (minimum 6, sesuai permintaan awal) atau mode **kata sandi** (≥ 8 karakter). UI menyarankan ≥ 8 digit dan menampilkan meter kekuatan.
- Tolak PIN umum: pengulangan (`000000`, `111111`), urutan (`123456`, `654321`), pola mudah, dan daftar PIN terpopuler (blocklist kecil yang dibundel).
- Field PIN: tipe password, tanpa autofill, `IME_FLAG_NO_PERSONALIZED_LEARNING`, tidak pernah di-log, disimpan sebagai `CharArray`/`ByteArray` yang dinolkan setelah dipakai.

**Seberapa kuat tergantung panjang PIN (jujur):** pepper memaksa penyerang tanpa root ke jalur di dalam perangkat (T2 aman untuk panjang PIN berapa pun). Namun penyerang **dengan root** dapat meminta Keystore menghitung `P` sekali, lalu menebak `S` secara offline. Argon2id membuat tiap tebakan mahal, tetapi 10⁶ kemungkinan (6 digit) tetap terjangkau bagi penyerang yang berdedikasi. Aturan praktisnya:

| Rahasia | Ruang tebakan | Kesimpulan terhadap penyerang ber-root |
|---------|---------------|----------------------------------------|
| 6 digit | 10⁶ | Lemah; hanya bergantung pada Argon2id |
| 8 digit | 10⁸ | Jauh lebih baik, masih bukan jaminan |
| Kata sandi ≥ 10 karakter acak / frasa ≥ 4 kata | ≥ 10¹⁵ | Praktis tidak dapat ditebak |

Karena itu enkripsi ini harus digambarkan sebagai **"melindungi data diam di ponsel yang hilang/dicuri"**, bukan "kebal terhadap perangkat yang sudah dibobol". Opsi yang menaikkan batas ini (di backlog, **bukan** default karena risiko terkunci permanen): *Mode Maksimum*, yaitu kunci pepper dibuat dengan `setUserAuthenticationRequired(true)` sehingga tiap pembukaan menuntut kunci layar/biometrik perangkat yang dijaga perangkat keras; konsekuensinya data tidak terbuka bila kunci layar dihapus atau biometrik berubah, jadi backup menjadi wajib.

**Siklus hidup PIN**
- **Aktifkan:** input dua kali → kebijakan di atas → DEK (sudah di memori) dibungkus ulang dengan salt baru → simpan `W` baru secara atomik. Peringatan jelas: *PIN hilang = data tidak dapat dipulihkan.* Ajak langsung membuat backup.
- **Ubah / matikan:** wajib verifikasi PIN lama; bungkus ulang dengan salt baru (ubah) atau dengan `S` kosong (matikan).
- **Lupa PIN:** tidak ada backdoor. Satu-satunya jalan: *Reset aplikasi* (menghapus database dan kunci) lalu *Restore* dari berkas cadangan (6.3).
- **Throttling bertingkat:** gagal ke-5 → tunda 30 dtk, lalu berlipat dua tiap kegagalan, maksimum 1 jam. Waktu tunda memakai `elapsedRealtime` **dan** jam dinding (diambil yang lebih besar) agar memutar jam tidak memotong hukuman; penghitung dipersist. Tidak ada auto-wipe default (terlalu berbahaya).
- **Auto-lock:** aplikasi ke background lebih lama dari batas (segera / 1 / 5 / 15 menit; default 1) → tutup database, nolkan array DEK/`S`/`P`/`KEK` (`fill(0)`), navigasi ke Lock dan bersihkan back stack. `FLAG_SECURE` aktif saat PIN menyala (mencegah screenshot dan thumbnail Recent Apps).
- **Biometrik (backlog):** kunci Keystore terpisah dengan `setUserAuthenticationRequired(true)` membungkus salinan DEK untuk buka cepat; PIN tetap menjadi cadangan.

**Kebersihan manifest dan memori**
- `android:allowBackup="false"` dan `dataExtractionRules` yang mengecualikan semua berkas data (adb backup dan cloud backup tertutup).
- DEK/KEK hanya di `ByteArray`, tidak masuk `SavedStateHandle`, log, `toString`, atau crash report.
- Semua acak dari `SecureRandom`; IV GCM tidak pernah dipakai ulang dengan kunci yang sama.
- Build rilis: R8 aktif, `android:debuggable=false`, tanpa logging kripto.

**Dampak pada arsitektur**
- `AppDatabase` dibuat *lazy* setelah DEK tersedia. `AppLock` (`Locked`/`Unlocked`) menjadi gerbang: grafik Main hanya dipasang saat `Unlocked`, sehingga tidak ada ViewModel/Repository yang menyentuh database terkunci. Saat kembali ke `Locked`, grafik Main dilepas agar semua `Flow` berhenti sebelum database ditutup.
- Kegagalan membuka database (file rusak, DEK tidak cocok) ditangani sebagai layar error khusus dengan opsi Restore/Reset, bukan crash.

**Dampak pada backup (penting):** karena `P` terikat Keystore perangkat, berkas database tidak dapat dibuka di perangkat baru. Jalur pindah/pemulihan data adalah fitur **Backup/Restore** buatan sendiri (6.3), yang menjadi syarat rilis 1.0.0 (M7).

**Biaya:** SQLCipher menambah ± 3–5 MB per ABI dan overhead kinerja ringan; harus memakai versi yang mendukung halaman memori 16 KB; lisensi BSD-style sehingga atribusi ditampilkan di About. Argon2id menambah satu pustaka (native atau Java) dan ± 0,3–0,6 s waktu buka kunci (hanya saat membuka, bukan tiap query).

### 6.3 Backup & Restore

**Prinsip:** cadangan adalah berkas **logis dan portabel** (JSON berversi) yang dibuat dari data yang sudah **didekripsi**, bukan salinan berkas database. Dengan begitu cadangan tidak terikat Keystore, DEK, ataupun SQLCipher, sehingga dapat dipulihkan di perangkat baru. Setelah didekripsi, pengguna **ditanya apakah cadangan mau dienkripsi**; bila ya, memakai **rahasia khusus cadangan** yang terpisah dari PIN aplikasi.

**Rahasia cadangan (diperkuat dari "PIN 6 digit")**

Berkas cadangan keluar dari perangkat dan tidak dilindungi Keystore maupun throttling, jadi **kekuatan seluruhnya bergantung pada rahasia yang dipilih**. PIN 6 digit (10⁶ kemungkinan) tidak memadai untuk ini, sehingga pengguna diberi dua pilihan:

| Pilihan | Bentuk | Kekuatan |
|---------|--------|----------|
| **Kata sandi cadangan** | ≥ 10 karakter atau frasa ≥ 4 kata, dengan meter kekuatan; kata sandi angka-saja ditolak | Kuat bila dipilih baik |
| **Kode Pemulihan acak** *(disarankan)* | 160-bit acak dibuat aplikasi, ditampilkan sekali dalam 8 kelompok × 4 karakter (mis. `K7QF-…`), pengguna wajib mengetik ulang sebagian untuk memastikan sudah menyimpannya | Kuat tanpa bergantung pada kualitas pilihan pengguna |

Pengguna tetap memakai PIN aplikasi untuk membuka aplikasi; PIN 6 digit hanya tidak dipakai sebagai kunci berkas yang keluar dari perangkat.

**Alur Backup**

```
Setting › Data › Backup
 1. Bila PIN aplikasi aktif → verifikasi PIN dulu (re-autentikasi)
 2. Baca seluruh data dari DB terenkripsi → serialisasi JSON (wallet, kategori+ikon+warna, transaksi)
 3. Dialog: "Enkripsi cadangan?"
      ├─ Ya  → pilih: Kata sandi cadangan (2×) ATAU Kode Pemulihan acak
      │          Argon2id(rahasia, salt) → 32 B → Tink AES256_GCM_HKDF streaming (AEAD berblok) atas gzip(JSON)
      │          opsi (hanya jalur ini): "Sertakan API key" (default mati)  → berkas  *.smbk
      └─ Tidak → peringatan: "Berkas ini berisi seluruh data keuangan dan dapat dibaca siapa pun" → konfirmasi
                 → berkas  *.json   (API key TIDAK pernah disertakan)
 4. Simpan lewat Storage Access Framework (CreateDocument, tanpa izin penyimpanan) atau share sheet
 5. Catat waktu backup terakhir (DataStore) untuk pengingat
```

Rahasia cadangan tidak pernah disimpan; ia hanya hidup di memori selama proses enkripsi/dekripsi, lalu dinolkan. Peringatan wajib: *"Tanpa rahasia ini cadangan tidak dapat dibuka siapa pun, termasuk kami."*

**Format berkas**
- Polos: `{"format":"smartmoney-backup","version":1,"createdAt":…,"appVersion":"1.0.0","data":{"wallets":[…],"categories":[…],"transactions":[…],"credentials":[…]?}}`.
- Terenkripsi: header `[magic "SMBK" | versi | id KDF | m | t | p | salt 16 B | jenis rahasia]` lalu aliran AEAD dari Tink (blok 4 KB, dengan nonce dan penomoran blok sehingga **pemotongan, penyusunan ulang, dan pengubahan blok terdeteksi**). Header menjadi *associated data*; mengubahnya membuat dekripsi gagal.
- `version` dan parameter KDF di header memungkinkan format dan KDF ditingkatkan tanpa memutus pemulihan berkas lama; saat restore, parameter KDF dari header dibatasi (mis. m ≤ 256 MiB) agar berkas jahat tidak dapat memaksa penggunaan memori berlebihan.

**Alur Restore**

```
Setting › Data › Restore
 1. Pilih berkas (OpenDocument). Deteksi dari magic bytes: terenkripsi atau JSON polos
 2. Terenkripsi → minta kata sandi / Kode Pemulihan. Tag AEAD gagal ⇒ "Rahasia salah atau berkas rusak"
 3. Validasi (berkas = input tak tepercaya): versi didukung · skema · amount > 0 · semua walletId/categoryId
    merujuk data yang ada · batas ukuran · parameter KDF dalam batas · iconKey tak dikenal → ikon generik
 4. Pratinjau: tanggal backup, jumlah wallet/kategori/transaksi, rentang tanggal, total kekayaan hasil hitung
 5. Konfirmasi: v1 hanya mode "GANTI SEMUA" (data saat ini diganti). Tawarkan "Backup data saat ini dulu"
 6. Terapkan secara atomik dalam SATU transaksi database:
      hapus transaksi → kategori → wallet; masukkan data berkas (ID dipertahankan);
      cek konsistensi (saldo, foreign key) sebelum commit; gagal di langkah mana pun → rollback, data lama utuh
 7. Data hasil restore selalu berada di DB terenkripsi aplikasi.
    Bila PIN aplikasi belum aktif → tawarkan mengaktifkannya
```

**Aturan API key pada backup/restore**
- Cadangan polos tidak pernah membawa API key. Cadangan terenkripsi membawa key hanya jika pengguna mencentang opsinya.
- Key hasil restore dibuat `enabled = false`; base URL-nya ditampilkan dan pengguna harus mengaktifkan lalu menekan **Tes** secara manual. Ini mencegah berkas berbahaya mengarahkan key atau prompt ke host asing secara diam-diam.
- Restore tidak menghapus key yang sudah ada kecuali berkas membawa key dan pengguna memilih menimpa.

**Parameter KDF cadangan:** lebih berat daripada untuk PIN aplikasi (Argon2id m = 64 MiB, t dikalibrasi ke ≈ 1–2 detik), karena tidak ada pepper Keystore. Dengan Kode Pemulihan 160-bit atau kata sandi kuat, ketahanan terhadap tebakan offline praktis tak terbatas; dengan kata sandi yang lemah, ketahanannya turun, itulah sebabnya ada meter kekuatan dan penolakan kata sandi angka-saja.

**Pengingat:** layar Data menampilkan "Terakhir backup N hari lalu"; ajakan backup muncul setelah PIN diaktifkan.


---

## 7. Fitur AI (BYOK)

### 7.1 Di mana fitur AI muncul

Konfigurasi AI (provider aktif, daftar API key, base URL, model, urutan) berada di **Setting › AI**.

**Cakupan 1.0.0: hanya konektivitas.** Pengguna menyimpan key dan memastikan koneksi ke API berfungsi lewat tombol **Tes** di setiap key (7.5). Belum ada fitur AI pemakai di 1.0.0. Backlog berikutnya (urutan prioritas, belum dijadwalkan):

| Fitur AI | Entry point | Risiko | Prioritas |
|----------|-------------|--------|-----------|
| Catat cepat bahasa natural ("makan siang 35rb pakai GoPay") → draf transaksi | FAB di Transactions | Salah parse → **selalu tampilkan draf untuk dikonfirmasi, jangan simpan otomatis** | 1 |
| Insight ringkas bulanan/kuartalan | Tab Transactions | Kirim data keuangan ke pihak ketiga → kirim agregat, bukan baris mentah | 2 |
| Tanya jawab atas data ("kategori mana yang paling naik?") | Layar chat | Biaya token, halusinasi → jawab dari hasil query, bukan dari "ingatan" model | 3 |

### 7.2 Abstraksi provider

```kotlin
interface AiProvider {
    val id: ProviderId                          // GEMINI | OPENAI | CLAUDE | OPENROUTER | CUSTOM_OPENAI
    suspend fun listModels(cred: AiCredential): AiResult<List<ModelInfo>>
    suspend fun complete(request: AiRequest, cred: AiCredential): AiResult<AiResponse>
    fun stream(request: AiRequest, cred: AiCredential): Flow<AiChunk>   // opsional, setelah v1.1
}
// AiCredential membawa apiKey + baseUrl? + model. AiResult memuat error terklasifikasi (7.5), bukan Exception mentah.
```

`AiRequest` bersifat netral-provider: `system`, `messages`, `model`, `maxTokens`, `temperature`, `jsonSchema?`. Setiap adapter menerjemahkan ke format provider.

| Provider | Endpoint dasar | Autentikasi | Catatan |
|----------|----------------|-------------|---------|
| OpenAI | `https://api.openai.com/v1` (chat completions) | `Authorization: Bearer <key>` | Format OpenAI-compatible |
| OpenRouter | `https://openrouter.ai/api/v1` | `Authorization: Bearer <key>` | **Format sama dengan OpenAI** → satu `OpenAiCompatibleClient` dengan base URL berbeda; mendukung ratusan model |
| Claude (Anthropic) | `https://api.anthropic.com/v1/messages` | `x-api-key` + `anthropic-version` | Format berbeda (system terpisah, `content` berupa blok) |
| Gemini | `https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent` | header `x-goog-api-key` | Gunakan header, **bukan** query `?key=` agar kunci tidak bocor ke log/URL |

Jadi hanya **3 implementasi** untuk 4 provider. Dengan **base URL kustom**, `OpenAiCompatibleClient` juga melayani gateway/proxy kompatibel OpenAI (provider kelima `CUSTOM_OPENAI`) tanpa kode tambahan. Verifikasi path, header, dan nama field terhadap dokumentasi resmi terbaru saat implementasi — API ini berubah.

**Daftar model:** jangan hardcode. Ambil lewat `listModels` (tersedia di keempat provider) saat pengguna memasukkan kunci, simpan pilihan model pada baris `ai_credential` terkait, dan sediakan input manual sebagai cadangan. Tombol **"Tes koneksi"** memvalidasi kunci sebelum disimpan.

### 7.3 Alur permintaan

```
UI (konfirmasi pengguna) ─► Use case (bangun prompt, pangkas data) ─► FailoverExecutor ─► CredentialPool.pick()
      ▲                                                                    │                    │
      │                                                                    ▼                    │
      │                                                         AiProvider adapter (HTTPS, timeout 30 s)
      │                                                                    │ sukses / error terklasifikasi
      └─ draf/hasil ◄─ validasi skema JSON ◄─ parse ◄──────────────────────┴─► markSuccess / coolDown / invalidate ─┘
```

Retry dan penggantian key ditangani `FailoverExecutor` (7.5); adapter sendiri **tidak** melakukan retry.

- **Output terstruktur untuk catat cepat:** minta JSON sesuai skema, validasi ketat (jumlah > 0, tanggal valid, kategori ada). Jika gagal, tampilkan form kosong yang terisi sebagian, bukan error mentah.
- **Prompt injection:** isi `note` transaksi dan teks hasil OCR/tempel adalah data tak tepercaya. Jangan pernah menjalankan "aksi" dari output model; model hanya menghasilkan draf yang dilihat pengguna.
- **Error ditampilkan manusiawi:** semua key ditolak → "API key tidak valid, periksa di Setting"; semua kena limit → "Semua key sedang kena limit, coba lagi pukul HH:mm"; offline → "Tidak ada koneksi; fitur lain tetap bisa dipakai".
- Batasi ukuran konteks (maks N transaksi / agregat saja) dan tampilkan perkiraan data yang akan dikirim.

### 7.4 Keamanan API key

- Disimpan di tabel `ai_credential` pada database yang sudah terenkripsi AES-256 (6.2); tidak ada mekanisme enkripsi kedua. Saat aplikasi terkunci, key tidak dapat dibaca. (`EncryptedSharedPreferences` sudah deprecated; jangan dipakai.)
- Jangan pernah: di-log, dimasukkan ke URL, disimpan di `SharedPreferences` polos, atau tampil utuh di UI (maskir `sk-…abcd`; tombol "tampilkan" memerlukan PIN bila aktif).
- Database dan file kunci dikeluarkan dari Auto Backup dan transfer perangkat (`dataExtractionRules`/`fullBackupContent`). Backup buatan sendiri tidak menyertakan API key secara default; opsi menyertakannya hanya tersedia bila cadangan dienkripsi (6.3).
- Interceptor HTTP: redaksi header `Authorization`/`x-api-key`/`x-goog-api-key` di setiap logging; log hanya di build debug.
- Manifest: `INTERNET` permission, `usesCleartextTraffic="false"`.
- Sertakan layar persetujuan sekali: "Data yang Anda pilih akan dikirim ke [provider] memakai kunci Anda."
- **Catatan jujur:** pada perangkat yang di-root, kunci dapat diekstrak. BYOK di klien adalah trade-off yang dapat diterima karena kunci milik pengguna sendiri; sarankan pengguna membuat kunci dengan batas biaya.

### 7.5 Pool API key, base URL kustom, dan failover

**Provider aktif.** Pada satu waktu hanya **satu provider** yang dipakai; pengguna menggantinya di Setting › AI (`activeProvider`). Setiap provider menyimpan daftar key dan modelnya sendiri, jadi berganti provider tidak menghapus key provider lain. Mengganti provider menampilkan konfirmasi: "Mulai sekarang data AI dikirim ke {provider}". Failover hanya terjadi di antara key **milik provider aktif**.

**Model.** Di Setting › AI, pengguna mengelola **daftar terurut** `AiCredential` milik provider aktif:

| Field | Keterangan |
|-------|------------|
| `label` | Nama bebas, mis. "OpenAI pribadi" |
| `provider` | `GEMINI` · `OPENAI` · `CLAUDE` · `OPENROUTER` · `CUSTOM_OPENAI` |
| `apiKey` | Rahasia, di database terenkripsi |
| `baseUrl?` | Opsional; kosong = default provider |
| `priority`, `enabled` | Urutan dan saklar |
| `status`, `cooldownUntil`, `failCount`, `lastError`, `lastUsedAt` | Keadaan runtime, dipersist agar bertahan setelah restart |

Pool **tidak lintas provider** (keputusan Q10): semua key yang dipertimbangkan pada satu permintaan milik provider aktif dan memakai model yang sama (`ai_provider_config.model`, dipilih dari `listModels` atau diketik manual). Manfaatnya: data hanya terkirim ke satu pihak, kemampuan model seragam (output terstruktur, panjang konteks), dan perilaku failover mudah dijelaskan. Desain `AiRequest` yang netral-provider tetap dipertahankan sehingga lintas provider dapat diaktifkan nanti sebagai opsi.

**Base URL kustom — aturan**
- Hanya `https://` (cleartext dimatikan di manifest; target LAN seperti Ollama berbasis `http` di luar cakupan v1).
- Normalisasi: trim spasi, buang `/` di akhir; adapter menambahkan path-nya sendiri (mis. `/chat/completions`).
- Base URL menentukan **ke mana key dikirim**. Karena itu: tampilkan host tujuan saat menyimpan ("Key ini akan dikirim ke `proxy.contoh.com`"), dan base URL **tidak boleh** diisi otomatis oleh restore, output AI, atau deep link.
- Base URL mengikuti *protokol* adapter provider yang dipilih. Gateway yang bukan kompatibel OpenAI (mis. gaya Azure dengan header/path berbeda) tidak didukung v1.

**Strategi pemilihan (v1): prioritas berurutan.** Selalu coba kredensial paling atas yang tersedia; yang di bawah hanya cadangan. (Round-robin untuk membagi beban dapat ditambahkan nanti sebagai opsi.) Kredensial *tersedia* bila milik provider aktif, `enabled`, status bukan `INVALID`/`EXHAUSTED`, dan `cooldownUntil ≤ sekarang`.

**Klasifikasi error → tindakan**

| Kelas | Contoh sinyal | Tindakan | Pindah key? |
|-------|---------------|----------|-------------|
| `RATE_LIMITED` | HTTP 429 (rate limit per menit), `RESOURCE_EXHAUSTED` Gemini, 429 Anthropic | `COOLING_DOWN` sampai `Retry-After` (detik atau tanggal) bila ada, jika tidak 30 dtk → 2 mnt → 10 mnt → 1 jam (reset saat sukses) | Ya |
| `QUOTA_EXHAUSTED` | `insufficient_quota` OpenAI, HTTP 402 / kredit habis OpenRouter, kuota harian Gemini | `EXHAUSTED` selama 6 jam atau sampai pengguna menekan "Tes ulang" | Ya |
| `AUTH_INVALID` | HTTP 401/403 | `INVALID` sampai kunci diedit/tes ulang berhasil; beri tahu pengguna | Ya |
| `TRANSIENT` | HTTP 5xx, 529 (overloaded), timeout server | Ulang **sekali** pada key yang sama (jeda ±500 ms + jitter); bila gagal lagi → `COOLING_DOWN` 30 dtk | Ya |
| `MODEL_NOT_FOUND` | 404 model tidak ada | Kesalahan konfigurasi tingkat provider: tampilkan "Model tidak tersedia, ganti di Setting" | **Tidak** (key lain memakai model yang sama) |
| `NETWORK` | Tidak ada koneksi, DNS gagal | **Jangan** ubah status key; kembalikan "offline" | **Tidak** (jangan menghabiskan pool) |
| `CLIENT_ERROR` | HTTP 400 (prompt terlalu panjang, parameter salah) | Kembalikan error apa adanya | **Tidak** (key lain akan gagal sama) |

Kode error khusus tiap provider (nama field/kode) harus diverifikasi terhadap dokumentasi resmi saat implementasi, karena sering berubah; `ErrorClassifier` dibuat terpisah dan diuji per provider.

**Algoritma `FailoverExecutor`**

```
suspend fun execute(req: AiRequest): AiResult<AiResponse> {
    val deadline = now() + 60.seconds
    val tried = mutableSetOf<Long>()
    repeat(minOf(pool.size, MAX_ATTEMPTS /* 4 */)) {
        val cred = pool.acquire(provider = activeProvider, exclude = tried, now = now())  // di bawah Mutex
            ?: return Failure.NoAvailableCredential(pool.earliestRetryAt(activeProvider))
        tried += cred.id
        val result = adapterFor(cred).complete(req.withModel(config.model), cred)
        when (val kind = classify(result)) {
            Success         -> { pool.markSuccess(cred); return result }
            Network         -> return Failure.Offline                  // status tidak diubah
            ClientError     -> return result                           // tidak ganti key
            RateLimited     -> pool.coolDown(cred, retryAfter(result) ?: backoff(cred.failCount))
            QuotaExhausted  -> pool.exhaust(cred, until = now() + 6.hours)
            AuthInvalid     -> pool.invalidate(cred)
            ModelNotFound   -> return result                           // ganti model di Setting
            Transient       -> if (!retriedOnce(cred)) retrySame(cred) else pool.coolDown(cred, 30.seconds)
        }
        if (now() > deadline) return Failure.Timeout
    }
    return Failure.AllCredentialsFailed(summary = pool.summary(tried))
}
```

Properti penting:
- **Terbatas:** maksimum 4 percobaan per permintaan dan tenggat total 60 detik, agar satu permintaan tidak membakar banyak key atau menggantung UI.
- **Atomik:** `acquire` dan penanda status berada di bawah satu `Mutex`, sehingga dua permintaan paralel tidak memilih key yang baru saja ditandai gagal.
- **Streaming:** failover hanya sebelum potongan (chunk) pertama diterima; setelah itu error diteruskan ke UI, tidak diulang di key lain.
- **Aman diulang:** `complete` tidak punya efek samping selain biaya; model hanya menghasilkan draf (7.3), jadi mengulang di key lain tidak menggandakan transaksi.
- **Transparan:** setiap hasil menampilkan chip kecil "via Claude · Kunci B" supaya pengguna tahu key/provider mana yang menjawab dan ke mana datanya dikirim.
- **Satu tujuan data:** karena pool dibatasi satu provider, data tidak pernah berpindah ke provider lain secara otomatis; hanya mengganti provider di Setting (dengan konfirmasi) yang mengubah tujuan.
- **Riwayat lokal:** 50 peristiwa terakhir (waktu, label key, kelas error; **tanpa** isi prompt atau key) di Setting › AI untuk memudahkan diagnosis.

**UI Setting › AI (Material 3):** di bagian atas, dropdown **Provider aktif** dan dropdown **Model**; di bawahnya `LazyColumn` kartu kredensial milik provider itu yang bisa diurutkan dengan drag; tiap kartu memuat label, tombol **Tes**, `AssistChip` status (Aktif / Cooldown 02:10 / Habis kuota / Tidak valid), `Switch` enable; FAB "Tambah key". Form: `OutlinedTextField` label (provider mengikuti provider aktif), field API key (sembunyikan karakter + tombol Tempel), base URL opsional (dengan teks bantuan dan peringatan host), tombol **Tes** sebelum menyimpan. Hapus memakai Snackbar "Urungkan". Banner peringatan bila tidak ada key yang tersedia.

**Tombol Tes (per API key).** Setiap kartu key punya tombol **Tes**; menu overflow menyediakan "Tes semua".
1. `listModels(cred)` → memvalidasi key dan base URL, sekaligus mengisi dropdown model bila belum dipilih.
2. Permintaan minimal (`maxTokens` ≈ 8, prompt "balas OK") ke model terpilih → memvalidasi izin generate dan kuota. Biaya sangat kecil tetapi tidak nol; dialog informasi muncul sekali.
3. Hasil tampil di kartu: ✓ "Terhubung · 420 ms · {model}" atau ✗ dengan pesan ramah ("Key ditolak (401)", "Kena limit, coba lagi 02:10", "Model tidak ditemukan", "Tidak ada koneksi").
- Tes **tidak** melewati `FailoverExecutor`: selalu memeriksa persis key yang ditekan dan tidak pernah berpindah ke key lain.
- Hasil memperbarui status key dengan `ErrorClassifier` yang sama (sukses → `ACTIVE` dan menghapus cooldown/`INVALID`; gagal → status sesuai kelas), kecuali error jaringan yang tidak mengubah status.
- Tombol dinonaktifkan selama berjalan (timeout 15 detik) dan dibatasi 1 tes per key per 3 detik agar kuota tidak terbuang.
- Pesan error tidak pernah memuat API key; base URL divalidasi (https) sebelum permintaan dikirim.

---

## 8. Skala & keandalan

Ini aplikasi lokal, jadi "skala" berarti volume data di satu perangkat.

| Skenario | Estimasi | Dampak |
|----------|----------|--------|
| Pengguna aktif: 10 transaksi/hari | ≈ 3.650/tahun, ≈ 36.000 / 10 tahun | SQLite sangat memadai dengan indeks di 4.3 |
| Daftar transaksi | Ribuan baris | `LazyColumn` + `Flow`; pertimbangkan Paging 3 bila filter "semua" terasa lambat |
| Dashboard | Satu query agregat + 5 baris | < 50 ms |

**Keandalan data:**
- Semua penulisan multi-baris (transfer, inisialisasi) dalam `@Transaction`.
- Satu `AppDatabase` singleton; hindari I/O di main thread (Room menegakkannya).
- Risiko terbesar adalah **kehilangan data**: saat ganti/hapus perangkat, atau **lupa PIN** (tidak ada pemulihan). Karena database terenkripsi dengan kunci terikat Keystore, Auto Backup tidak dapat dipakai (6.2). Mitigasi: **Backup/Restore** (opsional terenkripsi dengan kata sandi cadangan / Kode Pemulihan, 6.3) wajib ada di 1.0.0, ditambah pengingat "terakhir backup N hari lalu" dan ajakan backup tepat setelah PIN diaktifkan.
- Pembukaan database gagal (file rusak) → layar pemulihan, bukan crash; jangan menimpa file lama sebelum pengguna menyetujui Reset.

**Pemantauan:** tanpa backend, cukup log lokal yang tidak memuat data keuangan/kunci. Crash reporting (mis. Crashlytics) adalah keputusan privasi tersendiri; tunda dan jangan aktifkan diam-diam di aplikasi keuangan.

---

## 9. Strategi pengujian

| Level | Cakupan | Alat |
|-------|---------|------|
| Unit (JVM, cepat) | Rumus saldo & total kekayaan (termasuk transfer netral), batas kuartal (31 Des 23:59:59 vs 1 Jan 00:00, tahun kabisat), parsing input uang, format rupiah, validasi skema JSON AI | JUnit4 + kotlinx-coroutines-test |
| DAO (instrumented) | Query agregat kuartal, saldo, migrasi (`MigrationTestHelper`), seed idempoten | Room in-memory |
| Adapter AI | Bentuk request/response tiap provider, 401/429/5xx, redaksi header, base URL kustom | OkHttp `MockWebServer` |
| Failover | 429 → pindah key; `Retry-After` dihormati (detik & tanggal); 401 → `INVALID`; 5xx → ulang sekali lalu pindah; **offline tidak mengubah status**; 400 tidak pindah key; semua gagal; cooldown berakhir; urutan prioritas; dua permintaan paralel; batas 4 percobaan & tenggat 60 dtk; status bertahan setelah restart | JUnit + `MockWebServer` + jam palsu (`TestClock`) |
| Kripto | Round-trip bungkus/buka DEK dengan & tanpa PIN; PIN salah ditolak; **kedua faktor wajib** (S saja atau P saja tidak membuka W); vektor uji Argon2id/HKDF dari spesifikasi lolos; PinPolicy menolak PIN umum/urutan/pengulangan; parameter KDF ikut tersimpan & terbaca ulang; ganti PIN tidak mengubah DEK; format versi lama tetap terbaca; kalibrasi iterasi tidak menurun; DEK tidak muncul di log; throttling bertahan setelah restart; backup→restore identik | JUnit + instrumented (Keystore asli) |
| Database terenkripsi | File tidak berisi string polos (mis. nama wallet) saat dibaca mentah; DB tidak bisa dibuka dengan kunci salah | Instrumented |
| Backup/Restore | Round-trip backup→restore menghasilkan data identik (polos & terenkripsi); rahasia salah ditolak; kata sandi angka-saja/lemah ditolak; header diubah → gagal; berkas dipotong, blok disusun ulang, atau satu bit diubah → gagal; parameter KDF di luar batas → ditolak; versi lebih baru ditolak dengan pesan jelas; referensi yatim (walletId/categoryId tak ada) ditolak; `iconKey` tak dikenal → ikon generik; restore gagal di tengah → DB lama utuh (rollback); cadangan polos tidak pernah memuat API key; key hasil restore `enabled=false` | JUnit + instrumented |
| Tombol Tes | Tes hanya mengenai key yang ditekan (tanpa failover); sukses menghapus `COOLING_DOWN`/`INVALID`; error jaringan tidak mengubah status; pembatasan 1 tes/3 detik; key tidak muncul di pesan error | JUnit + `MockWebServer` |
| Kategori | Nama unik per `kind`; hapus kategori terpakai → pindah/arsip; kategori bawaan tidak bisa dihapus; statistik tetap menyertakan kategori terarsip | JUnit + DAO |
| UI | Alur onboarding → dashboard, tambah transaksi memperbarui total, ganti tahun | Compose UI test |
| Manual | TalkBack pada grafik, font besar, mode gelap, zona waktu berbeda | — |

Prioritas: unit test untuk **logika uang dan kuartal** dulu — di situlah bug yang paling merugikan.

---

## 10. Perubahan pada proyek saat ini & risiko

### 10.1 Rapikan identitas proyek (lakukan **sebelum** rilis pertama)
Saat ini: folder `my-money`, `rootProject.name = "Dumfuck"`, `applicationId`/namespace `com.andreas.experimental.dumfuck`, tema `Theme.Dumfuck`. Ganti menjadi Smart Money (`applicationId` dan namespace = `com.andreas.smartmoney`, `app_name = "Smart Money"`, `Theme.SmartMoney`, `rootProject.name = "SmartMoney"`; pindahkan juga direktori paket `com/andreas/experimental/dumfuck` → `com/andreas/smartmoney`). `applicationId` **tidak bisa diubah** setelah terbit di Play Store. `versionName` → `"1.0.0"` (sekarang `"1.0"`). Perbarui `CLAUDE.md` bagian yang menyebut inkonsistensi.

### 10.2 Dependensi baru (tambahkan ke `gradle/libs.versions.toml`, pin ke versi stabil terbaru saat implementasi)
- `androidx.room` (runtime, ktx, compiler via **KSP**)
- `androidx.navigation:navigation-compose` + `org.jetbrains.kotlinx:kotlinx-serialization-json` (+ plugin serialization untuk rute type-safe)
- `androidx.lifecycle` (viewmodel-compose, runtime-compose)
- `androidx.datastore:datastore-preferences`
- `androidx.core:core-splashscreen`
- `kotlinx-coroutines` (test: `-test`)
- `net.zetetic:sqlcipher-android` (+ `androidx.sqlite` untuk `SupportOpenHelperFactory`) — pilih versi yang mendukung 16 KB page size
- `androidx.biometric` (hanya bila biometrik dikerjakan)
- `com.squareup.okhttp3:okhttp` (+ `mockwebserver` untuk test) — kini dibutuhkan di 1.0.0 karena tombol "Tes koneksi"/`listModels`
- `com.google.crypto.tink:tink-android` untuk AEAD streaming berkas backup (M7). HKDF memakai implementasi sendiri di atas HMAC, sudah diuji dengan RFC 5869. Jangan menulis format enkripsi berkas sendiri.
- **Argon2id**: `com.lambdapioneer.argon2kt:argon2kt` 1.6.0, dipilih setelah benchmark di perangkat (ADR-003). Bouncy Castle hanya dipakai sebagai referensi di tes. Cadangan jika bermasalah: PBKDF2 ≥ 600.000 iterasi.
- Sisanya memakai `javax.crypto` + Android Keystore (HMAC non-exportable untuk pepper, AES-GCM untuk pembungkus DEK).
- Hindari `material-icons-extended` penuh (besar); pakai ikon terpilih atau SVG vektor sendiri.
- Material 3 (`androidx.compose.material3:material3`) sudah ada. Opsional setelah 1.0.0: `material3-window-size-class` dan `material3-adaptive-navigation-suite` untuk layar besar.

### 10.3 Risiko

| Risiko | Dampak | Mitigasi |
|--------|--------|----------|
| **Kompatibilitas KSP dengan AGP 9 + Kotlin bawaan** (Room butuh KSP) | Build gagal sejak hari pertama | **Langkah 0 (spike 1 jam):** tambahkan Room + KSP dan build dummy entity. Jika bermasalah, cek versi KSP yang mendukung AGP 9 / opt-out built-in Kotlin sementara |
| Provider mengubah API/model | Fitur AI rusak | Daftar model dinamis, adapter terisolasi, tes kontrak dengan MockWebServer |
| Data hilang | Kepercayaan pengguna | Backup/Restore di 1.0.0, pengingat backup, restore atomik dengan rollback, migrasi eksplisit (Auto Backup tidak dipakai) |
| Rahasia backup yang lemah (mis. PIN pendek) | Berkas cadangan di cloud bisa ditebak offline | **Tidak memakai PIN 6 digit untuk berkas**: kata sandi ≥ 10 karakter dengan meter kekuatan (angka-saja ditolak) atau Kode Pemulihan acak 160-bit; Argon2id berat; API key tidak disertakan secara default |
| Argon2id: pustaka bermasalah (APK, 16 KB page, kecepatan) | Fallback ke KDF lebih lemah | Spike M0; id KDF di header; cadangan PBKDF2 ≥ 600.000 iterasi |
| Berkas restore berbahaya/rusak | Data korup atau key diarahkan ke host asing | Validasi ketat, restore atomik + rollback, key hasil restore nonaktif sampai di-Tes manual |
| **Lupa PIN** | Data tidak dapat dipulihkan (by design) | Peringatan jelas, PIN diketik dua kali, ajakan backup setelah aktivasi |
| **SQLCipher + Room + AGP 9** (kompatibilitas, 16 KB page, ukuran APK) | Build/rilis terblokir | Masuk spike M0 bersama KSP; cadangan: enkripsi level-berkas backup saja bila terpaksa (kompromi keamanan, dicatat) |
| PIN aplikasi pendek (6 digit) pada perangkat di-root | Pepper Keystore dapat diminta sekali, lalu PIN ditebak offline | Argon2id, PIN 6–12 digit atau kata sandi dengan blocklist PIN umum dan saran ≥ 8 digit; klaim dibatasi pada "ponsel hilang/dicuri"; *Mode Maksimum* (kunci layar perangkat) di backlog |
| Salah kelola DEK di memori | Kunci bocor lewat log/dump | `ByteArray` yang dinolkan saat lock, tidak pernah di-log atau di-`toString`, tidak masuk `SavedStateHandle` |
| Bug zona waktu/kuartal | Angka dashboard salah | Unit test batas kuartal |
| Kebocoran API key | Kerugian finansial pengguna | Bagian 7.4 dan 6.2 |
| Failover membakar semua key | Biaya tak terduga | Maks 4 percobaan, `CLIENT_ERROR`/offline tidak pindah key, chip "via …"; pool dibatasi satu provider sehingga data tidak berpindah ke pihak lain |
| Perilaku error provider berubah | Salah klasifikasi (mis. kuota dianggap rate limit) | `ErrorClassifier` terpisah + tes per provider; cooldown pendek menjadi penyangga |
| Scope 1.0.0 membesar (PIN, kategori dinamis, pool AI, Backup/Restore) | Rilis molor | Fitur AI pemakai tidak dikerjakan di 1.0.0 (cukup konektivitas + Tes); urutan milestone memungkinkan memotong M8 bila perlu |

---

## 11. Rencana implementasi (milestone)

| M | Isi | Selesai bila |
|---|-----|--------------|
| **M0** | `git init`; rename proyek; spike **Room + KSP + SQLCipher + Argon2id (pilih pustaka) + Tink + pepper HMAC Keystore (cek StrongBox)** + Navigation + serialization; `SmartMoneyTheme` M3 (dynamic color + skema cadangan, typography, warna semantik uang) | `assembleDebug` hijau; entity dummy tersimpan di DB terenkripsi dan terbukti tidak terbaca sebagai teks polos |
| **M1** | Domain model, `Money`, Room (entity/DAO/migrasi awal), repository, **`KeyVault` (DEK, Argon2id, pepper Keystore + HKDF, AES-GCM) + `PinPolicy` + `AppLock`**, **unit test saldo, kuartal, dan kripto** | Test hijau |
| **M2** | Splash + Intro + Fitur + Setup + `InitializeApp` (buat DEK), DataStore flag, routing, layar Lock | Install bersih → onboarding → Dashboard kosong; peluncuran kedua melewati onboarding; dengan PIN aktif diminta PIN |
| **M3** | Form transaksi (tambah/edit/hapus+undo, transfer), pemilih kategori + "kategori baru" inline, `IconCatalog`, Wallets + Detail | Total & saldo benar setelah CRUD |
| **M4** | Dashboard (tahun, Q1–Q4, daftar) | Angka cocok dengan data uji |
| **M5** | Transactions: filter, summary, grafik Canvas | Grafik + ringkasan sinkron dengan data |
| **M6** | Setting › Keamanan (aktif/ubah/matikan PIN, auto-lock, `FLAG_SECURE`), Setting › Kategori (daftar, editor, pemilih ikon & warna, arsip/pindah/hapus), About (1.0.0, Derza Andreas, atribusi SQLCipher), baris "Still under development" | Siklus PIN lengkap lolos tes; aplikasi terkunci otomatis |
| **M7** | Backup/Restore: `BackupCodec` (JSON berversi), `BackupCrypto` (Argon2id + Tink streaming AEAD; kata sandi cadangan atau Kode Pemulihan), dialog "enkripsi atau tidak", SAF, `RestoreApplier` atomik + rollback, pratinjau, pengingat; Reset aplikasi; `dataExtractionRules` | Backup → Reset → Restore menghasilkan data identik (polos & terenkripsi); kegagalan di tengah restore tidak merusak data lama |
| **M8** | Setting › AI: provider aktif + model, tabel `ai_credential`/`ai_provider_config`, CRUD + reorder, base URL kustom, 3 adapter, `listModels`, **tombol Tes per key** (+ "Tes semua"), `ErrorClassifier`, `CredentialPool`, `FailoverExecutor`, riwayat | Tes tiap provider berhasil dengan key asli; semua skenario tes failover & tombol Tes (bagian 9) hijau |
| **M9** | Polesan UI, mode gelap, aksesibilitas, ikon & splash | **Kandidat rilis 1.0.0** |
| **Backlog** | Fitur AI pemakai (catat cepat bahasa natural → insight → tanya jawab), biometrik, *Mode Maksimum* (pepper terikat kunci layar), round-robin / lintas provider, NavigationRail | Belum dijadwalkan (bagian 7.1) |

Urutan sengaja mengutamakan **jalur vertikal tipis dulu** (M1–M5 sudah menghasilkan aplikasi berguna dan terenkripsi) dan menempatkan failover setelah semua data aman. Enkripsi diletakkan di M0–M1, bukan di akhir, karena menambahkannya belakangan berarti migrasi data.

---

## 12. Trade-off utama

| Keputusan | Pilihan | Alternatif | Alasan / kapan ditinjau ulang |
|-----------|---------|------------|-------------------------------|
| Penyimpanan | Room lokal | Firebase/Supabase | Privasi + offline + biaya. Tinjau bila perlu sinkron multi-perangkat |
| Saldo | Diturunkan | Kolom `balance` ter-cache | Konsistensi > kecepatan. Tinjau bila wallet berisi >100k transaksi |
| Transfer | 1 baris | 2 baris (debit+kredit) | Atomik & sederhana; dua baris memudahkan laporan per-wallet — query UNION dapat menutupinya |
| Grafik | Canvas sendiri | Vico/MPAndroidChart | Nol dependensi; tinjau bila butuh interaksi kompleks (zoom, tooltip) |
| DI | Manual | Hilt | Lebih sedikit plugin; tinjau bila grafik dependensi >15 kelas |
| AI | BYOK langsung dari klien | Proxy backend sendiri | Tanpa server & biaya; kunci hidup di perangkat. Tinjau bila ingin monetisasi/kunci terkelola |
| Provider | 3 adapter untuk 4 provider | Library multi-LLM | Kontrol penuh, ringan; tinjau bila provider bertambah >6 |
| Modul | Single module | Multi-module | Cukup untuk 1 developer; pecah bila waktu build mengganggu |
| Enkripsi data | SQLCipher seluruh DB, selalu aktif | (a) Room polos + enkripsi saat backup; (b) enkripsi per-kolom | (a) tidak melindungi data diam; (b) merusak agregasi SQL. Harga: +3–5 MB, ketergantungan pada pustaka native |
| Peran PIN | Membungkus DEK (+ Keystore) | PIN langsung sebagai kunci DB | Ganti/matikan PIN O(1), tidak ada rekey seluruh DB; PIN lemah tidak langsung menjadi kunci |
| KDF | **Argon2id** (memory-hard), parameter dikalibrasi | PBKDF2-SHA256 | Tahan GPU/ASIC jauh lebih baik; harga: satu pustaka tambahan. PBKDF2 tetap jadi cadangan lewat id KDF di header |
| Pepper Keystore | Dicampur ke KEK lewat HKDF | Pembungkusan bertingkat (wrap-in-wrap) | Satu pembungkus, kedua faktor wajib, lebih mudah diuji |
| Kunci backup | Kata sandi kuat atau Kode Pemulihan acak + Tink streaming AEAD | PIN 6 digit; format AEAD buatan sendiri | PIN 6 digit pada berkas yang keluar perangkat tidak aman; Tink menghindari kesalahan nonce/pemotongan. Harga: pengguna harus menyimpan rahasia cadangan |
| Backup | Backup/Restore manual: JSON logis, enkripsi opsional (kata sandi cadangan / Kode Pemulihan) | Auto Backup; salinan berkas DB | Kunci DB terikat perangkat sehingga Auto Backup/salinan DB tak bisa dipulihkan; JSON portabel dan berversi. Harga: pengguna harus ingat mem-backup dan menyimpan rahasia cadangan |
| Restore | Mode "ganti semua", atomik | Gabung (merge) | Merge butuh resolusi konflik ID/duplikasi; tinjau bila pengguna butuh menggabung dua perangkat |
| Kategori | Dinamis, ikon dari katalog bawaan berkunci string | Enum tetap; unggah gambar | Fleksibel tanpa pengelolaan berkas gambar; harga: katalog ikon harus dijaga kompatibel (kunci tidak boleh dihapus, hanya ditambah) |
| Pool key | Satu provider aktif, terurut | Lintas provider; round-robin | Data hanya ke satu pihak, kemampuan model seragam; tinjau lintas provider/round-robin bila pengguna meminta |
| Failover | Di `FailoverExecutor` pusat, adapter tanpa retry | Retry di tiap adapter | Satu tempat untuk kebijakan, mudah diuji; adapter tetap sederhana |
| Base URL kustom | https saja, host ditampilkan | Izinkan http/LAN | Mencegah key bocor lewat cleartext; tinjau bila butuh model lokal |

**Yang akan saya tinjau ulang seiring pertumbuhan:** Paging 3 untuk daftar besar, multi-currency (butuh kurs & tipe Money berpasangan mata uang), anggaran/budget & transaksi berulang, sinkronisasi opsional terenkripsi end-to-end, dan modularisasi.

---

## 13. Keputusan & pertanyaan

### 13.1 Keputusan terkonfirmasi

| # | Keputusan |
|---|-----------|
| Q2 | Transfer antar-wallet **masuk v1** |
| Q3 | Kategori **dinamis**: bawaan + kustom, masing-masing punya ikon bawaan aplikasi yang bisa diganti pengguna (juga warna) |
| Q4 | Cakupan AI 1.0.0: **cukup terkoneksi ke API AI**, dengan tombol **Tes** di setiap API key; fitur AI pemakai ditunda (backlog) |
| Q5 | Nama paket: `com.andreas.smartmoney` |
| Q6 | **Backup/Restore** ditambahkan dan menjadi syarat 1.0.0 |
| Q7 | PIN mengenkripsi **seluruh database**. Saat backup/restore data didekripsi, lalu pengguna ditanya mau dienkripsi atau tidak; bila ya, memakai **rahasia khusus cadangan** (lihat Q8) |
| Q8 | Permintaan awal: PIN 6 digit angka. **Direvisi atas delegasi Anda** ("pakai yang lebih aman"): PIN aplikasi 6–12 digit atau kata sandi, Argon2id + pepper Keystore, blocklist PIN umum; **berkas cadangan tidak memakai PIN 6 digit** melainkan kata sandi kuat atau Kode Pemulihan acak (6.2, 6.3) |
| Q10 | Pool API key **dibatasi satu provider** pada satu waktu; provider dapat diganti di Setting |

### 13.2 Pertanyaan yang masih terbuka

1. **Tafsiran Backup/Restore.** Saya menafsirkan: *Backup* → data didekripsi dari DB, lalu ditanya "enkripsi?" (ya → kata sandi cadangan atau Kode Pemulihan); *Restore* → bila berkas terenkripsi diminta rahasia itu, lalu data masuk ke DB aplikasi yang **selalu terenkripsi** (bukan DB polos). Apakah ini sesuai maksud Anda?
2. **API key dalam backup.** Usul saya: default tidak disertakan; opsi "Sertakan API key" hanya muncul bila backup dienkripsi; key hasil restore nonaktif sampai di-Tes. Setuju?
3. **Restore hanya mode "ganti semua"** di 1.0.0 (tanpa merge). Cukup?
4. **Hapus kategori yang sudah dipakai:** pengguna memilih *pindahkan transaksi ke kategori lain* atau *arsipkan*; kategori bawaan hanya bisa diarsipkan. Setuju?
5. **Biometrik** dan *Mode Maksimum* (pepper terikat kunci layar perangkat): tetap backlog di luar 1.0.0?
