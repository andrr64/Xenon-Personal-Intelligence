# Audit Performa dan Separation of Concerns

> Tanggal: 2026-10-22 · Versi: 0.4.11 (`versionCode` 18) · Branch: `master`
> Cakupan: `app/src/main/java/com/andreas/smartmoney/` (feature, navigation, core, domain, data, di), termasuk perubahan revamp UI yang belum di-commit.
> Acuan: `CLAUDE.md`, `docs/architecture/00`, `01` (§2 aturan dependensi, §4 `UnlockedScope`, §6 Composable), `06` (§8 pratinjau), dan `docs/audit/2026-10-14-separation-of-concerns.md`.

Semua path di bawah relatif terhadap `app/src/main/java/com/andreas/smartmoney/`. Format referensi: `berkas:baris`.

## 1. Metode dan batasan

- Audit baca-saja. Tidak ada kode produksi yang diubah. Berkas ini satu-satunya perubahan.
- Metode: membaca kode dan dokumen arsitektur, lalu memeriksa pola dengan pencarian (impor, `collectAsState`, `LazyColumn`, `forEach` di dalam kolom, `withContext`, `Dispatchers`, `ofTransaction`, dan lain-lain).
- **Tidak ada profiling.** Tidak ada Layout Inspector, Macrobenchmark, atau tes yang dijalankan. Semua dampak adalah perkiraan dari kode. Temuan bertanda **Tinggi** sebaiknya diukur atau diuji sebelum diperbaiki.
- Asumsi skala: pemakaian pribadi, ribuan transaksi, puluhan cicilan. Lampiran maksimum 10 per transaksi dan 10 MiB per berkas (`domain/usecase/TransactionRules.kt:22,24`).
- Beberapa berkas tidak dibaca baris per baris, hanya lewat pencarian pola. Daftarnya ada di §6.
- Lint `:app:lintDebug` sudah gagal sebelum revamp (`core/ui/attachments/AttachmentIo.kt:38`, API 33 pada minSdk 29). Tidak diperbaiki di audit ini.

Tingkat keparahan:
- **Tinggi**: data bisa tidak terpulihkan, atau berisiko OOM dan ANR, atau aturan keuangan melanggar lapisan dengan akibat nyata.
- **Sedang**: jank yang terasa pada data yang tumbuh, atau pelanggaran aturan CLAUDE.md yang berulang.
- **Rendah**: kebersihan kode, skala kecil, atau dampak terbatas.

## 2. Ringkasan

Lima temuan terberat:

1. **P-01 (Tinggi).** Cadangan bisa dibuat walau melewati batas impor 64 MiB, sehingga cadangan itu tidak bisa dipulihkan. Ini risiko kehilangan data.
2. **P-02 dan P-03 (Tinggi).** Lampiran dimuat penuh ke memori saat ekspor cadangan dan saat mengubah transaksi berlampiran. Untuk transaksi dengan 10 lampiran, satu kali simpan bisa membaca hingga 100 MiB.
3. **S-01, S-02, S-03 (Tinggi).** Aturan keuangan tersebar di `feature/` (`HutangOverview`, `observeFutureUi`), di ViewModel (`HutangViewModel.confirmPayMonth`), dan di Composable (`DebtDetailScreen`). Seharusnya di `domain/`.
4. **P-04 (Sedang).** Dashboard, Transaksi, Wallet, dan Future membaca seluruh rentang transaksi lalu mengagregasi di Kotlin, di main thread. Setiap perubahan tabel memicu pembacaan ulang.
5. **P-06 (Sedang).** Operasi Keystore dan berkas berjalan di main thread saat cold start, onboarding, unlock, dan kunci otomatis.

Jumlah temuan: 14 performa (P-01 sampai P-14) dan 9 separation of concerns (S-01 sampai S-09). Ada juga 4 temuan ketepatan di luar fokus (K-01 sampai K-04).

### Status perbaikan (2026-10-22, setelah audit)

- **P-01: Diperbaiki.** Batas ekspor kini sama dengan batas impor (64 MiB). Batas dijaga saat menulis lewat `LimitedOutputStream` (`data/backup/BackupStreams.kt`), dan ada pra-cek total lampiran sebelum BLOB dimuat (`data/backup/Backup.kt`, `createBackup`). Pesan baru `BACKUP_EXPORT_TOO_LARGE` memberi tahu pengguna untuk menghapus sebagian lampiran. Dibuktikan oleh `BackupStreamingDeviceTest.lampiranLebihDari64MiB_cadanganDitolakSaatDibuat`.
- **P-02: Sebagian.** JSON ditulis dan dibaca lewat aliran, tanpa String atau salinan plain penuh. Enkripsi berjalan bertahap, tanpa salinan ciphertext dan tanpa penggabungan array. Dekripsi tidak menyalin ciphertext. Dekompresi dibatasi saat dibaca. Sisa: saat ekspor, DTO Base64 dan BLOB mentah masih ada di memori bersamaan (sekitar dua kali ukuran lampiran), dan `toByteArray()` menyalin sekali lagi. Menghilangkan ini butuh ekspor berbasis aliran ke berkas dan format lampiran biner, dan belum dikerjakan.
- **P-03: Diperbaiki.** Simpan transaksi memakai `idsOfTransaction` (hanya id). Dibuktikan oleh `TransactionAttachmentSaveTest`.
- **K-05 (baru, ditemukan saat verifikasi di perangkat): diperbaiki.** Membaca BLOB lewat `SELECT` biasa gagal untuk baris di atas sekitar 2 MB, dengan `SQLiteBlobTooBigException: Row too big to fit into CursorWindow`. Ekspor cadangan sudah gagal begitu ada lampiran di atas 2 MB, dan ini terbukti di perangkat. Buka lampiran dan hapus transaksi berlampiran memakai pola `SELECT *` yang sama, jadi diduga gagal juga, tetapi belum diuji langsung sebelum perbaikan. Perbaikannya membaca isi per potongan 1 MiB (`TransactionAttachmentDao.readBytes`). Query `SELECT *` untuk BLOB sudah dihapus dari DAO.

## 3. Bagian A: Performa (diurutkan dari yang paling berat)

### P-01 · Tinggi · Cadangan bisa dibuat tetapi tidak bisa dipulihkan di atas 64 MiB

- **Lokasi:**
  - `data/backup/Backup.kt:64-118`: `createBackup` tidak memeriksa ukuran hasil.
  - `data/backup/BackupCrypto.kt:153-155`: keluaran enkripsi memakai `ByteArrayOutputStream` tanpa batas.
  - `data/backup/Backup.kt:49` dan `:122`: `openBackup` menolak berkas di atas `MAX_FILE_BYTES` (64 MiB) sebelum mendekripsi.
  - `data/backup/BackupMappings.kt:25`: lampiran dikodekan Base64 di dalam JSON, menambah sekitar 33%.
- **Dampak:** lampiran dengan total sekitar 45 sampai 48 MiB sudah cukup membuat cadangan melewati 64 MiB setelah Base64 dan enkripsi. Ekspor tetap berhasil, tetapi impor menolaknya dengan `BACKUP_FILE_TOO_LARGE`. Pengguna merasa sudah punya cadangan, padahal tidak bisa dipulihkan. Temuan ini dibaca dari kode dan belum diuji.
- **Saran:**
  - Segera: sebelum menulis, hitung ukuran perkiraan dan tolak atau beri peringatan jika melewati batas impor. Atau samakan kedua batas.
  - Tes: ekspor lalu impor dengan lampiran sekitar 60 MiB. Ini akan langsung menunjukkan apakah temuan benar.
  - Jangka menengah: simpan lampiran sebagai biner di dalam kontainer, bukan Base64 di JSON.

### P-02 · Tinggi · Ekspor dan impor cadangan memuat seluruh isi database, termasuk BLOB, ke memori beberapa kali

- **Lokasi:**
  - `data/backup/Backup.kt:72-97`: seluruh tabel dibaca di dalam `db.withTransaction`. Termasuk `transactionAttachmentDao().all()` (`data/db/AttachmentDaos.kt:32-33`, `SELECT *`), yang memuat kolom `data`.
  - `data/backup/Backup.kt:105` dan `data/backup/BackupCodec.kt:13-14`: JSON penuh menjadi `String`, lalu `toByteArray`. Ini dua salinan.
  - `data/backup/Backup.kt:110`: salinan ketiga saat enkripsi.
  - Impor: `data/backup/BackupCodec.kt:18` (`String(plain)`), `data/backup/BackupValidator.kt:184` dan `data/backup/BackupMappings.kt:34` (Base64 didekode dua kali).
- **Dampak:** puncak memori kira-kira tiga sampai empat kali ukuran data. Transaksi baca yang panjang di `withTransaction` menahan penulisan UI selama pemetaan berjalan. Pada perangkat RAM kecil bisa OOM.
- **Saran:** tulis JSON langsung ke `OutputStream` dengan `Json.encodeToStream`, dan ambil lampiran per id. Pisahkan pemetaan dari transaksi besar. Dekode Base64 sekali dan pakai hasil validator ulang.

### P-03 · Tinggi · Menyimpan atau mengubah transaksi berlampiran membaca semua BLOB hanya untuk mengambil id

- **Lokasi:**
  - `data/repository/TransactionRepositoryImpl.kt:104`: `attachments.ofTransaction(id)`. Hasilnya dipakai di `:105` (`existing.map { it.id }`) dan `:126` (`existing.filter { it.id in removedIds }`).
  - `data/db/AttachmentDaos.kt:26-27`: query memakai `SELECT *`, sehingga kolom `data` ikut dibaca.
  - `data/repository/TransactionRepositoryImpl.kt:155`: `delete` membaca BLOB untuk fitur Urungkan. Itu perlu, lihat catatan di saran.
- **Dampak:** setiap simpan atau ubah transaksi berlampiran membaca semua BLOB transaksi itu ke heap, sampai 100 MiB. Itu terjadi walaupun pengguna hanya mengubah catatan.
- **Saran:** tambahkan query `SELECT id FROM transaction_attachments WHERE transactionId = :id` (atau pakai pola `AttachmentMetaRow` yang sudah ada). BLOB hanya dibaca di `attachmentFile`. Untuk `delete`, BLOB memang dibutuhkan agar bisa dipulihkan, jadi biarkan. Catat bahwa record Urungkan menahan BLOB sampai snackbar selesai (`feature/wallets/WalletScreens.kt:88`).

### P-04 · Sedang · Query rentang penuh dibaca ulang setiap ada perubahan, dan dihitung di main thread

- **Lokasi:**
  - `feature/dashboard/DashboardViewModel.kt:30` dan `:33-46`: `observeStatRows(year)` lalu `Stats.periods` di dalam `combine`.
  - `feature/transactions/TransactionsViewModel.kt:57-59` dan `:61-78`: dua query tahun penuh, lalu `Stats.summary` dan `Stats.expenseByCategory`.
  - `feature/wallets/WalletsViewModel.kt:36`: `observeStatRows(TimeRange.ALL)` hanya untuk total pemasukan dan pengeluaran. Ini membaca seluruh riwayat.
  - `feature/future/FutureViewModel.kt:74-78` dan `:85-87`: `observeExpenseSamples` untuk 13 bulan atau lebih, dan `observeStatRows` untuk bulan ini.
  - `data/repository/TransactionRepositoryImpl.kt:66-67` dan `:221-229`: pemetaan setiap baris ke objek.
- **Dampak:** Room memberi notifikasi per tabel, bukan per baris. Jadi setiap INSERT atau UPDATE di `transactions` menjalankan ulang semua query di atas yang sedang aktif. Biayanya naik seiring jumlah transaksi. Agregasi dan pemetaan berjalan di `viewModelScope`, yaitu main thread. Dengan ribuan baris, ini akan terasa sebagai jank saat menyimpan.
- **Saran:** agregasi di SQL, seperti `observeQuarters` yang sudah ada (`data/db/Daos.kt:133-134` dan `:265-277`). Hasilnya per bulan, per kuartal, atau per kategori. Jalankan sisa perhitungan di `Dispatchers.Default`.

### P-05 · Sedang · Perhitungan turunan yang berat dijalankan di main thread untuk setiap emisi dan setiap ketukan filter

- **Lokasi:**
  - `feature/future/FutureViewModel.kt:67-113`: `FutureForecaster.forecast` dijalankan untuk setiap emisi dari empat flow gabungan. Tidak ada `flowOn` atau `debounce`.
  - `feature/hutang/HutangViewModel.kt:109-111` dan `:190-219`: `build()` dijalankan untuk setiap perubahan `filter`. Ikut dihitung ulang: statistik `HutangOverview.stats`, `dueByMonth`, dan `DebtRules.monthlyPayable`, padahal tiga hasil ini tidak bergantung pada filter.
- **Dampak:** setiap ketukan chip filter menghitung ulang daftar, statistik, dan grafik untuk seluruh hutang di main thread. Saat satu transaksi disimpan, forecast bisa dihitung beberapa kali karena beberapa flow sumber memancar hampir bersamaan.
- **Saran:** pisahkan dua tahap. Tahap dasar `combine(debts, plans)` menghasilkan statistik dan daftar penuh. Tahap filter hanya menyaring hasil dasar. Tambahkan `flowOn(Dispatchers.Default)` untuk forecast dan `debounce` untuk sumber yang berubah beruntun.

### P-06 · Sedang · Operasi Keystore dan berkas di main thread (cold start, onboarding, unlock, kunci otomatis, kamera)

- **Lokasi:**
  - Cold start: `di/AppContainer.kt:43` membuat `KeyVault()`, dan `data/crypto/KeyVault.kt:36` memanggil `KeyStore.getInstance(...).load(null)`. Ini dijalankan dari `SmartMoneyApp.kt:17` di `onCreate`, yaitu main thread.
  - `data/crypto/AppLockController.kt:49-56`: `start()` dijalankan di `appScope` yang memakai `Dispatchers.Main` (`SmartMoneyApp.kt:10`). Di dalamnya ada `keyVault.hasPepperKey()` (`KeyVault.kt:40`) dan pembacaan prefs.
  - Onboarding: `data/crypto/AppLockController.kt:59-63` (`initialize`) menjalankan `DatabaseFactory.delete(context)` (I/O berkas) dan `keyVault.ensurePepperKey()` (`KeyVault.kt:43-50`, pembuatan kunci Keystore, StrongBox dicoba dulu). Dipanggil dari `feature/onboarding/SetupViewModel.kt:39-41` di `viewModelScope`.
  - Unlock: `data/crypto/AppLockController.kt:84` dan `:149-150` memanggil `openScope`, yang membuka `System.loadLibrary("sqlcipher")` dan membangun Room di main thread (`data/db/AppDatabase.kt:199-222`). Hanya `unwrap` yang sudah berada di `withContext(Default)`.
  - Kunci otomatis: `data/crypto/AppLockController.kt:127-134` (`lockNow`) memanggil `scope.close()`, lalu `di/UnlockedScope.kt:36-40` memanggil `database.close()` secara sinkron. Pemanggilnya `di/AutoLockObserver.kt:19-24`, yaitu `onStart` di main thread.
  - Kamera: `feature/transactions/TransactionFormScreen.kt:113-114` memanggil `newCameraTarget`, yang menjalankan `deleteRecursively()` dan `mkdirs()` di cache (`core/ui/attachments/AttachmentIo.kt:56-57` dan `:79-83`) dari handler klik.
- **Dampak:** jeda terasa saat startup, unlock, onboarding, dan saat kunci. Lama Keystore tidak tetap dan bisa lama di perangkat tertentu, terutama saat StrongBox gagal lalu fallback. Ini belum ANR, tetapi jank yang jelas.
- **Saran:** bungkus operasi berkas dan `database.close()` dengan `withContext(Dispatchers.IO)`. Bungkus pembuatan kunci dengan `Dispatchers.Default`. Bangun `openScope` setelah kunci didapat, di luar main thread. `freshCacheDir` di IO.

### P-07 · Sedang · Daftar biasa non-lazy di dalam `verticalScroll`, tanpa key, sehingga semua baris dikomposisi sekaligus

- **Lokasi:**
  - `feature/hutang/HutangScreen.kt:72` (`verticalScroll`) dan `:117-129` (`ui.visible.forEachIndexed` di dalam `ListCard`).
  - `feature/hutang/DebtDetailScreen.kt:158` (`verticalScroll`), `:169`, `:179` (cicilan sampai tenor), dan `:198`. Semua tanpa key.
  - `feature/future/FutureScreen.kt:81` (`verticalScroll`), `:202` (`MonthList`, 12 sampai 24 baris), dan `:274` (`PlanSection`).
  - `feature/future/FutureMonthScreen.kt:59` (`verticalScroll`), dan `:122`, `:145`, `:161`, `:180` (empat daftar).
  - `feature/recurring/RecurringListScreen.kt:98` (`verticalScroll`), `:116`, dan `:141`.
  - `feature/wallets/WalletScreens.kt:151`. Skalanya kecil (jumlah wallet), jadi dampaknya rendah.
- **Dampak:** semua baris dikomposisi dan diukur sekaligus, tanpa virtualisasi. Tanpa `key`, Compose tidak bisa mencocokkan baris saat daftar berubah. Akibatnya seluruh daftar dikomposisi ulang. Ini terasa pada daftar hutang yang panjang.
- **Saran:** ganti dengan `LazyColumn` dan `items(key = ...)`. Pola `transactionGroups` (`core/ui/components/TransactionList.kt:141-174`) sudah ada dan bisa diikuti.

### P-08 · Sedang · Deskripsi grafik dan daftar turunan dibangun ulang di setiap komposisi

- **Lokasi:**
  - `core/ui/components/Charts.kt:58-73` (`BarChart`: `buildString` dengan `stringResource` dua belas kali), `:169-176` (`QuarterColumns`), `:225-232` (`DonutChart`: `sumOf` dan `joinToString`), dan `:299-305` (`BalanceChart`). Keempatnya tanpa `remember`.
  - `core/ui/components/Charts.kt:98`: `PathEffect.dashPathEffect(...)` dibuat setiap kali draw.
  - `feature/hutang/HutangScreen.kt:154`, `:168`, dan `:186`: palet di-parse ulang lewat `toComposeColor` (`core/ui/components/Components.kt:63`, `runCatching` plus `toColorInt`), dan list baru dibuat.
  - `feature/transactions/TransactionsScreen.kt:81-88` (palet `fallback`) dan `:121-128` (`sliceNames` dan mapping).
  - `feature/future/FutureScreen.kt:124` dan `:135`: `ui.plans.map { ... }` menghasilkan list baru setiap komposisi, sehingga `PlanSection` tidak bisa dilewati.
  - `feature/wallets/WalletScreens.kt:98-99` (filter di badan komposisi) dan `:298` (`typeLabels`).
  - `feature/settings/CategoriesScreen.kt:92` (filter kategori tanpa `remember`).
- **Dampak:** kecil per komposisi, tetapi dipicu setiap perubahan `ui`. Misalnya setiap ketukan filter atau setiap perubahan mode.
- **Saran:** `remember(input) { ... }` untuk string deskripsi dan list turunan. `remember` untuk palet dan `PathEffect`. Pindahkan perhitungan jumlah ke ViewModel bila memungkinkan.

### P-09 · Sedang · Pekerjaan per baris (pola N+1) dan kueri berulang pada aksi hutang dan posting berulang

- **Lokasi:**
  - `data/repository/DebtRepositories.kt:210`, `:214`, `:218-220`: untuk setiap bagian pembayaran, `requireDebtWithPaid` dijalankan dua kali (sekali untuk judul, sekali per bagian), lalu `walletDao().byId`, insert transaksi, insert bagian, dan update hutang.
  - `data/repository/DebtRepositories.kt:226`: `paymentCategoryId()` dipanggil per bagian, dan memakai dua kueri setiap kali.
  - `data/repository/DebtRepositories.kt:177-179` (`deletePlan`): `cancelBatchesOf` dipanggil per cicilan. Di dalamnya, `:265-273` menghapus baris satu per satu dan `:276-281` membaca ulang setiap hutang terdampak.
  - `data/repository/RecurringRepositories.kt:87`: `dao.postedKeys().any { ... }` memuat semua posting hanya untuk memeriksa satu periode. Indeks unik `(ruleId, period)` sudah ada (`data/db/Entities.kt:312`), jadi cukup `WHERE ruleId = :r AND period = :p`.
- **Dampak:** terbatas, karena jumlah cicilan dan batch kecil. Tetapi biayanya linear, dan semuanya berjalan dalam satu transaksi Room yang panjang.
- **Saran:** ambil data sekali di awal (`IN (...)`), gunakan `insertAll` untuk bagian, dan buat kueri terarah untuk posting berulang.

### P-10 · Rendah · State besar diteruskan utuh ke komponen kecil (state dibaca terlalu tinggi)

- **Lokasi:**
  - `feature/dashboard/DashboardScreen.kt:105`: satu `ui` untuk seluruh layar.
  - `feature/dashboard/DashboardScreen.kt:169` dan `:207`: `PeriodStepper(ui, ...)` menerima seluruh `DashboardUi`, padahal hanya butuh `selected`, `income.lastIndex`, dan `periodLabel`.
  - `feature/hutang/HutangScreen.kt:102-109` (`FilterSection(ui = ui)`), `:118` (`ChartSection(ui)`), dan `:153`.
- **Dampak:** perubahan kecil, misalnya memilih mode, mengomposisi ulang bagian lain yang tidak berubah. Dampaknya kecil, tetapi polanya membuat recomposition sulit dikontrol.
- **Saran:** teruskan hanya field yang dibutuhkan (primitif atau objek kecil). Atau pecah `UiState` per bagian dengan flow terpisah.

### P-11 · Rendah · Saldo dihitung oleh banyak pengumpul tanpa berbagi hasil; `observeWallet` memuat semua wallet untuk satu id

- **Lokasi:**
  - `data/db/Daos.kt:12-23` dan `:46`: `BALANCE_COLUMNS` dengan subkueri korelasi per wallet. Dibaca ulang setiap ada invalidasi `wallets` atau `transactions`. Indeks `(walletId, occurredAt)` dan `toWalletId` tersedia (`data/db/Entities.kt:65-66`), jadi per query relatif murah. Masalahnya jumlah pengumpulnya.
  - `data/repository/WalletRepositoryImpl.kt:26-27`: `observeWallet(id)` memuat semua wallet lalu `firstOrNull`.
  - `data/repository/WalletRepositoryImpl.kt:29`: `observeNetWorth()` memanggil `observeWallets()` lagi.
  - `feature/wallets/WalletsViewModel.kt:34-35`: dua query saldo di satu ViewModel.
- **Dampak:** kecil, dan terbatas pada layar yang sedang aktif.
- **Saran:** hitung `netWorth` dari list yang sama dengan `WalletRules.netWorth(list)` (`domain/usecase/WalletRules.kt:17`). `observeWallet` cukup memakai `balanceOf(id)` yang sudah ada (`data/db/Daos.kt:49-50`).

### P-12 · Rendah · Nilai turunan di model dihitung ulang setiap diakses, termasuk di dalam comparator

- **Lokasi:**
  - `feature/hutang/HutangViewModel.kt:45-54`: `Plan.paidCount`, `remaining`, `isPaid`, dan `dueDate` didefinisikan sebagai getter. `dueDate` memfilter list cicilan setiap kali dipanggil.
  - `feature/hutang/HutangViewModel.kt:199-201`: comparator memanggil `isPaid`, `urgency`, dan `dueDate` untuk setiap perbandingan.
  - `feature/hutang/HutangOverview.kt:76-79`: `outstandingOf` memanggil `remaining`.
- **Dampak:** kecil untuk puluhan cicilan, tetapi dibaca di dalam loop dan sort.
- **Saran:** jadikan nilai ini `val` yang dihitung sekali saat `HutangItem.Plan` dibuat.

### P-13 · Rendah · Setiap ucapan parsial memperbarui seluruh `Ui` chat, sehingga seluruh layar dikomposisi ulang

- **Lokasi:** `feature/chat/ChatViewModel.kt:181` (`onPartial` memperbarui `_ui` untuk setiap hasil parsial), dan `feature/chat/ChatScreen.kt:66` (`ui` untuk seluruh layar).
- **Dampak:** terbatas. Daftar pesan sudah diberi key (`feature/chat/ChatScreen.kt:121`), jadi yang dikomposisi ulang hanya bagian di luar daftar.
- **Saran:** pisahkan `partial` ke `StateFlow` sendiri, atau baca di composable kecil (misalnya bilah input) yang hanya menerima `partial`.

### P-14 · Rendah · Kumpulan kecil pekerjaan berlebih

- `data/repository/TransactionRepositoryImpl.kt:98-99`: setiap `save` memuat semua wallet dan semua kategori. Cukup `byId` untuk wallet dan kategori yang dipakai.
- `domain/assistant/understanding/llm/LlmIntentResolver.kt:85`: `Regex("\\s+")` dikompilasi setiap panggilan. Simpan sebagai konstanta.
- `feature/hutang/DebtLabels.kt:50`: `String.format` di jalur render label.
- `data/repository/RecurringRepositories.kt:70-78` (`observePending`): setiap aturan memfilter seluruh posting, O(aturan × posting). Kecil, tetapi bisa dikelompokkan sekali.

## 4. Bagian B: Separation of Concerns (diurutkan dari yang paling berat)

Aturan acuan: `docs/architecture/01 §2` (domain tanpa `android.*`, `androidx.room`, `data/`, `feature/`; data tanpa `feature/` dan Compose; feature tanpa `androidx.room` dan `data/` kecuali lewat `AppContainer` atau `UnlockedScope`).

### S-01 · Tinggi · Aturan keuangan berada di paket `feature/`, bukan di `domain/`

- **Lokasi:**
  - `feature/hutang/HutangOverview.kt:56-186`: `object HutangOverview` berisi `stats` (`:116-151`, termasuk perhitungan bunga tersisa di `:131-138`), `dueByMonth` (`:101-113`), `outstandingByCreditor` (`:85-94`), `bucketOf` (`:156-163`), `isOverdue` (`:70-73`), dan `matches` (`:170-185`). Komentar file (`:52-54`) menyatakan "murni Kotlin ... supaya bisa diuji". Itu alasan yang benar untuk domain, bukan untuk `feature/`. `DebtRules` dan `FutureForecaster` sudah ada di `domain/usecase/`.
  - `feature/future/FutureViewModel.kt:52-114` (`observeFutureUi`): penggabungan enam sumber dan penyusunan input forecast (`:95` dan `:100`) adalah tugas use case. Fungsi ini berdiri sebagai fungsi top-level di file ViewModel.
  - Duplikasi persentase: `feature/future/FutureMonthScreen.kt:212-213`, `feature/hutang/HutangOverview.kt:153-154`, `feature/hutang/HutangVisuals.kt:74`, dan `core/ui/components/Charts.kt:230` serta `:275`. Ada empat implementasi yang mirip.
- **Dampak:** aturan sulit ditemukan dan diuji tanpa melewati ViewModel. Persentase punya beberapa implementasi yang harus dijaga tetap sama.
- **Saran:** pindahkan ke `domain/usecase/` (misalnya `HutangSummary` dan `ObserveFuture`). Taruh satu fungsi persentase di `core/money`. ViewModel hanya memetakan hasil ke `UiState`.

### S-02 · Tinggi · ViewModel memegang aturan bisnis yang seharusnya berada di use case

- **Lokasi:**
  - `feature/hutang/HutangViewModel.kt:159-188` (`confirmPayMonth`): menyusun `DebtPayment` di ViewModel. Termasuk pemetaan dompet (`walletOf`), validasi (`DebtRules.partialIssue`), dan pembagian (`DebtRules.splitEvenly`).
  - `feature/hutang/HutangViewModel.kt:120-133` (`openPayMonth`): aturan dompet tunggal (`DebtRules.payerWallet`) dan pengisian sumber dana.
  - `feature/hutang/DebtFormViewModel.kt:85-106`: konversi bunga per bulan ke basis poin dan penyusunan jadwal, lalu `:246-270` memanggil aturan bunga dari `save`.
  - `feature/transactions/TransactionFormViewModel.kt:159-165` (`onDatePicked`): menggabungkan tanggal dan jam dengan zona waktu. Jam sudah ditangani `TransactionRules.withTimeOfDay` (dipanggil di `TransactionFormViewModel.kt:168-170`), tetapi aturan penggabungan tanggal belum ada di domain.
- **Dampak:** aturan yang seharusnya teruji di domain tertanam di ViewModel. `DebtFormViewModel` (297 baris) jadi sulit dipelihara.
- **Saran:** use case `PayMonth` di domain yang menerima pilihan dan menghasilkan `List<DebtPayment>`. Konversi bunga pindah ke `DebtRules`. Tambahkan `TransactionRules.withDate` untuk penggabungan tanggal.

### S-03 · Tinggi · Composable menjalankan aturan domain di setiap komposisi

- **Lokasi:**
  - `feature/hutang/DebtDetailScreen.kt:262-263` (`DebtCard`): `DebtRules.isOverdue` untuk status.
  - `feature/hutang/DebtDetailScreen.kt:293-300` (`PlanCard`): `totalInterest`, `outstanding`, penghitungan cicilan, `any { isOverdue }`, dan `allPaid`.
  - `feature/hutang/DebtDetailScreen.kt:313` (`monthlyCost`) dan `:323-324` (`InstallmentRow`): `isOverdue` per baris.
  - `feature/future/FutureMonthScreen.kt:185`: `forecast.debts.any { DebtRules.isOverdue }`.
  - `feature/hutang/HutangScreen.kt:164` dan `:175`: `Money.sum` dan pengecekan `paid > 0 || unpaid > 0`.
- **Dampak:** aturan tidak bisa diuji tanpa Compose, dan dihitung ulang di setiap komposisi (lihat P-08).
- **Saran:** ViewModel atau use case menyiapkan `status`, `remaining`, `interest`, dan `overdue` untuk setiap item. Composable hanya menampilkan.

### S-04 · Sedang · Navigasi membuat implementasi data secara langsung dan memetakan Flow

- **Lokasi:**
  - `navigation/HomeRoutes.kt:8` dan `:44`, serta `navigation/TransactionRoutes.kt:9` dan `:43`: mengimpor `data.speech.AndroidSpeechToText` dan membuatnya di dalam factory ViewModel.
  - `navigation/HomeRoutes.kt:47`: `scope.ai.observeConfig().map { it.model != null }` dipetakan di lapisan navigasi.
- **Dampak:** melanggar `docs/architecture/01 §2`, karena fitur tidak boleh memakai `data/` kecuali lewat `AppContainer` atau `UnlockedScope`. Ada dua tempat merangkai dependensi (DI dan navigasi).
- **Saran:** sediakan `SpeechToText` dari `AppContainer` atau `UnlockedScope`, dengan pola yang sama seperti `assistant` dan `assistantRemoteAllowed`. Pemetaan `aiModelSelected` pindah ke ViewModel atau ke repository (`observeReady()`).

### S-05 · Sedang · Dependensi terbalik: `data/` mengimpor `di/`

- **Lokasi:** `data/crypto/AppLockController.kt:10` (import `di.UnlockedScope`) dan `:31-32` (tipe `UnlockedScope` di konstruktor dan `scopeHolder`). Sebaliknya, `di/AppContainer.kt:5-21` mengimpor paket `data`. Ada siklus `di` ⇄ `data/crypto`.
- **Dampak:** `AppLockController` tidak bisa dipakai atau diuji tanpa `UnlockedScope` yang memuat database penuh. Padahal ia hanya butuh `dek` dan `close()`.
- **Saran:** antarmuka kecil, misalnya `OpenSession` dengan `dek` dan `close()`. `UnlockedScope` mengimplementasikannya. `AppLockController` menerima tipe itu.

### S-06 · Sedang · Tipe UI bersama didefinisikan di file layar dan dipakai lintas fitur

- **Lokasi:** `feature/wallets/WalletScreens.kt:88` (`data class UiEvent`). File ini adalah file Composable, tetapi tipenya dipakai oleh `feature/transactions/TransactionsViewModel.kt:23` (import dari `feature.wallets`), `:88`, dan `:90`, serta `feature/wallets/WalletDetailViewModel.kt:61-75`.
- **Dampak:** ViewModel bergantung pada file layar. Fitur Transaksi bergantung pada fitur Wallet.
- **Saran:** pindahkan ke `core/ui/state/`.

### S-07 · Sedang · Impor tidak terpakai di ViewModel (Compose, Android, dan ikon), serta satu KDoc yang tidak sesuai kode

- **Lokasi:**
  - 17 ViewModel mengimpor `androidx.compose.runtime.getValue`, misalnya `feature/dashboard/DashboardViewModel.kt:3`, `feature/transactions/TransactionsViewModel.kt:4-5`, `feature/wallets/WalletDetailViewModel.kt:3-4`, dan `feature/settings/DataViewModel.kt:3-4`. File-file itu tidak memakai delegasi `by`. Pemakaian `getValue` pada `Map` di `HutangViewModel.kt:167` tidak butuh impor ini.
  - `feature/wallets/WalletsViewModel.kt:3-5` mengimpor `android.content.Context`, `Composable`, dan `LaunchedEffect` yang tidak dipakai. KDoc di `:20` ("teksnya diambil lewat Context") tidak sesuai, karena tidak ada Context di kelas itu.
  - `feature/transactions/TransactionFormViewModel.kt:3` dan `feature/settings/CategoriesViewModel.kt:3` mengimpor `Icons.Rounded.Category`. Di kedua berkas ada juga `domain.model.Category` dengan nama yang sama (`:18` dan `:12`).
  - `feature/transactions/TransactionsViewModel.kt:3` mengimpor `androidx.compose.foundation.lazy.items` yang tidak dipakai.
- **Dampak:** ViewModel terlihat bergantung pada Compose dan Android padahal tidak. Nama `Category` yang bentrok membingungkan pembaca.
- **Saran:** hapus impor yang tidak dipakai. Aktifkan peringatan `UnusedImport` di lint atau ktlint bila belum aktif.

### S-08 · Sedang · Layar tidak punya bagian stateless (`…Content`) dan pratinjau

- **Lokasi:** di `feature/` hanya ada satu kemunculan `fun …Content(` atau `@Preview` (`feature/future/FutureMonthScreen.kt`). Semua layar utama, yaitu Dashboard, Transaksi, Hutang, Future, dan Wallet, belum punya pemisahan stateful dan stateless.
- **Dampak:** layar tidak bisa diuji atau dipratinjau tanpa ViewModel dan `UnlockedScope`. Ini juga yang membuat P-08 sulit dipantau. Temuan V1 pada audit 2026-10-14 masih terbuka.
- **Saran:** ekstrak `XxxContent(state, onEvent)` untuk layar utama. Tambahkan `@Preview` terang dan gelap, sesuai `docs/architecture/06 §8`.

### S-09 · Rendah · Pecahan file, ukuran berkas, dan KDoc yang basi

- `data/repository/DebtRepositories.kt` (401 baris) memuat dua repository, `DebtRepositoryImpl` dan `IncomePlanRepositoryImpl` (`:308`). CLAUDE.md meminta sekitar 400 baris dan pemecahan per komponen.
- `data/backup/BackupValidator.kt` (403 baris), juga di atas batas.
- `data/repository/DebtRepositories.kt:166-174`: dua KDoc berurutan di `deletePlan`. KDoc pertama (`:166-170`) menjelaskan perilaku lama dan tidak lagi cocok dengan kode. Hapus salah satunya.
- `feature/future/FutureViewModel.kt:52-54`: KDoc `observeFutureUi` menyebut "kartu di Beranda". Hanya `FutureViewModel.kt:126` yang memakai fungsi ini. Kartu itu belum ada.
- `feature/wallets/WalletsViewModel.kt:20`: KDoc tentang Context (lihat S-07).

## 5. Bagian C: Temuan ketepatan (di luar fokus, tetapi ditemukan saat audit)

- **K-01. Tanggal ditangkap sekali saat ViewModel dibuat.** `feature/future/FutureViewModel.kt:126-127` memanggil `clock.today()` sekali, dan `feature/recurring/RecurringListViewModel.kt:32` memanggil `observePending(clock.today())` sekali. ViewModel hidup selama `UnlockedScope`, bisa berjam-jam. Setelah ganti hari atau bulan, proyeksi dan daftar tagihan jatuh tempo memakai tanggal lama. `DashboardViewModel` dan `TransactionsViewModel` sudah benar karena menghitung per emisi. Saran: pancarkan ulang tanggal saat `ON_RESUME` atau saat pergantian hari.
- **K-02. Pembaruan state tidak atomik.** `feature/hutang/DebtDetailViewModel.kt:82`: `local.value = local.value.copy(wallets = activeWallets())`. `local.value` dibaca sebelum `activeWallets()` (suspend) selesai. Perubahan `local` selama suspend (misalnya `pickingWallet` atau `partialDigits`) bisa tertimpa. Saran: ambil dompet dulu, lalu `local.update { it.copy(wallets = wallets) }`.
- **K-03. DEK disimpan sebagai `String` heksadesimal.** `data/db/AppDatabase.kt:228-230` mengubah DEK menjadi `String`. Salinan ini tidak bisa dinolkan. `di/UnlockedScope.kt:39` hanya menolkan array aslinya. Ini di luar cakupan performa, tetapi perlu ditinjau pemilik karena CLAUDE.md menuntut rahasia tidak bocor.
- **K-04. Lint sudah diketahui.** `core/ui/attachments/AttachmentIo.kt:38` memakai `readNBytes(Int)` (API 33) dengan minSdk 29. Tidak disentuh di audit ini, sesuai instruksi.

## 6. Yang sudah baik

- Semua `LazyColumn` yang memakai `items` sudah memakai `key`. Untuk transaksi, `contentType` juga ada: `core/ui/components/TransactionList.kt:147-152`, `feature/chat/ChatScreen.kt:121`, `feature/settings/AiScreens.kt:158`, `feature/settings/CategoriesScreen.kt:133` dan `:341`, `feature/transactions/TransactionsScreen.kt:144`.
- Pengumpulan state konsisten memakai `collectAsStateWithLifecycle` (`MainActivity.kt:28`, `navigation/AppRoot.kt:47-49`, dan semua layar). `stateInUi` memakai `WhileSubscribed(5_000)` (`core/ui/state/UiState.kt:10` dan `:14`), sehingga flow berhenti saat layar tidak tampak.
- Kripto berat di `Dispatchers.Default` (`data/crypto/AppLockController.kt:64,82,102,110,117,148,165`, `data/backup/Backup.kt:69,121`). I/O berkas dan jaringan di `Dispatchers.IO` (`core/ui/attachments/AttachmentIo.kt:27,63`, `data/ai/AiClient.kt:124`).
- Indeks Room sesuai pola kueri (`data/db/Entities.kt:63-67,210-213,268-271,312`). Kueri kuartal digabung dalam satu SQL (`data/db/Daos.kt:133-134`).
- Metadata lampiran dipisah dari BLOB untuk daftar (`data/db/AttachmentDaos.kt:20-24`, `observeMeta`).
- Format tanggal dibuat sekali sebagai `DateTimeFormatter` tetap (`core/time/Format.kt:22-27`, `:58-59`).
- Daftar hari di-`remember` (`feature/dashboard/DashboardScreen.kt:106`, `feature/transactions/TransactionsScreen.kt:89`, `feature/wallets/WalletScreens.kt:193`).
- Uang selalu `Long` (ADR-004). Domain tidak mengimpor `android.*`, `androidx.room`, `data/`, atau `feature/`.
- Layar tidak mengimpor `data/` atau `androidx.room`, kecuali navigasi (S-04). Setiap ViewModel berada di berkasnya sendiri.
- Tidak ada `runBlocking`, `GlobalScope`, atau `Thread.sleep` di kode produksi.
- Galat memakai `UserMessageException(MsgKey)` dan `UiText`, sesuai CLAUDE.md.

## 7. Batasan dan berkas yang belum dibaca baris per baris

Belum dibaca baris per baris, hanya lewat pencarian pola:
- `domain/usecase/FutureForecaster.kt` dan `Stats.kt`.
- `domain/assistant/understanding/**` dan `data/ai/*` (kecuali yang disebut).
- `feature/onboarding/*`, `feature/settings/*` (kecuali yang disebut), dan `core/ui/components/*` selain `Charts.kt` dan `TransactionList.kt`.

Asumsi skala tidak diuji dengan data nyata.

Status temuan audit 2026-10-14 yang terlihat di kode saat ini:
- **V1** (pemisahan Content dan pratinjau) masih terbuka. Lihat S-08.
- **U2** (PIN sebagai `CharArray`) sebagian sudah dikerjakan: `feature/lock/LockViewModel.kt` memakai `CharArray`.
- **B3-B7** (pindah aturan ke domain: `Stats.periods`, `CategoryRules.transferTargets` dipakai di `CategoriesViewModel.kt:51`, `InitializeApp` dipakai di `di/AppContainer.kt:60`) terlihat sudah dikerjakan. Namun S-01 sampai S-03 adalah aturan baru yang belum tercakup.

## 8. Urutan kerja yang disarankan

1. **P-01, P-02, P-03.** Satu paket: batas ukuran cadangan dan tes ekspor-impor 60 MiB, lalu kueri id untuk lampiran dan ekspor sebagai stream. Ini paling mendesak karena menyangkut data pengguna.
2. **S-01, S-02, S-03.** Pindahkan aturan ke `domain/usecase/`, lalu tambahkan tes unit di `src/test` (mengikuti pola `StatsTest` dan `RulesTest`).
3. **P-04 dan P-05.** Agregasi di SQL, dan pisahkan tahap dasar dari filter, dengan `flowOn(Dispatchers.Default)`.
4. **P-06.** Pindahkan operasi Keystore, berkas, dan `close()` dari main thread.
5. **P-07 dan P-08.** `LazyColumn` dengan key, dan `remember` untuk deskripsi grafik serta daftar turunan.
6. **S-04, S-05, S-06.** Perbaiki arah dependensi (navigasi, `data` ke `di`, `UiEvent`).
7. Sisanya (P-09 sampai P-14, S-07 sampai S-09, K-01 sampai K-04) bisa dikerjakan bersamaan dengan perubahan di area yang sama.

Verifikasi yang disarankan setelah perbaikan: `.\gradlew.bat :app:testDebugUnitTest` untuk aturan yang dipindah, dan `.\scripts\test-avd.ps1` untuk tes instrumented. Untuk performa, gunakan Layout Inspector atau Macrobenchmark pada Dashboard dan Hutang dengan data uji yang besar.
