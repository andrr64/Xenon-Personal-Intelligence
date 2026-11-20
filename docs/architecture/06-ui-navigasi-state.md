# 06 — UI, Navigasi, State, dan Grafik

> **Intinya:** UI dibuat dengan Jetpack Compose dan **Material Design 3**. Ada dua tingkat navigasi: "gerbang" (apakah aplikasi sedang terkunci, belum diatur, atau terbuka) dan, di dalam yang terbuka, bottom navigation dengan 5 tab. Setiap layar punya satu `UiState` dan satu `ViewModel`.

## 1. Dua tingkat navigasi

```
TINGKAT 1 — GERBANG (AppRoot, bukan NavHost; memilih berdasarkan AppLockState)
  Booting ........ splash sistem tetap tampil
  NeedsOnboarding  Onboarding: Intro → Fitur → Setup
  Locked ......... LockScreen (PIN)
  Fatal .......... FatalErrorScreen (Restore / Reset)
  Unlocked ....... MainScaffold  ──┐
                                    ▼
TINGKAT 2 — UTAMA (NavHost di dalam MainScaffold)
  Bottom bar: [Beranda] [Wallets] [Transaksi] [Setting]   (About dibuka dari Setting › Tentang)
  Layar tumpukan: WalletDetail, TransactionForm, Security, Categories, AI, CredentialForm, Data
```

Mengapa dua tingkat? Supaya layar utama **tidak ada di layar sama sekali** saat terkunci (lihat dokumen 01 §5).

## 2. Daftar rute (type-safe, `kotlinx.serialization`)

```kotlin
// navigation/Routes.kt
@Serializable data object DashboardRoute
@Serializable data object WalletsRoute
@Serializable data class  WalletDetailRoute(val walletId: Long)
@Serializable data object TransactionsRoute
@Serializable data class  TransactionFormRoute(val txId: Long? = null, val walletId: Long? = null, val type: String? = null)
@Serializable data object SettingsRoute
@Serializable data object SecuritySettingsRoute
@Serializable data object CategorySettingsRoute
@Serializable data object AiSettingsRoute
@Serializable data class  CredentialFormRoute(val credentialId: Long? = null)
@Serializable data object DataSettingsRoute
@Serializable data object AboutRoute
```

Tab bawah dan ikonnya: Dashboard (`Home`), Wallets (`Wallet`), Transactions (`Receipt`/`SwapVert`), Setting (`Settings`). About bukan tab; barisnya ada di Setting (`Info`). Ikon M3 yang dipakai disimpan sebagai vektor drawable, bukan `material-icons-extended` penuh.

Perilaku tab: `launchSingleTop = true`, `restoreState = true`, `popUpTo(start) { saveState = true }`.

## 3. Daftar layar, UiState, dan event

Notasi: `Money` = nominal. Semua teks lewat `strings.xml`.

### 3.1 Onboarding

| Layar | Isi | Event |
|-------|-----|-------|
| Splash | Splash sistem (`core-splashscreen`) ditahan sampai `Booting` selesai | – |
| Intro "Hola, amigo" | Sapaan, satu kalimat tentang aplikasi | `Next` |
| Fitur-fitur | `HorizontalPager` 3–4 halaman (Catat, Wallet, Statistik, Aman) + indikator titik | `Next`, `Skip` |
| Setup | Nama wallet pertama, tipe, saldo awal; opsi "Atur PIN sekarang" | `Create` |

```kotlin
data class SetupUiState(
    val walletName: String = "Tunai", val walletType: WalletType = WalletType.CASH,
    val initialBalanceText: String = "0", val errors: Map<SetupField, UiText> = emptyMap(),
    val isWorking: Boolean = false,
)
```

### 3.2 Lock

```kotlin
data class LockUiState(
    val pinLength: Int = 0,             // jumlah digit yang sudah diketik (angka tidak disimpan di state)
    val attemptsFailed: Int = 0, val lockedUntilMillis: Long? = null,
    val isChecking: Boolean = false, val error: UiText? = null,
)
sealed interface LockEvent { data class Digit(val d: Int) : LockEvent; data object Delete : LockEvent; data object Submit : LockEvent }
```

PIN ketikan disimpan di `CharArray` dalam ViewModel (bukan di `UiState`), dan diisi nol setelah dipakai.

### 3.3 Dashboard

```kotlin
data class DashboardUiState(
    val isLoading: Boolean = true,
    val netWorth: Money = Money.ZERO,
    val year: Int,                                  // default tahun sekarang
    val availableYears: List<Int> = emptyList(),
    val incomeByQuarter: List<Money> = List(4) { Money.ZERO },
    val expenseByQuarter: List<Money> = List(4) { Money.ZERO },
    val recent: List<TransactionItem> = emptyList(), // 20 terbaru
)
sealed interface DashboardEvent { data class YearSelected(val year: Int) : DashboardEvent; data class OpenTransaction(val id: Long) : DashboardEvent; data object AddTransaction : DashboardEvent }
```

Tampilan: kartu **Total Kekayaan** (angka besar), pemilih tahun, lalu satu panel arus kas dengan dua mode **Bulan** (12 periode) dan **Kuartal** (4 periode). Panel berisi segmented toggle, panah periode sebelumnya/berikutnya, dua ubin Pemasukan/Pengeluaran untuk periode terpilih, dan grafik setahun dengan periode terpilih disorot. Kuartal dihitung dari jumlah tiga bulan, jadi konsisten dengan mode Bulan. Di bawahnya daftar transaksi terbaru; FAB "Catat".

### 3.4 Wallets

```kotlin
data class WalletsUiState(
    val netWorth: Money = Money.ZERO, val totalIncome: Money = Money.ZERO, val totalExpense: Money = Money.ZERO,
    val wallets: List<WalletWithBalance> = emptyList(), val isLoading: Boolean = true,
)
```

Aksi: Tambah transaksi, Tambah wallet, tap wallet → `WalletDetailRoute(id)`.

### 3.5 Wallet Detail

```kotlin
data class WalletDetailUiState(
    val wallet: WalletWithBalance? = null, val income: Money = Money.ZERO, val expense: Money = Money.ZERO,
    val transactions: List<TransactionItem> = emptyList(), val canArchive: Boolean = false,
)
```

Aksi: Tambah transaksi (wallet ini sudah terpilih), Edit wallet, Arsipkan (hanya bila saldo 0).

### 3.6 Transactions

```kotlin
data class TransactionsUiState(
    val filter: TxFilter = TxFilter(), val stats: TxStats? = null,
    val items: List<TransactionItem> = emptyList(), val isLoading: Boolean = true,
)
```

Bagian atas: **ringkasan** (kartu: pemasukan, pengeluaran, selisih, rata-rata harian, terbesar, jumlah) dan **grafik** (batang per bulan/kuartal; donat pengeluaran per kategori). Di bawah: daftar + filter (periode, kategori, wallet, jenis) dalam `ModalBottomSheet`. FAB "Tambah".

### 3.7 Form transaksi

```kotlin
data class TransactionFormUiState(
    val type: TxType = TxType.EXPENSE,
    val amountText: String = "", val walletId: Long? = null, val toWalletId: Long? = null,
    val categoryId: Long? = null, val note: String = "", val occurredAt: Instant,
    val wallets: List<Wallet> = emptyList(), val categories: List<Category> = emptyList(),
    val errors: Map<TxField, UiText> = emptyMap(), val isSaving: Boolean = false, val isEdit: Boolean = false,
)
```

Aturan validasi (diterapkan oleh `SaveTransaction`, ditampilkan per kolom):

| Kolom | Aturan |
|-------|--------|
| Jumlah | Wajib; angka bulat; > 0; ≤ `MAX_PER_TRANSACTION` |
| Wallet | Wajib; tidak diarsipkan |
| Wallet tujuan (transfer) | Wajib; berbeda dari wallet sumber |
| Kategori (pemasukan/pengeluaran) | Wajib; `kind` sama dengan jenis; tidak diarsipkan (kecuali sedang mengedit transaksi lama yang memakainya) |
| Catatan | ≤ 200 karakter |
| Tanggal | Bawaan sekarang; boleh antara 10 tahun lalu dan 1 tahun ke depan |

Pemilih kategori memiliki aksi **"+ Kategori baru"** (membuka bottom sheet editor kategori) tanpa meninggalkan form.

Input uang: tampilkan dengan pemisah ribuan saat mengetik (`35.000`), simpan sebagai teks mentah digit; parse dengan `MoneyParser` (membuang semua non-digit).

### 3.8 Setting

Daftar baris: **Keamanan**, **Kategori**, **AI**, **Data** (Backup/Restore, Reset), dan baris "Tampilan dan bahasa — *Still under development*" (tidak bisa diketuk).

### 3.9 Setting › Keamanan

```kotlin
data class SecuritySettingsUiState(
    val pinEnabled: Boolean, val autoLockMinutes: Int, val strength: PinStrength? = null,
    val step: PinSetupStep = PinSetupStep.Idle,   // Idle, EnterNew, ConfirmNew, EnterOld, Working
    val error: UiText? = null,
)
```

Aksi: aktifkan, ubah, matikan PIN (semua memakai alur 6.4–6.6 dokumen 03); pilih batas auto-lock.

### 3.10 Setting › Kategori
Dua tab (`Pengeluaran` / `Pemasukan`). Daftar `ListItem` (ikon berwarna + nama + jumlah transaksi). Editor `ModalBottomSheet`: nama, grid ikon dari `IconCatalog`, deretan warna. Menu per baris: Ubah, Arsipkan, Hapus (mengikuti aturan dokumen 02 §6.3).

### 3.11 Setting › AI
Lihat dokumen 05 §10. `AiSettingsUiState` berisi `activeProvider`, `model`, `availableModels`, `credentials: List<CredentialUi>` (label, key disamarkan, status, sisa cooldown, `testState`), `history`.

### 3.12 Setting › Data
Tombol **Backup**, **Restore**, **Reset aplikasi**; teks "Terakhir backup N hari lalu". Alur wizard Backup/Restore mengikuti dokumen 04 (dialog bertahap).

### 3.13 About

Teks tepat seperti ini:

| Elemen | Isi |
|--------|-----|
| Ikon aplikasi | `ic_launcher` |
| Nama | **Xenon** |
| Versi | **0.2.1** (dibaca dari `BuildConfig.VERSION_NAME`) |
| Pembuat | **Derza Andreas** |
| Lisensi | Daftar singkat pustaka pihak ketiga (SQLCipher dll.) |

## 4. Tema dan Material 3

| Aturan | Detail |
|--------|--------|
| Pembungkus | Satu `XenonTheme` membungkus `MaterialTheme` (color scheme, typography, shapes) |
| Warna | Dynamic color di Android 12+; skema terang/gelap cadangan dari warna seed untuk Android 10–11; mengikuti mode sistem |
| Dilarang | Warna hard-coded di layar. Selalu `MaterialTheme.colorScheme.*` atau `MoneyColors` |
| Warna uang | `MoneyColors.income` (hijau/tertiary) dan `MoneyColors.expense` (merah/error) lewat ekstensi tema. **Selalu disertai tanda `+`/`−` atau ikon** (aksesibilitas buta warna) |
| Tipografi | `displaySmall` Total Kekayaan, `titleMedium` judul kartu, `bodyMedium` isi, `labelSmall` keterangan |
| Edge-to-edge | `enableEdgeToEdge()`; inset ditangani `Scaffold` |
| Back prediktif | `android:enableOnBackInvokedCallback="true"` |
| Sentuh | Target minimal 48 dp |
| Layar besar | `NavigationRail` via `WindowSizeClass` ditunda ke setelah 1.0.0 |

Komponen M3 yang dipakai: `Scaffold`, `CenterAlignedTopAppBar`/`LargeTopAppBar`, `NavigationBar`, `FloatingActionButton`/`ExtendedFloatingActionButton`, `ElevatedCard`/`FilledTonalCard`, `ListItem`, `FilterChip`, `AssistChip`, `ModalBottomSheet`, `SnackbarHost`, `OutlinedTextField`, `DatePickerDialog`, `ExposedDropdownMenuBox`, `HorizontalPager`.

## 5. Komponen bersama (`core/ui/components/`)

Aturan lengkap, contoh kode, dan daftar periksa ada di [`docs/design-system.md`](../design-system.md). Semua layar **wajib** memakai komponen di bawah ini; jangan membuat tombol, kartu, atau ikon berlatar sendiri di layar. Jarak dan ukuran diambil dari `core/ui/theme/Dimens.kt` (`Spacing`, `Sizes`, `BadgeSize`), bukan angka lepas.

| Kelompok | Komponen | Aturan |
|----------|----------|--------|
| Ikon | `IconBadge`, `CategoryAvatar`, `WalletAvatar`, `TransferAvatar` | Satu bentuk: kotak membulat (32%). Ukuran hanya dari `BadgeSize` (XSmall 24, Small 32, Medium 44, Large 56, Hero 88). Warna dari `Tone` (Lavender, Mint, Peach, Rose, Neutral) atau warna kategori/wallet. Wallet memakai ikon sesuai jenisnya |
| Tombol | `AppButton(variant, size)`, `ActionIcon`, `AddFab`/`CatatButton` | Selalu pil. `Primary` satu per layar; `Tonal`, `Outline`, `Text` untuk aksi lain; `DangerSoft` membuka aksi merusak, `Danger` hanya di dialog konfirmasi. Tinggi `Large` 52 dp / `Medium` 44 dp |
| Kartu | `AppCard`, `SectionCard`, `ListCard` + `ListRow` + `ListDivider`, `PreviewHeaderRow`, `HeroCard`/`BalanceHero` | Putih, sudut `shapes.large`, tanpa bayangan, gaya pernyataan rekening: kartu saldo berkepala navy, `SectionCard` berkepala abu tipis; daftar memakai `ListCard` berisi `ListRow` |
| Status dan badge | `StatusPill`, `BadgeRow`, `InfoNote(kind)`, `ErrorBanner`, `SparkleIcon`, `UsageProgressBar`, `QuickShortcutPill` | Keterangan ringkas tampil sebagai badge berjajar (`BadgeRow`), bukan teks bersambung titik pemisah. Pesan penjelas dan galat form selalu lewat `InfoNote`/`ErrorBanner`, bukan teks merah lepas |
| Kosong | `EmptyState` (layar penuh), `EmptyHint` (di dalam bagian/form) | Bagian yang kosong **tidak boleh** hanya menampilkan label: jelaskan kenapa kosong dan beri aksi (mis. "Ke wallet" saat transfer tanpa wallet lain → "Tambah wallet") |
| Form | `AppTextField`, `SecretField`, `MoneyField`, `Dropdown`, `SuggestField`, `SelectField`, `FormSection`, `SegmentedChoice`, `PillChip`, `WalletPicker`, `CategoryPicker`, `CategoryEditorSheet`, `ColorChoices`, `CheckRow`, `AmountEntry` | Field berlatar putih, sudut `shapes.small`. Picker menampilkan `EmptyHint` sendiri bila daftarnya kosong |
| Kerangka | `ScreenHeader` (tab utama), `DetailScaffold` + `AppTopBar` (layar turunan), `BottomActionBar`, `FormScaffold` (layar form standar) | App bar menyatu dengan latar |
| Modal | `SoftDialog`, `ConfirmDialog`, `DialogText`, `AppBottomSheet`, `AppDatePickerDialog`, `AppTimePickerDialog` | Lencana ikon di tengah atas, tombol bertumpuk selebar dialog |
| Lainnya | `AmountText`, `QuarterColumns`/`MonthColumns`/`BarChart`/`GroupedBarChart`, `LegendDot`, `DonutChart`, `LoadingBox` | Nominal selalu bertanda `+`/`−` |

### Format uang

Buat `MoneyFormat` **sendiri** supaya hasilnya selalu sama di semua perangkat (format bawaan Java berbeda antar versi Android):

```kotlin
fun Money.formatRupiah(): String {
    val negative = minor < 0
    val digits = abs(minor).toString().reversed().chunked(3).joinToString(".").reversed()
    return (if (negative) "-Rp " else "Rp ") + digits       // contoh: Rp 1.234.567
}
```

## 6. Grafik (digambar dengan Canvas)

### 6.1 `QuarterBarChart`

Input:
```kotlin
@Composable fun QuarterBarChart(
    income: List<Money>,      // tepat 4 elemen: Q1..Q4
    expense: List<Money>,     // tepat 4 elemen
    modifier: Modifier = Modifier,
)
```

Cara menggambar:
1. `maxValue = max(semua nilai)`; jika 0, gambar garis dasar saja dan teks "Belum ada data".
2. Bagi lebar menjadi 4 kelompok; tiap kelompok dua batang (pemasukan, pengeluaran).
3. Tinggi batang = `nilai / maxValue × tinggiArea` (dengan tinggi minimal 2 dp bila nilai > 0).
4. Warna dari `MoneyColors`; label sumbu X: `Q1`..`Q4`; sumbu Y disederhanakan (tanpa angka, atau 3 garis bantu dengan singkatan `jt`/`rb`).
5. **Aksesibilitas:** `Modifier.semantics { contentDescription = "Pemasukan Q1 …, pengeluaran Q1 …, …" }` dibangun otomatis dari data.

### 6.2 `DonutChart`

Input: `slices: List<DonutSlice(label, value: Money, color: Color)>`. Irisan terbesar 6 teratas, sisanya digabung "Lainnya". Sudut = `nilai / total × 360°`. Di tengah: total. Legenda di sebelah/bawah. Deskripsi aksesibilitas berisi daftar "kategori: nominal (persen)".

Aturan bersama: warna dari `colorScheme`/warna kategori (dengan batas kontras), `@Preview` terang dan gelap, tidak ada pustaka grafik pihak ketiga di v1.

## 7. Keadaan kosong, memuat, dan error

| Keadaan | Tampilan |
|---------|----------|
| Memuat | `LoadingBox` (indikator) hanya bila > 150 ms; jangan berkedip |
| Kosong | `EmptyState` dengan aksi jelas (mis. "Belum ada transaksi. Tambah yang pertama.") |
| Error | `ErrorBox` dengan teks ramah + tombol Coba lagi; **tanpa** detail teknis |
| Sukses kecil | `Snackbar` (mis. "Transaksi dihapus" + **Urungkan**) |
| Aksi destruktif besar | `AlertDialog` (Restore, Reset aplikasi, ganti provider AI) |

## 8. Pratinjau dan pengujian UI

- Setiap `…Content` stateless punya `@Preview` (terang, gelap, font besar).
- Tes Compose: onboarding sampai Dashboard; tambah transaksi memperbarui Total Kekayaan; ganti tahun mengubah angka Q1–Q4; layar Lock menolak PIN salah dan menampilkan hukuman.
- Pengecekan manual: TalkBack pada grafik, ukuran font 200%, mode gelap, zona waktu berbeda.
