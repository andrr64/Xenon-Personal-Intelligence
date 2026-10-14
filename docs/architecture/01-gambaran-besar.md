# 01 — Gambaran Besar Arsitektur

> **Intinya:** kode dibagi tiga lapis (UI, Domain, Data). Layar tidak pernah bicara langsung ke database; ia selalu lewat ViewModel dan Repository.
> Semua data mengalir sebagai `Flow`, jadi kalau data berubah, layar ikut berubah sendiri.

## 1. Analogi restoran

| Di restoran | Di aplikasi | Tugasnya |
|-------------|-------------|----------|
| Meja & menu | **Screen / Composable** | Menampilkan, menerima ketukan |
| Pelayan | **ViewModel** | Menyimpan keadaan layar, meneruskan pesanan |
| Koki | **Use case** | Menjalankan aturan (validasi, hitung) |
| Manajer gudang | **Repository** | Tahu cara mengambil/menyimpan bahan |
| Gudang | **Database (Room + SQLCipher)** | Tempat data tinggal |
| Kunci gudang | **AppLock + KeyVault** | Hanya membuka gudang kalau orang yang benar datang |

Aturan: pelanggan tidak boleh masuk gudang. Layar tidak boleh memanggil DAO.

## 2. Tiga lapis dan aturan dependensi

```
┌──────────────────────────────────────────────────────────────┐
│ UI  (feature/*, navigation/, core/ui/)                       │
│ Compose, ViewModel, UiState                                  │
│ boleh memakai: domain, core                                  │
└──────────────────────────────┬───────────────────────────────┘
                               ▼
┌──────────────────────────────────────────────────────────────┐
│ DOMAIN  (domain/)   Kotlin murni, TANPA import android.*     │
│ model, interface repository, use case                        │
│ boleh memakai: core (Money, waktu, hasil)                    │
└──────────────────────────────▲───────────────────────────────┘
                               │ implementasi interface
┌──────────────────────────────┴───────────────────────────────┐
│ DATA  (data/)  Room, DataStore, kripto, jaringan, backup     │
│ boleh memakai: domain, core                                  │
└──────────────────────────────────────────────────────────────┘
```

| Lapisan | **Boleh** import | **Tidak boleh** import |
|---------|------------------|------------------------|
| `domain/` | `kotlin.*`, `kotlinx.coroutines.*`, `java.time.*`, `core/` | `android.*`, `androidx.*`, `androidx.room.*`, `okhttp3.*`, `data/`, `feature/` |
| `data/` | `domain/`, `core/`, Room, DataStore, OkHttp, Tink, SQLCipher | `feature/`, `androidx.compose.*` |
| `feature/` | `domain/`, `core/`, Compose, Navigation, Lifecycle | `data/` (kecuali lewat `AppContainer`/`UnlockedScope`), `androidx.room.*` |

> Cara mengecek cepat: cari `import androidx.room` di folder `domain/` dan `feature/`. Hasilnya harus kosong.

## 3. Struktur folder (kanonik)

Semua jalur di bawah relatif terhadap `app/src/main/java/com/andreas/smartmoney/`.

```
SmartMoneyApp.kt             Application: membuat AppContainer
MainActivity.kt              Satu-satunya Activity. Memasang "gerbang" (AppRoot)

di/
  AppContainer.kt            Pabrik objek tingkat aplikasi (selalu ada)
  UnlockedScope.kt           Pabrik objek yang hanya ada saat DB terbuka

core/                        Alat kecil yang dipakai semua lapisan
  money/   Money.kt  MoneyFormat.kt  MoneyParser.kt
  time/    AppClock.kt  QuarterRange.kt  DateRange.kt
  result/  AppResult.kt  AppError.kt
  ui/theme/       Theme.kt Color.kt Type.kt MoneyColors.kt
  ui/components/  AmountText.kt EmptyState.kt CategoryIcon.kt
                  QuarterBarChart.kt DonutChart.kt SecretTextField.kt

domain/
  model/       Wallet.kt Category.kt Transaction.kt QuarterTotals.kt TxStats.kt
               AiModels.kt (AiCredential, AiRequest, ...)
  repository/  WalletRepository.kt CategoryRepository.kt TransactionRepository.kt
               AiSettingsRepository.kt BackupRepository.kt
  usecase/     SaveTransaction.kt DeleteTransactionWithUndo.kt InitializeApp.kt
               ObserveDashboard.kt ManageCategory.kt TestAiCredential.kt ...

data/
  db/          AppDatabase.kt DatabaseFactory.kt  Seeds.kt
    entity/    WalletEntity.kt CategoryEntity.kt TransactionEntity.kt
               AiCredentialEntity.kt AiProviderConfigEntity.kt
    dao/       WalletDao.kt CategoryDao.kt TransactionDao.kt AiDao.kt
  repository/  *RepositoryImpl.kt
  prefs/       AppPreferences.kt
  crypto/      KeyVault.kt WrappedKey.kt KdfParams.kt Argon2.kt
               PinPolicy.kt PinThrottle.kt AppLockController.kt
  backup/      BackupCodec.kt BackupCrypto.kt RestoreApplier.kt RecoveryCode.kt
  ai/          AiProvider.kt OpenAiCompatibleClient.kt AnthropicClient.kt
               GeminiClient.kt ErrorClassifier.kt CredentialPool.kt
               FailoverExecutor.kt UrlRules.kt

feature/
  onboarding/  SplashGate IntroScreen FeaturesScreen SetupScreen + ViewModel
  lock/        LockScreen LockViewModel
  dashboard/   DashboardScreen DashboardViewModel
  wallets/     WalletsScreen WalletDetailScreen + ViewModel
  transactions/ TransactionsScreen TransactionFormScreen + ViewModel
  settings/    SettingsScreen
    security/  categories/  ai/  data/
  about/       AboutScreen

navigation/    Routes.kt  MainScaffold.kt  AppNavHost.kt  AppRoot.kt
```

Di luar kode: ikon kategori ada di `app/src/main/res/drawable/ic_cat_*.xml`; skema database di `app/schemas/`.

## 4. Dua objek penting: `AppContainer` dan `UnlockedScope`

Masalah: database terenkripsi **tidak bisa dibuka sebelum kunci tersedia**. Jadi kita tidak boleh membuat Repository saat aplikasi baru mulai.

Solusi: dua lapis objek.

| Objek | Hidup kapan | Isinya |
|-------|-------------|--------|
| `AppContainer` | Selama proses aplikasi hidup | `AppPreferences`, `KeyVault`, `AppLockController`, `AppDispatchers`, `AppClock`, OkHttp client |
| `UnlockedScope` | **Hanya** selama aplikasi terbuka kuncinya | `AppDatabase`, semua Repository, semua Use case, `ViewModelStore` sendiri |

```kotlin
// di/AppContainer.kt  (bentuk kerangka)
class AppContainer(context: Context) {
    val dispatchers = AppDispatchers()
    val clock: AppClock = SystemAppClock()
    val prefs = AppPreferences(context)
    val keyVault = KeyVault(context, dispatchers)
    val lock = AppLockController(prefs, keyVault, dispatchers, clock) { dek -> openScope(context, dek) }

    /** null saat terkunci. Diisi saat berhasil dibuka, dikosongkan saat dikunci. */
    val scope: StateFlow<UnlockedScope?> get() = lock.scope
}

// di/UnlockedScope.kt
class UnlockedScope(
    val database: AppDatabase,
    val walletRepo: WalletRepository,
    val categoryRepo: CategoryRepository,
    val txRepo: TransactionRepository,
    val aiRepo: AiSettingsRepository,
    val backupRepo: BackupRepository,
    // use case dibuat di sini juga
) : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()

    /** URUTAN WAJIB: bersihkan ViewModel dulu, baru tutup database. */
    fun close() {
        viewModelStore.clear()   // 1. semua ViewModel mati, coroutine-nya berhenti
        database.close()         // 2. baru database ditutup
    }
}
```

Mengapa `ViewModelStore` sendiri? Supaya **semua** ViewModel dijamin mati sebelum database ditutup. Kalau tidak, ViewModel lama bisa masih mengumpulkan `Flow` dari database yang sudah tertutup lalu crash. 🔎 **VERIFIKASI** di spike M0: `NavHost` bekerja benar dengan `LocalViewModelStoreOwner` buatan sendiri.

## 5. Cara layar mendapat ViewModel

```kotlin
// navigation/AppRoot.kt  (kerangka)
@Composable
fun AppRoot(container: AppContainer) {
    val state by container.lock.state.collectAsStateWithLifecycle()
    when (val s = state) {
        AppLockState.Booting        -> Unit                       // splash sistem masih tampil
        AppLockState.NeedsOnboarding -> OnboardingFlow(container)
        is AppLockState.Locked      -> LockScreen(container, s)
        is AppLockState.Unlocked    -> CompositionLocalProvider(
            LocalViewModelStoreOwner provides s.scope
        ) { MainScaffold(s.scope) }
        is AppLockState.Fatal       -> FatalErrorScreen(container, s.reason)
    }
}
```

`MainScaffold` memberikan `UnlockedScope` ke layar-layar lewat `viewModel(factory = ...)`. ViewModel menerima **interface repository** (domain), bukan kelas data.

## 6. Pola satu layar (UDF)

```
          ┌───────────── UiState ─────────────┐
          ▼                                    │
     [ Screen ]  ── event (ketukan) ──►  [ ViewModel ] ──► Use case / Repository
     (menggambar)                         StateFlow<UiState>      │
          ▲                                                        ▼
          └────────────── Flow dari database ◄────────────────── Room
```

Tiga kata kunci: **state turun, event naik, tidak ada jalur lain.**

```kotlin
// Template: satu layar = satu UiState + satu sealed Event + satu ViewModel
data class DashboardUiState(
    val isLoading: Boolean = true,
    val netWorth: Money = Money.ZERO,
    val year: Int,
    val availableYears: List<Int> = emptyList(),
    val incomeByQuarter: List<Money> = List(4) { Money.ZERO },   // Q1..Q4
    val expenseByQuarter: List<Money> = List(4) { Money.ZERO },
    val recent: List<TransactionItem> = emptyList(),
    val error: UiText? = null,
)

sealed interface DashboardEvent {
    data class YearSelected(val year: Int) : DashboardEvent
    data class TransactionClicked(val id: Long) : DashboardEvent
}

class DashboardViewModel(private val observeDashboard: ObserveDashboard, clock: AppClock) : ViewModel() {
    private val year = MutableStateFlow(clock.today().year)

    val state: StateFlow<DashboardUiState> = year
        .flatMapLatest { y -> observeDashboard(y) }          // Flow dari database
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState(year = year.value))

    fun onEvent(e: DashboardEvent) { when (e) { is DashboardEvent.YearSelected -> year.value = e.year; else -> Unit } }
}
```

Aturan layar:
1. Composable **tidak punya logika bisnis**; ia hanya menggambar `UiState` dan memanggil `onEvent`.
2. Composable "layar" (stateful) memegang ViewModel; Composable "isi" (stateless) hanya menerima `UiState` + lambda. Yang stateless inilah yang di-`@Preview` dan diuji.
3. Satu layar tidak membaca layar lain; komunikasi lewat data di database atau argumen rute.

## 7. Domain: model dan kontrak

```kotlin
// core/money/Money.kt
@JvmInline value class Money(val minor: Long) {
    operator fun plus(o: Money)  = Money(Math.addExact(minor, o.minor))
    operator fun minus(o: Money) = Money(Math.subtractExact(minor, o.minor))
    operator fun unaryMinus()    = Money(Math.negateExact(minor))
    companion object {
        val ZERO = Money(0)
        const val MAX_PER_TRANSACTION = 1_000_000_000_000L   // Rp 1 triliun per transaksi
    }
}

// domain/model/Transaction.kt
enum class TxType { INCOME, EXPENSE, TRANSFER }
enum class TxSource { USER, AI }

data class Transaction(
    val id: Long, val type: TxType, val amount: Money,
    val walletId: Long, val toWalletId: Long?, val categoryId: Long?,
    val note: String, val occurredAt: Instant, val createdAt: Instant, val updatedAt: Instant,
    val source: TxSource,
)
```

```kotlin
// domain/repository/TransactionRepository.kt
interface TransactionRepository {
    fun observeRecent(limit: Int): Flow<List<TransactionItem>>
    fun observe(filter: TxFilter): Flow<List<TransactionItem>>
    fun observeByWallet(walletId: Long): Flow<List<TransactionItem>>
    fun observeQuarterTotals(year: Int): Flow<QuarterTotals>
    fun observeAvailableYears(): Flow<List<Int>>
    fun observeFlowTotals(walletId: Long?, range: DateRange?): Flow<FlowTotals>   // income & expense
    fun observeStats(range: DateRange, walletId: Long? = null): Flow<TxStats>

    suspend fun add(draft: TransactionDraft): AppResult<Long>
    suspend fun update(id: Long, draft: TransactionDraft): AppResult<Unit>
    suspend fun delete(id: Long): AppResult<DeletedTransaction>        // dipakai untuk "Urungkan"
    suspend fun restore(deleted: DeletedTransaction): AppResult<Unit>
}

interface WalletRepository {
    fun observeWallets(): Flow<List<WalletWithBalance>>
    fun observeWallet(id: Long): Flow<WalletWithBalance?>
    fun observeNetWorth(): Flow<Money>
    suspend fun create(draft: WalletDraft): AppResult<Long>
    suspend fun update(id: Long, draft: WalletDraft): AppResult<Unit>
    suspend fun archive(id: Long): AppResult<Unit>        // GAGAL bila saldo != 0
    suspend fun deleteIfEmpty(id: Long): AppResult<Unit>  // GAGAL bila ada transaksi
}
```

**Kapan membuat use case?** Hanya bila ada aturan atau menggabungkan beberapa sumber. Kalau hanya meneruskan satu panggilan repository, panggil repository langsung dari ViewModel.

| Use case | Alasan ada |
|----------|-----------|
| `SaveTransaction` | Validasi (jumlah, wallet, kategori, transfer) lalu `add` atau `update` |
| `DeleteTransactionWithUndo` | Menghapus dan menyimpan data untuk "Urungkan" |
| `ObserveDashboard` | Menggabungkan 3 Flow jadi satu `DashboardUiState` |
| `InitializeApp` | Urutan: buat DEK, buat DB, seed, buat wallet pertama, tandai selesai |
| `ManageCategory` | Aturan arsip/pindah/hapus kategori |
| `TestAiCredential` | Urutan Tes dan pembaruan status key |
| `CreateBackup`, `RestoreBackup` | Alur panjang dengan validasi |

## 8. Hasil dan error: tanpa exception lintas lapisan

```kotlin
// core/result/AppResult.kt
sealed interface AppResult<out T> {
    data class Ok<T>(val value: T) : AppResult<T>
    data class Err(val error: AppError) : AppResult<Nothing>
}

sealed interface AppError {
    data class Validation(val field: String, val code: ValidationCode) : AppError
    data object NotFound : AppError
    data class Conflict(val code: ConflictCode) : AppError   // mis. SALDO_BUKAN_NOL, KATEGORI_DIPAKAI
    data class Storage(val cause: Throwable) : AppError      // database/berkas
    data class Crypto(val code: CryptoCode) : AppError       // PIN_SALAH, KEYSTORE_HILANG, ...
    data class Ai(val failure: AiFailure) : AppError
}
```

- Repository dan use case **mengembalikan** `AppResult`; tidak melempar error bisnis.
- ViewModel mengubah `AppError` menjadi `UiText` (teks ramah, dari `strings.xml`) untuk ditampilkan.
- Pesan error **tidak pernah** memuat PIN, kunci, API key, atau isi catatan keuangan.

## 9. Coroutine dan thread

| Pekerjaan | Dispatcher | Catatan |
|-----------|-----------|---------|
| Query Room (`suspend`, `Flow`) | Bawaan Room | Sudah aman dipanggil dari main |
| Argon2id, HKDF, PBKDF2, enkripsi backup | `dispatchers.cpu` (`Dispatchers.Default`) | Berat; jangan di main |
| Baca/tulis berkas backup | `dispatchers.io` (`Dispatchers.IO`) | |
| Permintaan jaringan AI | `dispatchers.io` | OkHttp memakai thread sendiri; bungkus dengan `suspendCancellableCoroutine` atau pustaka `await` |

`AppDispatchers` disuntik lewat konstruktor supaya test bisa menggantinya. Gunakan `Flow.stateIn(... WhileSubscribed(5_000))` untuk state layar.

## 10. Tiga alur lengkap (langkah demi langkah)

### Alur A — Aplikasi dibuka (cold start)
1. `MainActivity.onCreate` memanggil `installSplashScreen()` dan menahan splash selama `lock.state == Booting`.
2. `AppLockController.start()` membaca `AppPreferences`: `onboardingDone`, `pinEnabled`, parameter `W`.
3. `onboardingDone == false` → state `NeedsOnboarding`.
4. `pinEnabled == true` → state `Locked` (layar PIN).
5. `pinEnabled == false` → `KeyVault.unlockWithoutPin()` → DEK → `openScope(dek)` → state `Unlocked(scope)`.
6. `AppRoot` melihat state dan menggambar layar yang sesuai; splash dilepas.

### Alur B — Pengguna menambah transaksi
1. Di Dashboard, pengguna menekan FAB → navigasi ke `TransactionFormRoute`.
2. `TransactionFormViewModel` memuat daftar wallet dan kategori (Flow).
3. Pengguna mengisi form; setiap ketikan memanggil `onEvent(AmountChanged(...))`; `UiState` diperbarui.
4. Tekan **Simpan** → `onEvent(Save)` → ViewModel memanggil `SaveTransaction(draft)`.
5. `SaveTransaction` memvalidasi (jumlah > 0 dan ≤ `MAX_PER_TRANSACTION`, wallet ada, kategori sesuai jenis, dst.).
6. Gagal → mengembalikan `AppResult.Err(Validation(...))` → ViewModel menaruh pesan di `UiState` → kolom menampilkan error.
7. Lolos → `TransactionRepository.add` → DAO `INSERT` di dalam transaksi Room.
8. Room memberitahu semua `Flow` yang membaca tabel `transactions`.
9. Dashboard, Wallets, dan Transactions otomatis menerima data baru dan menggambar ulang. **Tidak ada kode refresh manual.**
10. Layar form menutup (`navController.popBackStack()`).

### Alur C — Aplikasi dikunci otomatis
1. Aplikasi masuk background → `ProcessLifecycleOwner` ON_STOP → catat `elapsedRealtime`.
2. Kembali ke depan (ON_START). Selisih waktu ≥ batas auto-lock → `lock.lockNow()`.
3. `lockNow()` mengubah state ke `Locked`. `AppRoot` langsung berhenti menggambar `MainScaffold`.
4. Setelah itu `scope.close()` dipanggil: `viewModelStore.clear()` lalu `database.close()`.
5. DEK di memori diisi nol. Layar PIN tampil.

## 11. Konvensi

| Hal | Aturan |
|-----|--------|
| Nama tabel | jamak, huruf kecil: `wallets`, `categories`, `transactions` (hindari kata tercadang SQL) |
| Waktu | `Long` epoch milidetik UTC di database; `Instant` di domain; `LocalDate` hanya untuk tampilan dan pengelompokan |
| String UI | Selalu `strings.xml` (Bahasa Indonesia); tidak ada teks di dalam Composable |
| Nama Composable | `PascalCase`; layar berakhiran `Screen`, isi stateless berakhiran `Content` |
| Logging | Hanya `Log.d` di build debug lewat pembungkus `AppLog`; **dilarang** mencatat nominal, catatan, PIN, kunci |
| Komentar kode | Hanya untuk "mengapa", bukan "apa". Aturan kripto wajib dikomentari alasannya |
| Test | Satu file test per kelas penting; nama `fungsi_kondisi_hasil` |

## 12. Yang sengaja **tidak** ada di v1

Hilt/Koin (pakai DI manual), multi-module, Paging 3, multi-currency, sinkronisasi cloud, transaksi berulang, anggaran, fitur AI pemakai (catat cepat, insight). Alasan lengkap ada di ADR dan bagian trade-off dokumen system design.
