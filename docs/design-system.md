# Design System Xenon

Dokumen ini adalah **aturan wajib** untuk semua kode UI di aplikasi Xenon (Jetpack Compose, Material 3).
Tujuannya: setiap layar terlihat seragam, siapa pun (manusia atau model AI) yang menulisnya.

Baca dokumen ini **sebelum** menulis atau mengubah kode di `feature/**` atau `core/ui/**`.
Kalau aturan di sini bertentangan dengan kebiasaan Material 3 bawaan, **ikuti dokumen ini**.

Keputusan revamp UI terbaru dirangkum di §15 (Riwayat keputusan), dengan referensi spesifikasi awal di
[docs/superpowers/specs/2026-10-22-revamp-ui-design.md](superpowers/specs/2026-10-22-revamp-ui-design.md).

---

## 0. Aturan emas (hafalkan ini dulu)

1. **Jangan membuat komponen visual sendiri di layar.** Pakai komponen dari `core/ui/components/`. Kalau komponen yang dibutuhkan belum ada, tambahkan dulu ke `core/ui/components/` (lihat §13), baru dipakai di layar.
2. **Jangan menulis angka jarak atau ukuran lepas** (`16.dp`, `24.dp`, dst.) di layar. Pakai `Spacing`, `Sizes`, dan `BadgeSize` dari `core/ui/theme/Dimens.kt`.
3. **Jangan menulis warna lepas** (`Color(0xFF...)`, `Color.Red`, dst.) di layar. Pakai `MaterialTheme.colorScheme.*`, `LocalMoneyColors.current`, atau `Tone`.
4. **Jangan memakai komponen Material 3 mentah** yang sudah punya pengganti (lihat tabel di §9). Contoh: jangan `Button`, pakai `AppButton`. Jangan `OutlinedTextField`, pakai `AppTextField`.
5. **Bagian yang kosong tidak boleh hanya menampilkan label.** Selalu tampilkan `EmptyHint` atau `EmptyState` yang menjelaskan *kenapa kosong* dan *apa yang bisa dilakukan* (lihat §7).
6. **Satu layar, satu tombol utama.** Hanya satu `AppButton` dengan `ButtonVariant.Primary` (atau satu FAB) per layar.
7. **Nominal uang selalu lewat `AmountText`** (atau pola `+ `/`− ` yang sama), tidak pernah mengandalkan warna saja.
8. **Badge, bukan pemisah.** Keterangan ringkas (wallet, tanggal, catatan, jumlah, periode) ditampilkan sebagai beberapa `StatusPill` di dalam `BadgeRow`, bukan satu kalimat yang disambung ` · `, `–`, atau `—` (lihat §6.9).
9. **Badge identitas itu netral.** Nama bank, nama dompet, nama kreditur, dan jenis memakai `Tone.Neutral`, bukan warna hijau. Hijau hanya untuk pemasukan.
10. **Pastel hanya di mode terang.** Mode gelap memakai dark-slate yang tenang, tanpa pastel mencolok.

Kalau ragu, cari layar yang sudah ada dengan pola serupa dan tiru strukturnya (lihat §12).

---

## 1. Lokasi berkas

### 1.1 Tema (`core/ui/theme/`)

| Berkas | Isi |
|--------|-----|
| `Theme.kt` | Skema warna terang dan gelap (`LightScheme`, `DarkScheme`), `MoneyColors` (`income`, `expense`), `LocalMoneyColors`, `XenonTheme` |
| `Type.kt` | Tipografi (`XenonTypography`), `BalanceAmountStyle`, bentuk sudut (`XenonShapes`), `ControlShape`, `PillShape` |
| `Dimens.kt` | Token jarak (`Spacing`), ukuran (`Sizes`), ukuran lencana (`BadgeSize`), dan helper `isLight`, `cardSurface`, `raised`, `ledgerHead`, `onLedgerHead`, `navIndicatorColor`, `onNavIndicatorColor` |

### 1.2 Pratinjau (`core/ui/preview/`)

| Berkas | Isi |
|--------|-----|
| `XenonPreviews.kt` | Anotasi multipreview `@XenonScreenPreview` untuk pratinjau Light + Dark di Android Studio (dipakai oleh semua `*Screen.kt`) |

### 1.3 Komponen (`core/ui/components/`)

| Subpaket | Berkas | Isi |
|----------|--------|-----|
| `layout/` | `Bars.kt` | `AppTopBar`, `DetailScaffold`, `BottomActionBar`, `FormScaffold` |
| `layout/` | `FormLayout.kt` | `FormSection`, `CheckRow`, `AmountEntry` |
| `layout/` | `NavRow.kt` | `NavRow` |
| `layout/` | `ScreenLayout.kt` | `SectionLabel`, `ScreenHeader`, `KeyValueRow`, `LoadingBox` |
| `layout/` | `Surfaces.kt` | `AppCard` (mendukung `tone`), `ListCard`, `ListDivider`, `SectionCard`, `ListRow`, `PreviewHeaderRow`, `Chevron`, `BadgeRow`, `StatusPill`, `MetricTile` |
| `layout/` | `SwipeToDeleteRow.kt` | `SwipeToDeleteRow` |
| `input/` | `Buttons.kt` | `AppButton`, `ButtonVariant`, `ButtonSize`, `ActionIcon`, `AddFab`, `CatatButton` |
| `input/` | `CategoryEditorSheet.kt` | `CategoryEditorSheet` |
| `input/` | `CategoryPicker.kt` | `CategoryPicker` (daftar vertikal dengan mode pencarian) |
| `input/` | `DateTimePickers.kt` | `AppDatePickerDialog`, `AppTimePickerDialog` |
| `input/` | `FormFields.kt` | `AppTextField`, `SecretField`, `MoneyField`, `SuggestField`, `SelectField`, `Dropdown` |
| `input/` | `MonthPicker.kt` | `MonthPickerDialog` |
| `input/` | `MonthRangeFields.kt` | `MonthRangeFields` |
| `input/` | `Pickers.kt` | `SegmentedChoice`, `PillChip`, `WalletPicker`, `ColorChoices` |
| `input/` | `YearPicker.kt` | `YearPicker` |
| `chart/` | `Charts.kt` | `BarChart`, `QuarterColumns`, `MonthColumns`, `PeriodColumns`, `LegendDot`, `DonutChart` |
| `chart/` | `GroupedBarChart.kt` | `GroupedBarChart` |
| `feedback/` | `Badges.kt` | `Tone` (dan `container()`, `onContainer()`, `cardContainer()`), `IconBadge`, `TintedBadge`, `CategoryAvatar`, `WalletType.icon()`, `WalletAvatar`, `TransferAvatar` |
| `feedback/` | `Dialogs.kt` | `SoftDialog`, `ConfirmDialog`, `DialogText`, `AppBottomSheet` |
| `feedback/` | `Feedback.kt` | `EmptyAction`, `EmptyState`, `EmptyHint`, `NoteKind`, `InfoNote`, `ErrorBanner` |
| `feedback/` | `Indicators.kt` | `SparkleIcon`, `UsageProgressBar`, `QuickShortcutPill` |
| `finance/` | `AmountDisplay.kt` | `AmountText`, `Dot`, `String.toComposeColor` |
| `finance/` | `BalanceCards.kt` | `HeroCard`, `BalanceHero`, `BalanceSummary`, `FlowTiles`, `Modifier.dashedTopLine` |
| `finance/` | `BalanceVisibility.kt` | `LocalBalanceVisibility`, `BALANCE_MASK` |
| `finance/` | `TransactionList.kt` | `DayGroup`, `groupByDay`, `DayHeader`, `TransactionRow`, `transactionGroups` |
| *(root)* | `Chat.kt` | `ChatBubble`, `ChatBubbleText`, `ChatComposer` |
| *(root)* | `ChatRichText.kt` | `RichChatText`, parser Markdown ringan (`parseRichBlocks`, `parseRichSpans`, `isSafeHttpUrl`) |

Komponen berada di subpaket `com.andreas.xenon.core.ui.components.<subpaket>` (kecuali `Chat.kt` di root `components`).
Token berada di paket `com.andreas.xenon.core.ui.theme`.

---

## 2. Token

### 2.1 Jarak: `Spacing`

| Token | Nilai | Dipakai untuk |
|-------|-------|---------------|
| `Spacing.xxs` | 2 dp | Jarak judul–subjudul di dalam baris |
| `Spacing.xs` | 4 dp | Jarak sangat rapat (label kecil, ikon kecil, antar badge) |
| `Spacing.sm` | 8 dp | Jarak antar chip, antar tombol berdampingan, label form ke isinya, antar ubin mosaik |
| `Spacing.md` | 12 dp | Jarak antar item di dalam kartu kecil, isi ubin, antar kartu di daftar AI |
| `Spacing.lg` | 16 dp | Jarak standar antar kartu di satu layar, isi bottom sheet |
| `Spacing.xl` | 20 dp | Jarak antar bagian form di dalam kartu |
| `Spacing.xxl` | 24 dp | Padding dialog, jarak sebelum judul bagian |
| `Spacing.xxxl` | 32 dp | Padding `EmptyState` layar penuh |
| `Spacing.gutter` | 16 dp | **Tepi kiri-kanan kartu terhadap layar** |
| `Spacing.textGutter` | 20 dp | **Tepi kiri-kanan teks lepas** (judul bagian, header hari) |
| `Spacing.cardPadding` | 20 dp | Padding isi `AppCard` (sudah otomatis) |
| `Spacing.fabClearance` | 96 dp | Padding bawah daftar yang punya FAB |

Kalau butuh nilai di antara token, **jumlahkan token**, misalnya `Spacing.md + Spacing.xxs` (14 dp). Jangan menulis `14.dp`.

Pengecualian yang boleh memakai `.dp` langsung: ketebalan garis (`1.dp`), ukuran ikon kecil di dalam komponen inti, dan tinggi grafik. Di layar fitur, hampir tidak pernah perlu.

### 2.2 Ukuran: `Sizes`

| Token | Nilai | Dipakai untuk |
|-------|-------|---------------|
| `Sizes.buttonLarge` | 52 dp | Tinggi tombol `ButtonSize.Large` |
| `Sizes.buttonMedium` | 44 dp | Tinggi tombol `ButtonSize.Medium` |
| `Sizes.listRowMin` | 64 dp | Tinggi minimum `ListRow` |
| `Sizes.field` | 56 dp | Tinggi minimum `SelectField` dan `MonthPicker` |
| `Sizes.iconXSmall` / `iconSmall` / `iconMedium` / `iconShortcut` / `iconLarge` | 16 / 18 / 20 / 22 / 36 dp | Ukuran ikon konsisten per konteks |
| `Sizes.borderThin` | 1 dp | Garis tepi tipis kartu, dialog, input, dan pembatas |
| `Sizes.shortcutTileMin` | 72 dp | Tinggi minimum ubin pintasan cepat vertikal di beranda |
| `Sizes.selectionBorder` / `spinnerStroke` | 2 dp | Cincin pilihan aktif dan tebal indikator muat |
| `Sizes.chartSmall` / `chartMedium` / `chartDashboard` / `chartHutang` / `chartBar` / `chartLarge` | 88 / 96 / 150 / 160 / 180 / 200 dp | Tinggi grafik berulang |
| `Sizes.donutSize` | 144 dp | Diameter grafik donat |
| `Sizes.pagerDot` / `pagerDotActive` | 8 / 24 dp | Indikator halaman onboarding |
| `Sizes.drawerWidth` / `swipeThreshold` | 320 / 80 dp | Lebar panel laci dan ambang geser tab |
| `Sizes.splitFieldWidth` | 140 dp | Lebar input nominal alokasi split kategori |

Biasanya tidak dipakai langsung di layar; komponen sudah memakainya.

### 2.3 Lencana ikon: `BadgeSize`

| Ukuran | Kotak | Ikon | Dipakai untuk |
|--------|-------|------|---------------|
| `BadgeSize.XSmall` | 24 dp | 14 dp | Di dalam chip, di dalam `InfoNote`, ubin arus kas |
| `BadgeSize.Small` | 32 dp | 18 dp | Kepala kartu saldo, kepala `SectionCard` di dalam kartu bertopik |
| `BadgeSize.Medium` | 40 dp | 20 dp | **Default.** Baris daftar, kepala `SectionCard`, `EmptyHint` |
| `BadgeSize.Large` | 48 dp | 24 dp | Dialog, `EmptyState`, pratinjau di form |
| `BadgeSize.Hero` | 80 dp | 36 dp | Identitas layar penuh: kunci PIN, onboarding, Tentang |

Bentuk lencana adalah bulat penuh (`RoundedCornerShape(50)` via `BadgeSize.shape()`).

### 2.4 Sudut (Soft Minimalist)

| Bentuk | Radius | Dipakai untuk |
|--------|--------|---------------|
| `shapes.extraSmall` | 8 dp | Elemen sangat kecil (`UsageProgressBar`, indikator mikro) |
| `shapes.small` | 12 dp | Sudut kontrol ringkas dan baris pilihan |
| `shapes.medium` | 16 dp | Field input berbatas (`OutlinedTextField`), `SelectField`, baris daftar (`ListRow`), `QuickShortcutPill`, dropdown menu |
| `shapes.large` | 20 dp | Kartu standar berbatas tipis (`AppCard`, `SectionCard`), `MetricTile`, `EmptyHint`, `InfoNote`, `ChatComposer` |
| `shapes.extraLarge` | 24 dp | Kartu saldo (`HeroCard`), dialog (`SoftDialog`), bottom sheet |
| `ControlShape` | kapsul (`999.dp`) | Tombol (`AppButton`), chip (`PillChip`), wadah dan segmen `SegmentedChoice`, item drawer |
| `PillShape` | kapsul (`999.dp`) | Tag status (`StatusPill`) |
| `CircleShape` | bulat | `AddFab`, `IconBadge`, titik indikator (`Dot`), chevron, tombol kirim Chat |

### 2.5 Helper warna permukaan

- `MaterialTheme.colorScheme.isLight`: `true` bila tema aktif terang.
- `MaterialTheme.colorScheme.cardSurface`: permukaan kartu utama (`surfaceContainerLowest` di terang, `surfaceContainerLow` di gelap).
- `MaterialTheme.colorScheme.raised`: permukaan "terangkat" (`surfaceContainerLowest` di terang, `surfaceContainerHighest` di gelap).
- `MaterialTheme.colorScheme.ledgerHead` / `onLedgerHead`: latar dan teks kepala kartu saldo (`tertiaryContainer` dan `onTertiaryContainer`), solid tanpa gradien.
- `MaterialTheme.colorScheme.navIndicatorColor` / `onNavIndicatorColor`: warna indikator tab navigasi bawah (`primaryContainer` dan `primary`).

---

## 3. Warna (Material 3 Murni — Soft Minimalist Mint-Teal & Ice-Slate)

Palet aplikasi memakai gaya **Soft Minimalist Mint-Teal & Ice-Slate** berbasis `MaterialTheme.colorScheme` murni tanpa gradien AI, tanpa efek glow/aura, dan tanpa warna hex lepas di luar `Theme.kt`.

### 3.1 Terang (Soft Minimalist Mint-Teal & Ice-Slate)

Latar utama: `background` `#F8FAFC`, kartu (`cardSurface` / `surfaceContainerLowest`) `#FFFFFF`, permukaan sekunder `#F2F6FA` / `#EDF2F7`, batas `outlineVariant` `#E8EEF4`, teks utama `onBackground` `#1E293B`.

| Peran | Nilai | Dipakai untuk |
|-------|-------|---------------|
| `primary` | `#178579` | Tombol Primary, FAB kapsul, border input fokus, ikon/label tab aktif, tombol kirim Chat |
| `onPrimary` | `#FFFFFF` | Teks dan ikon di atas `primary` |
| `primaryContainer` | `#DFF5F1` | Tombol Tonal, segmen aktif, chip terpilih, bubble chat pengguna, indikator nav bar |
| `onPrimaryContainer` | `#0D5C54` | Teks dan ikon di atas `primaryContainer` |
| `secondary` | `#178579` | Pemasukan (`LocalMoneyColors.current.income`) |
| `tertiary` | `#3B7CC4` | Ikon pintasan cepat (`QuickShortcutPill`) |
| `tertiaryContainer` | `#E6F2FC` | Kepala kartu saldo (`ledgerHead`), teks `onTertiaryContainer` `#1D283A` |
| `error` | `#C93B62` | Pengeluaran (`LocalMoneyColors.current.expense`) dan aksi merusak |

### 3.2 Gelap (Dark-Slate & Mint-Teal)

| Peran | Nilai |
|-------|-------|
| `background`, `surface` | `#0E1418` (Dark-Slate, teks `#E8EFF5`) |
| `surfaceContainerLowest` | `#141C22` |
| `surfaceContainerLow` (`cardSurface`, bottom bar, drawer, dialog) | `#161F26` |
| `surfaceContainer` (`ActionIcon` tonal gelap) | `#1E2831` |
| `surfaceContainerHigh` | `#27333E` |
| `surfaceContainerHighest` (`raised`, track grafik donat) | `#31404D` |
| `outlineVariant` (garis tepi tipis kartu & divider) | `#232F3A` |
| `outline` | `#556677` |
| `onSurface` | `#E8EFF5` |
| `onSurfaceVariant` | `#94A3B3` |
| `primary` | `#4FD1C5`, teks `onPrimary` `#062E2B` |
| `primaryContainer` (tombol Tonal, segmen aktif, chip aktif, indikator nav) | `#153835`, teks `onPrimaryContainer` `#C8F5EE` |
| `tertiaryContainer` (kepala kartu saldo gelap) | `#162738`, teks `onTertiaryContainer` `#E2F0FC` |
| `error` | `#F48BA7` |

### 3.3 Peran warna permukaan

| Warna | Peran |
|-------|-------|
| `colorScheme.background` | Latar layar utama (`Scaffold`: `#F8FAFC` terang / `#0E1418` gelap) |
| `colorScheme.cardSurface` | Latar **kartu berbatas tipis `outlineVariant`** (`AppCard`, `SectionCard`, `HeroCard`), `OutlinedTextField`, `SelectField`, `NavigationBar`, `AppDrawer`, `SoftDialog`, `BottomActionBar` |
| `colorScheme.surfaceContainerLow` | Track `SegmentedChoice`, `PillChip` tak terpilih, `ActionIcon` tonal (terang) |
| `colorScheme.surfaceContainerHigh` | `Tone.Neutral` badge |
| `colorScheme.primary` / `onPrimary` | Tombol `Primary`, `AddFab` kapsul, tombol kirim Chat aktif |
| `colorScheme.primaryContainer` / `onPrimaryContainer` | Tombol `Tonal`, segmen/chip terpilih, bubble pesan pengguna, indikator navigasi |
| `colorScheme.tertiaryContainer` / `onTertiaryContainer` | Kepala `BalanceHero` (`ledgerHead` / `onLedgerHead`) |
| `colorScheme.outline` | Tombol `Outline` |
| `colorScheme.outlineVariant` | Garis tepi tipis kartu/input/dialog/pembatas (`ListDivider`, `SectionCard`, `NavigationBar`) |
| `colorScheme.onSurfaceVariant` | Teks sekunder (subjudul, label, keterangan) |
| `colorScheme.error` / `errorContainer` | Hanya untuk pengeluaran, error, dan aksi merusak |

### 3.4 `Tone`: pasangan warna lencana & kartu (100% `MaterialTheme.colorScheme`)

`Tone` dipakai untuk lencana ikon (`IconBadge`), badge (`StatusPill`), `InfoNote`, `MetricTile`, dan kartu bertint lembut (`AppCard(tone = ...)`). Seluruh nilai `Tone.container()`, `Tone.onContainer()`, dan `Tone.cardContainer()` diturunkan langsung dari `MaterialTheme.colorScheme` tanpa hex lepas.

| Tone | Token `MaterialTheme.colorScheme` | Arti yang disarankan |
|------|-----------------------------------|----------------------|
| `Lavender` | `primaryContainer` / `onPrimaryContainer` | Aksi menonjol, keamanan, data & cadangan |
| `Sky`, `Peach`, `Butter` | `tertiaryContainer` / `onTertiaryContainer` | Transfer, tampilan, bahasa, pengingat, peringatan ringan |
| `Mint` | `secondaryContainer` / `onSecondaryContainer` | Pemasukan, berhasil, aktif, kategori |
| `Rose` | `errorContainer` / `onErrorContainer` | Pengeluaran, AI, hapus, hutang |
| `Neutral` | `surfaceContainerHigh` / `onSurfaceVariant` | Identitas (nama bank, dompet, jenis), tanggal, catatan |

### 3.5 Warna uang

```kotlin
val money = LocalMoneyColors.current
money.income   // scheme.secondary: #178579 (terang), #5CD6B8 (gelap)
money.expense  // scheme.error: #C93B62 (terang), #F48BA7 (gelap)
```

Aturan: warna uang **selalu** disertai tanda `+ ` atau `− ` (minus Unicode U+2212, bukan tanda hubung). `AmountText(money, type = ...)` sudah melakukannya.

### 3.6 Warna kategori dan wallet

Warna kustom kategori dan wallet disimpan sebagai hex di database. Tampilkan lewat `CategoryAvatar`, `WalletAvatar`, atau `TintedBadge`; komponen ini sudah mengatur semburat dan kontras untuk mode gelap. Pilihan warna hanya dari `ColorChoices` (palet `CategoryPalette`). Warna ini adalah data pengguna, jadi tidak ikut diubah oleh revamp.

---

## 4. Tipografi

Satu keluarga huruf (sans-serif sistem, 100% offline-first). Hierarki dibangun dari proporsi ukuran, bobot, dan angka tabular (`tnum`) Material 3.

| Gaya | Ukuran / Bobot | Dipakai untuk |
|------|----------------|---------------|
| `BalanceAmountStyle` | `36 sp` Bold (tnum) | Angka saldo besar di kartu hero (`BalanceHero`) |
| `displaySmall` | `28 sp` Bold (tnum) | Nominal yang sedang diketik di `AmountEntry` |
| `headlineMedium` | `24 sp` Bold | Judul tab utama (`ScreenHeader`), judul onboarding |
| `headlineSmall` | `20 sp` SemiBold | Judul dialog dan bottom sheet |
| `titleLarge` | `18 sp` SemiBold | Judul app bar layar turunan, judul `EmptyState` |
| `titleMedium` | `15 sp` SemiBold (tnum) | Judul baris daftar, judul `SectionCard` berikon, nominal di baris, angka di `MetricTile` |
| `titleSmall` | `14 sp` SemiBold (tnum) | Judul bagian (`SectionLabel`), header hari (`DayHeader`), judul `EmptyHint` |
| `bodyLarge` | `16 sp` Normal | Paragraf penjelas di layar onboarding/kunci |
| `bodyMedium` | `14 sp` Normal | Isi dialog, isi kartu |
| `bodySmall` | `12 sp` Normal | Subjudul baris, subjudul `ScreenHeader`, teks `InfoNote` |
| `labelLarge` | `13 sp` SemiBold | Teks tombol (`AppButton`), chip (`PillChip`), label `FormSection` |
| `labelMedium` | `12 sp` Medium | Label kecil di ubin (`MetricTile`) |
| `labelSmall` | `11 sp` Medium | Teks `StatusPill` |

Di `ScreenHeader`, **Judul (`headlineMedium`) selalu di atas** dan **Subjudul (`bodySmall`) di bawahnya**.
Angka nominal memakai tabular (`tnum`) agar kolom nominal rata. Teks narasi/paragraf tidak dipaksa tabular.

### 4.1 Ikonografi Vektor (Zero-Emoji Policy)

- **Dilarang Keras Memakai Emoji / Emote Unicode** di seluruh UI, teks label, chip, maupun preview.
- Seluruh ikon wajib menggunakan vektor `ImageVector` dari library resmi `androidx.compose.material:material-icons-extended` (100% offline-first):
  - `Icons.Rounded.*` dan `Icons.AutoMirrored.Rounded.*`: Untuk semua `IconBadge`, `ActionIcon`, tombol aksi, dan tab navigasi bawah aktif.
  - `Icons.Outlined.*`: Untuk tab navigasi bawah yang sedang tidak aktif.

---

## 5. Kerangka layar

Ada tiga jenis layar. Tentukan dulu jenisnya, lalu pakai kerangka yang sesuai.

### 5.1 Tab utama (Beranda, Wallets, Transaksi, Setting)

- `Scaffold(containerColor = MaterialTheme.colorScheme.background)` **tanpa app bar**.
- Isi pertama adalah `ScreenHeader(title, subtitle = ..., actions = { ... })`.
- Aksi di header memakai `ActionIcon(..., tonal = true)` atau `YearPicker`.
- FAB: `CatatButton(onAddTransaction)` bila layar berhubungan dengan transaksi.
- Daftar panjang memakai `LazyColumn` dengan `contentPadding = PaddingValues(bottom = Spacing.fabClearance)`.

```kotlin
Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = { CatatButton(onAddTransaction) },
) { padding ->
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(bottom = Spacing.fabClearance),
    ) {
        item { ScreenHeader("Wallets", subtitle = "2 wallet aktif") { ActionIcon(Icons.Rounded.Add, "Wallet baru", onAdd, tonal = true) } }
        item { SectionLabel("Wallet aktif", Modifier.padding(horizontal = Spacing.textGutter)) }
        item { ListCard(Modifier.padding(horizontal = Spacing.gutter)) { /* ListRow ... */ } }
    }
}
```

#### Beranda: mosaik

Beranda (`feature/dashboard/DashboardScreen.kt`) adalah satu-satunya layar yang memakai tata letak mosaik. Urutannya dari atas:

1. `ScreenHeader` (judul, subjudul, aksi chat dan pemilih tahun).
2. `BalanceHero`: satu kartu saldo.
3. **Baris ubin**: dua `MetricTile` sejajar (pemasukan dan pengeluaran periode terpilih), jarak `Spacing.sm`, tepi `Spacing.gutter`.
4. **Baris pintasan cepat**: 4 `QuickShortcutPill` vertikal sama lebar (`Chat`, `Hutang`, `Masa depan`, `Transaksi`).
5. **Pratinjau batas pengeluaran**: `SectionLabel("Batas pengeluaran")` + `AppCard` berisi hingga 3 batas pengeluaran teratas yang paling mendekati batas pemakaian (`LimiterDashboardRow`), dilengkapi tautan "Lihat semua" bila total batas > 3.
6. `AppCard` berisi `SegmentedChoice` (Bulan atau Kuartal), `PeriodStepper`, dan grafik (`BarChart` atau `QuarterColumns`).
7. `SectionLabel` + daftar transaksi per hari (`transactionGroups`).

Layar lain tidak memakai mosaik. Mereka tetap memakai `ListCard`, `SectionCard`, dan `AppCard`. Jangan memaksakan ubin di layar lain tanpa keputusan pemilik.

### 5.2 Layar turunan (detail, pengaturan)

- **Selalu** `DetailScaffold(title, onBack, actions, snackbar, floatingActionButton)`.
- Jangan membuat `TopAppBar` sendiri.
- Isi: `Column` yang bisa digulir, atau `LazyColumn`, dengan padding `horizontal = Spacing.gutter, vertical = Spacing.sm` dan `verticalArrangement = Arrangement.spacedBy(Spacing.lg)`.

```kotlin
DetailScaffold(title = "Keamanan", onBack = onBack, snackbar = snackbar) { padding ->
    Column(
        Modifier
            .fillMaxWidth()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        SectionCard(title = "Kunci PIN", subtitle = "...", icon = Icons.Rounded.Lock, tone = Tone.Mint) { /* isi */ }
        InfoNote("Penjelasan tambahan.")
    }
}
```

### 5.3 Layar form (catat transaksi, wallet baru, API key baru)

- `DetailScaffold` + `bottomBar = { BottomActionBar { ... } }`.
- Tombol **Simpan** ada di `BottomActionBar`, bukan di tengah isi.
- Galat simpan ditampilkan dengan `ErrorBanner` di dalam `BottomActionBar`, di atas tombol.
- Field dikelompokkan di dalam `AppCard`. Satu kartu = satu kelompok makna (nominal; wallet dan kategori; tanggal dan catatan).
- Aksi hapus (saat mengubah data) ada di app bar: `ActionIcon(Icons.Rounded.Delete, "Hapus ...", onClick, tint = MaterialTheme.colorScheme.error)` lalu `ConfirmDialog(destructive = true)`.

```kotlin
DetailScaffold(
    title = if (ui.isEdit) "Ubah wallet" else "Wallet baru",
    onBack = onBack,
    bottomBar = {
        BottomActionBar {
            ui.error?.let { ErrorBanner(it) }
            AppButton("Simpan", vm::save, modifier = Modifier.fillMaxWidth())
        }
    },
) { padding ->
    Column(
        Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        AppCard {
            AppTextField(value = ui.name, onValueChange = vm::onName, label = "Nama", placeholder = "Misalnya: BCA")
            Dropdown(label = "Jenis", items = WalletType.entries, selected = ui.type, itemLabel = { it.label }, onSelect = vm::onType)
        }
        AppCard { FormSection("Warna") { ColorChoices(ui.colorHex, vm::onColor) } }
    }
}
```

### 5.4 Layar penuh tanpa navigasi (kunci PIN, onboarding)

- `Column` dengan `windowInsetsPadding(WindowInsets.safeDrawing)` dan `imePadding()`.
- Identitas di atas: `IconBadge(icon, Tone.Lavender, size = BadgeSize.Hero)`.
- Tombol utama selebar layar: `AppButton(..., modifier = Modifier.fillMaxWidth())`.

---

## 6. Katalog komponen

Untuk setiap komponen: **kapan dipakai**, **cara pakai**, dan **jangan**. Urutan mengikuti kelompok file.

### 6.1 Uang dan angka (`Components.kt`)

#### `AmountText(money, modifier, type, style, color, fontWeight)`
Nominal dengan tanda dan warna sesuai jenis.
- `type = TxType.INCOME` memberi `+ `, `TxType.EXPENSE` memberi `− `, dan warna dari `LocalMoneyColors`.
- Tanpa `type` (saldo): tanda minus asli dipertahankan, teks memakai `onSurface`.
- `color` menimpa warna jenis, misalnya `color = if (balance.minor < 0) money.expense else Color.Unspecified`.
- Jangan: `Text(money.formatRupiah())` untuk uang yang punya jenis.

#### `Dot(color, modifier)`
Titik bulat 8 dp, penanda status. Dipakai di dalam `StatusPill(dot = true)`. Jangan dipakai sebagai lencana.

### 6.2 Ikon dan lencana (`Badges.kt`)

#### `Tone`
Lima pilihan: `Lavender`, `Mint`, `Peach`, `Rose`, `Neutral`. Aturan pemilihan ada di §3.4. `Tone.container()` dan `Tone.onContainer()` mengembalikan warna sesuai tema aktif.

#### `IconBadge(icon, tone, modifier, size)` dan `IconBadge(icon, container, content, modifier, size)`
Satu-satunya cara menampilkan ikon dengan latar. Lencana bulat penuh (`RoundedCornerShape(50)`) dengan ukuran dari `BadgeSize`.
```kotlin
IconBadge(Icons.Rounded.Lock, Tone.Lavender)                          // Medium, default
IconBadge(Icons.Rounded.Warning, Tone.Rose, size = BadgeSize.Large)
IconBadge(icon, containerColor, contentColor, size = BadgeSize.Hero)  // warna khusus (jarang)
```
Jangan: `Box(Modifier.size(..).background(.., CircleShape)) { Icon(..) }`.

#### `TintedBadge(icon, colorHex, modifier, size, fallback)`
Lencana dengan warna kustom dari data. Semburat pastel di latar, ikon berwarna penuh. Tanpa `colorHex`, memakai `fallback` (default `Tone.Mint`). Di mode gelap warna dicerahkan agar terbaca.

#### `CategoryAvatar(iconKey, colorHex, modifier, size)`
Lencana kategori. `iconKey` dari database. Kunci tak dikenal otomatis memakai ikon generik.

#### `WalletType.icon()` dan `WalletAvatar(type, colorHex, modifier, size)`
Ikon wallet sesuai jenisnya (tunai, bank, e-wallet, tabungan, lainnya). Tanpa warna kustom, fallback `Tone.Neutral`. Untuk mendapat ikonnya saja: `walletType.icon()`.

#### `TransferAvatar(modifier, size)`
Lencana transfer antar wallet (ikon panah dua arah, warna utama `Tone.Lavender`). Jangan memakai ikon wallet untuk transfer.

#### Ikon polos (tanpa latar)
Hanya di dalam `ActionIcon`, field (`leadingIcon`), menu dropdown, dan `Chevron()`. Pakai set `Icons.Rounded.*` (atau `Icons.AutoMirrored.Rounded.*` untuk ikon berarah). Jangan mencampur `Outlined`/`Filled`, kecuali ikon tab navigasi bawah yang sudah ada.

### 6.3 Tombol (`Buttons.kt`)

#### `AppButton(text, onClick, modifier, variant, size, icon, enabled, loading)`

| `ButtonVariant` | Tampilan terang | Tampilan gelap | Kapan |
|-----------------|-----------------|----------------|-------|
| `Primary` | Teal (`primary`), teks putih (`onPrimary`) | Mint-teal (`primary`), teks gelap (`onPrimary`) | Aksi utama layar/dialog. **Maksimal satu per layar.** |
| `Tonal` | Mint lembut (`primaryContainer`), teks `onPrimaryContainer` | Teal gelap (`primaryContainer`), teks `onPrimaryContainer` | Aksi kedua yang penting (Ubah PIN, Uji pool, aksi di `EmptyHint`) |
| `Outline` | Transparan bergaris | Transparan bergaris | Alternatif netral (Pulihkan, Tes koneksi, Arsipkan) |
| `DangerSoft` | Rose muda | Rose gelap | **Membuka** aksi merusak (Atur ulang, Matikan PIN). Belum merusak. |
| `Danger` | Merah penuh | Rose terang | **Mengonfirmasi** aksi merusak. Hanya di dialog. |
| `Text` | Teks saja | Teks saja | Batal, Lewati, tombol di `DatePickerDialog` |

| `ButtonSize` | Tinggi | Kapan |
|--------------|--------|-------|
| `Large` (default) | 52 dp | Tombol utama selebar layar (Simpan, Buka, Selesai) |
| `Medium` | 44 dp | Tombol di dalam kartu, dialog, `EmptyHint`, baris |

- `icon`: ikon di kiri teks. Disarankan untuk tombol di dalam kartu agar mudah dipindai.
- `loading = true`: tombol nonaktif dan menampilkan indikator berputar. Pakai ini, **jangan** mengganti teks jadi "Menguji...".
- Dua tombol berdampingan: `Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm))` dan masing-masing `Modifier.weight(1f)`.

```kotlin
AppButton("Simpan", vm::save, modifier = Modifier.fillMaxWidth())
AppButton("Tes koneksi", vm::test, variant = ButtonVariant.Outline, size = ButtonSize.Medium,
    icon = Icons.Rounded.NetworkCheck, loading = ui.testing, modifier = Modifier.fillMaxWidth())
```

#### `ActionIcon(icon, contentDescription, onClick, modifier, enabled, tonal, tint)`
Tombol ikon. `contentDescription` **wajib** berisi teks bahasa Indonesia ("Kembali", "Hapus transaksi").
- `tonal = false` (default): di app bar dan di dalam baris.
- `tonal = true`: di header tab utama dan panah periode, supaya terlihat sebagai tombol.
- `tint = MaterialTheme.colorScheme.error` untuk ikon hapus.

#### `AddFab(label, onClick, modifier, icon)` dan `CatatButton(onClick, modifier)`
FAB berbentuk kapsul penuh (`CircleShape`) dengan label, memakai `primary`/`onPrimary` tanpa bayangan. `CatatButton` = `AddFab("Catat", ...)`. Untuk layar lain: `AddFab("Kategori", ...)`, `AddFab("API key", ...)`. Jangan memakai `FloatingActionButton` bulat tanpa label.

### 6.4 Kartu dan daftar (`Surfaces.kt`)

#### `AppCard(modifier, contentPadding, spacing, onClick, content)`
Kartu dasar berbatas tipis `outlineVariant` berpadding 20 dp, isi berjarak `Spacing.lg`, sudut 20 dp (`shapes.large`), latar `cardSurface` (atau `tone.cardContainer()`). Untuk mengelompokkan field atau konten form.
```kotlin
AppCard(Modifier.padding(horizontal = Spacing.gutter)) { /* ... */ }   // di LazyColumn tanpa padding horizontal
AppCard { /* ... */ }                                                  // di Column yang sudah berpadding gutter
AppCard(spacing = Spacing.xl) { FormSection(...) ; FormSection(...) }  // banyak bagian form
```
`AppCard` sudah `fillMaxWidth()`. Tepi layar diatur oleh pemanggil (lihat §8).

#### `ListCard(modifier, content)` dan `ListDivider(modifier, inset)`
`ListCard` adalah wadah transparan berjarak vertikal halus (`Spacing.xxs`) sehingga baris daftar tampil bersih langsung di atas latar layar. `ListDivider` merender garis pemisah tipis `outlineVariant` (alpha `0.45f`) bila dibutuhkan di dalam kartu atau daftar.

```kotlin
ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
    items.forEach { item ->
        ListRow(
            title = item.name,
            subtitle = item.type.label,
            onClick = { onOpen(item.id) },
            leading = { WalletAvatar(item.type, item.colorHex) },
            trailing = { Chevron() },
        )
    }
}
```

#### `SectionCard(title, modifier, subtitle, icon, tone, trailing, content)`
Kartu terpadu berbatas tipis `outlineVariant` (`cardSurface`, sudut 20 dp): kepala dipisah garis tipis dengan badan kartu berisi `content`. Tanpa `content`, kartu hanya berisi kepalanya.
- Dengan `icon`: judul besar (`titleMedium`).
- Tanpa `icon`: judul kecil redup (`titleSmall`), cocok untuk kartu grafik.
- `trailing`: biasanya `StatusPill`.

```kotlin
SectionCard(
    title = "Cadangan",
    subtitle = "Belum pernah membuat cadangan",
    icon = Icons.Rounded.Backup,
    tone = Tone.Mint,
    trailing = { StatusPill("Disarankan", tone = Tone.Peach) },
) {
    DialogText("Penjelasan singkat.")
    AppButton("Buat cadangan", onBackup, size = ButtonSize.Medium, modifier = Modifier.fillMaxWidth())
}
```

#### `ListRow(title, modifier, subtitle, leading, trailing, onClick, enabled, role, titleColor, subtitleContent)`
Baris daftar standar, tinggi minimum `Sizes.listRowMin`.
- `leading`: hampir selalu sebuah lencana (`IconBadge`, `CategoryAvatar`, `WalletAvatar`).
- `trailing`: `Chevron()` (membuka layar lain), `AmountText`, `Switch`, `RadioButton(onClick = null)`, `StatusPill`, atau `ActionIcon` menu.
- `subtitleContent`: pengganti `subtitle` bila butuh isi khusus (mis. deretan `StatusPill`).
- `enabled = false`: baris redup dan tidak bisa diketuk (fitur "Segera").
- `role = Role.RadioButton` untuk pilihan tunggal.

Untuk daftar panjang di `LazyColumn` yang tiap barisnya item terpisah (transaksi, kategori), baris digabung jadi satu kartu dengan sudut atas di baris pertama dan sudut bawah di baris terakhir. Untuk transaksi, pakai `transactionGroups` (§6.12).

#### `Chevron()`
Panah kanan untuk baris yang membuka layar lain. Warna `outline`.

#### `BadgeRow(modifier, content)`
Deretan badge berjarak `Spacing.xs`, membungkus ke baris berikutnya bila tidak muat (`FlowRow`). **Jangan memakai `Modifier.weight` di dalamnya.** Hanya badge yang lebih lebar dari seluruh baris yang terpotong dengan elipsis.

#### `StatusPill(text, modifier, tone, dot)`
Badge kecil berbentuk kapsul penuh (`PillShape`): status sekaligus keterangan ringkas. Teks panjang terpotong dengan elipsis. **Selalu tulis `tone =` dengan nama** (parameter kedua adalah `modifier`). Untuk beberapa badge berjajar, pakai `BadgeRow`.
```kotlin
StatusPill("Aktif", tone = Tone.Mint, dot = true)
StatusPill("Diarsipkan", tone = Tone.Peach)
StatusPill("BCA")                              // identitas: Tone.Neutral (bawaan)
```

#### `PreviewHeaderRow(title, subtitle, modifier, titleColor, leading)`
Baris kepala pratinjau langsung di bagian atas kartu form (wallet, kategori), menampilkan lencana dan ringkasan di sebelah kanan.

#### `MetricTile(label, amount, type, modifier)`
Ubin angka horizontal untuk mosaik beranda (`shapes.large`, berbatas tipis `outlineVariant`, latar `tone.cardContainer()`): lencana bulat `+`/`−` (`Mint`/`Rose`) di kiri, label redup dan nominal bertanda di kanan. Dipakai sejajar dalam `Row` dengan `Modifier.weight(1f)`.
- Jangan dipakai untuk daftar. Untuk daftar, pakai `ListRow`.
- Jangan dipakai di layar lain tanpa keputusan pemilik (lihat §5.1).

### 6.5 Kartu saldo dan ringkasan (`BalanceCards.kt`)

- `HeroCard(modifier, content)`: kartu berbatas tipis `outlineVariant` bersudut 24 dp (`shapes.extraLarge`) berlatar `cardSurface`.
- `BalanceHero(title, amount, icon, modifier)`: `HeroCard` dengan latar kepala solid `ledgerHead` (`tertiaryContainer`, tanpa gradien), satu angka saldo besar (`BalanceAmountStyle`), dan tombol mata di dalam lingkaran putih lembut. Hanya satu kartu hero per layar, di bagian atas.
- `BalanceSummary(title, amount, incomeLabel, income, expenseLabel, expense, modifier, icon)`: kartu saldo plus baris mutasi pemasukan dan pengeluaran.
- `FlowTiles(incomeLabel, income, expenseLabel, expense, modifier, onHero)`: dua baris mutasi dengan badge label di kiri dan nominal bertanda di kanan, dipisah garis putus-putus (`dashedTopLine`). Dipakai di dalam `AppCard` atau di kartu saldo (`onHero = true`).
- Di Beranda, angka periode sekarang ditampilkan dengan `MetricTile`, dilengkapi 4 ubin pintasan cepat vertikal (`QuickShortcutPill`). `FlowTiles` tetap dipakai di tempat lain.

### 6.6 Teks bagian dan header (`ScreenLayout.kt`)

- `ScreenHeader(title, modifier, subtitle, actions)`: hanya untuk tab utama.
- `SectionLabel(text, modifier, trailing)`: judul kecil di atas kartu atau daftar. Beri `Modifier.padding(horizontal = Spacing.textGutter)` bila berada di `LazyColumn` tanpa padding.
- `KeyValueRow(label, value, modifier)`: baris label kiri, nilai kanan. Untuk ringkasan (statistik, pratinjau cadangan).
- `LoadingBox(modifier)`: indikator memuat di tengah. Untuk aksi tombol, pakai `loading = true` di `AppButton`.

### 6.7 Form (`FormFields.kt`, `FormLayout.kt`, `Pickers.kt`)

#### `AppTextField(value, onValueChange, label, modifier, placeholder, supportingText, error, isError, singleLine, enabled, readOnly, prefix, leadingIcon, trailingIcon, keyboardOptions, keyboardActions, visualTransformation)`
Field teks Soft Minimalist (`OutlinedTextField` dengan sudut 16 dp / `shapes.medium`, latar `cardSurface`, garis tepi tipis `outlineVariant` saat idle dan `primary` saat fokus), sudah `fillMaxWidth()`.
- `error` (String) menggantikan `supportingText` dan memberi tint galat lembut.
- `isError = true` tanpa `error` untuk menandai field tanpa teks galat (galat ditampilkan di `ErrorBanner`).
- Beri `placeholder` berisi contoh nyata: "Misalnya: makan siang".

#### `SecretField(value, onValueChange, label, ..., numeric, imeDone, keyboardActions)`
Untuk PIN, kata sandi, API key. Sudah punya tombol tampil/sembunyikan. Jangan memakai `PasswordVisualTransformation` manual.

#### `MoneyField(label, digits, onDigitsChange, error, supportingText, enabled)`
Field nominal kecil (saldo awal). `digits` adalah string angka mentah; titik ribuan hanya tampilan, dan kursor dipetakan lewat `MoneyInput` supaya tetap di tempat pengguna mengetik. Simpan `digits` lewat `MoneyInput.normalize`. Jangan menaruh `MoneyInput.grouped(...)` sebagai nilai field.

#### `AmountEntry(digits, onDigitsChange, accent, modifier, error, focusRequester, prefix, label)`
Nominal besar di form transaksi. Memakai pemetaan kursor yang sama dengan `MoneyField`. Bungkus dengan `AppCard`. Pada form transaksi pemasukan dan pengeluaran, dilengkapi pilihan mode: mode nominal langsung dan mode delta (mengetik saldo akhir dompet untuk mendeteksi nominal transaksi otomatis secara selisih).

#### `Dropdown(label, items, selected, itemLabel, onSelect, modifier, enabled, placeholder)`
Pilihan dari daftar (lebih dari ±4 pilihan, atau pilihan berteks panjang). Tidak bisa diketik.

#### `SuggestField(value, onValueChange, label, suggestions, modifier, placeholder, supportingText)`
Field teks yang juga menawarkan saran dari `suggestions` yang cocok dengan isinya. Pengguna tetap bisa mengetik nilai baru. Dipakai untuk kreditur (`DebtRules.creditorSuggestions`).

#### `SelectField(label, value, icon, onClick)`
Field yang membuka pemilih lain (tanggal, jam). Tampilannya sama dengan field teks.

#### `FormSection(label, modifier, hint, content)`
Label kecil di atas sekelompok input (Wallet, Kategori, Warna, Ikon). Jangan menulis `Text(label, style = labelLarge)` sendiri.

#### `CheckRow(checked, onCheckedChange, label, modifier)`
Kotak centang; seluruh baris bisa diketuk.

#### `SegmentedChoice(items, selected, label, onSelect, modifier, accent)`
Pilihan tunggal 2 sampai 3 opsi berbentuk kapsul (jenis transaksi, Bulan/Kuartal). Track memakai `surfaceContainerLow` tanpa border, segmen terpilih memakai `primaryContainer` dengan `onPrimaryContainer`.

#### `PillChip(label, selected, onClick, leading, trailingIcon, contentDescription)`
Chip pilihan berbentuk kapsul (`ControlShape`) tanpa border. Tak terpilih memakai `surfaceContainerLow`; terpilih memakai `primaryContainer` dengan `onPrimaryContainer`. Dipakai untuk filter dan oleh picker. Jangan memakai `FilterChip`/`AssistChip`.

#### `CategoryPicker` (dari `CategoryPicker.kt`) dan `WalletPicker(wallets, selectedId, onSelect, emptyTitle, emptyMessage, emptyAction)`
`CategoryPicker` menampilkan **daftar vertikal yang dapat dicari (mode search)** dengan kotak pencarian kategori di bagian atas, lencana ikon kategori, dan tanda centang terpilih (mendukung multi-pilihan maupun single-pilihan). `WalletPicker` tetap berupa chip berlencana. **Bila daftarnya kosong, komponen otomatis menampilkan `EmptyHint`.** Selalu isi `emptyAction` dengan aksi yang menyelesaikan masalah (mis. `EmptyAction("Tambah wallet", onAddWallet, Icons.Rounded.Add)`), dan isi `emptyTitle`/`emptyMessage` yang spesifik untuk konteks.

#### `ColorChoices(selected, onSelect, modifier)`
Pilihan warna kategori atau wallet dari `CategoryPalette`. `null` = warna bawaan.

#### `MonthPickerDialog(...)`, `AppDatePickerDialog(...)`, `AppTimePickerDialog(...)`, dan `MonthRangeFields(...)`
Pemilih tanggal, jam, bulan, dan rentang bulan bersama. Jangan menduplikasi `DatePickerDialog` atau `TimePickerDialog` Material 3 langsung di fitur. Sel bulan terpilih memakai `primaryContainer`. Rentang ditulis dengan kata ("Okt sampai Des"), bukan tanda hubung.

#### `CategoryEditorSheet(...)` (`CategoryEditorSheet.kt`)
Bottom sheet bersama untuk membuat atau menyunting kategori beserta ikon (`IconCatalog`) dan warnanya. Dipakai di form transaksi maupun pengaturan kategori.

#### `SparkleIcon`, `UsageProgressBar`, dan `QuickShortcutPill` (`Indicators.kt`)
Ikon AI warna solid `primary` (tanpa gradien), progress bar pemakaian batas pengeluaran, dan ubin pintasan cepat vertikal beranda (`Sizes.shortcutTileMin`).

#### `YearPicker(years, selected, onSelect, modifier)`
Pemilih tahun di header tab utama. Tahun terpilih memakai `primary`.

### 6.8 Umpan balik (`Feedback.kt`)

#### `EmptyAction(label, onClick, icon)`
Data untuk tombol di `EmptyState` dan `EmptyHint`. Tombolnya otomatis `Tonal`.

#### `EmptyState(title, message, modifier, icon, tone, action)`
Kosong **satu layar penuh** (wallet tidak ditemukan, data tidak bisa dibuka).

#### `EmptyHint(title, message, icon, tone, action, modifier)`
Kosong **di dalam satu bagian** (daftar transaksi kosong, tidak ada wallet tujuan, belum ada API key, grafik tanpa data).

#### `NoteKind` dan `InfoNote(text, modifier, kind, title)`

| `NoteKind` | Tone | Kapan |
|------------|------|-------|
| `Info` | `Lavender` | Penjelasan tambahan, cara kerja fitur |
| `Success` | `Mint` | Hasil berhasil (tes koneksi berhasil) |
| `Warning` | `Peach` | Peringatan sebelum aksi (tidak bisa dibatalkan, simpan kode ini) |
| `Error` | `Rose` | Galat dari sistem atau penyedia |

Ganti semua `Text(..., style = bodySmall, color = onSurfaceVariant)` yang berdiri sendiri sebagai penjelasan dengan `InfoNote`.

#### `ErrorBanner(text, modifier)`
Galat form. Sama dengan `InfoNote(kind = NoteKind.Error)`. Letakkan di `BottomActionBar` di atas tombol Simpan.

#### Snackbar
Untuk konfirmasi singkat setelah aksi ("Transaksi dihapus" + "Urungkan"). Teruskan `SnackbarHostState` ke `DetailScaffold(snackbar = ...)`.

### 6.9 Modal (`Dialogs.kt`)

#### `SoftDialog(title, onDismissRequest, icon, tone, confirmLabel, onConfirm, confirmEnabled, destructive, secondaryLabel, onSecondary, content)`
Dialog standar, sudut 24 dp (`shapes.extraLarge`), berbatas tipis `outlineVariant`. Isi dialog berjarak `Spacing.md` dan bisa digulir.
- `icon` + `tone`: lencana besar di tengah atas. Disarankan untuk semua dialog.
- `destructive = true`: tombol konfirmasi merah (`Danger`).
- `confirmLabel = null`: tanpa tombol utama (dialog yang isinya pilihan berupa tombol sendiri). Tombol kedua lalu tampil sebagai `Tonal`.
- `secondaryLabel` + `onSecondary`: pilihan kedua selain batal (mis. "Tanpa enkripsi").
- Isi teks memakai `DialogText(text, centered = true)` bila ada ikon.

#### `ConfirmDialog(title, text, confirmLabel, onConfirm, onDismiss, destructive, icon)`
Konfirmasi ya/tidak. `destructive = true` otomatis memberi ikon peringatan dan tone `Rose`.

Wajib dikonfirmasi: hapus data, atur ulang, ganti penyedia AI, arsipkan, pulihkan cadangan.

#### `DialogText(text, centered)`
Teks isi dialog dengan gaya `bodyMedium`.

#### `AppBottomSheet(title, onDismissRequest, confirmLabel, onConfirm, confirmEnabled, content)`
Sheet dari bawah (form singkat, filter, atau detail ringkasan). `confirmLabel` dan `onConfirm` opsional: bila diisi menampilkan tombol utama di bagian bawah. Sudut atas 24 dp (`shapes.extraLarge`).

Jangan memakai `AlertDialog` atau `ModalBottomSheet` mentah.

### 6.10 Bilah (`Bars.kt`)

#### `AppTopBar(title, onBack, actions)`
App bar standar tanpa bayangan, latar `background`. Biasanya tidak dipanggil langsung; pakai `DetailScaffold`.

#### `DetailScaffold(title, onBack, modifier, actions, snackbar, floatingActionButton, bottomBar, content)`
Kerangka layar turunan: app bar, snackbar, FAB, dan bottom bar. Wajib untuk layar turunan (§5.2).

#### `BottomActionBar(content)`
Bilah bawah untuk tombol utama dan `ErrorBanner` di layar form. Berjarak `Spacing.sm`, berpadding gutter.

#### `FormScaffold(title, onBack, saveLabel, onSave, busy, error, saveEnabled, actions, snackbar, content)`
Kerangka form seragam: menggabungkan `DetailScaffold`, `BottomActionBar` berisi `ErrorBanner` + `AppButton`, dan isi bergulir berpadding standar. Pakai untuk seluruh form di `feature/`.

### 6.11 Grafik (`Charts.kt`)

- `BarChart(labels, first, second, firstLabel, secondLabel, height, selected)`: batang dua seri (pemasukan dan pengeluaran) per periode. `BarChart` tidak menggambar nilai 0 atau negatif.
- `QuarterColumns(income, expense, selected)`: versi empat kolom untuk kuartal. Batangnya persegi, sama dengan `BarChart` dan `GroupedBarChart`.
- `MonthColumns(labels, income, expense, modifier, selected)`: versi kolom bulanan bergulir (dipakai di layar Transaksi).
- `PeriodColumns(...)` & `LegendDot(color, label)`: primitif internal/bersama untuk kolom periode bertumpuk dan titik legenda grafik.
- `DonutChart(slices, colors, centerLabel, modifier)`: cincin proporsi. Tanpa data, menampilkan keterangan kosong.
- `GroupedBarChart(...)`: batang berkelompok (pemasukan dan pengeluaran) dengan skala linear dan batang persegi. Bisa digeser mendatar. Dipakai di Masa depan (4 bulan tampil) dan Dompet (6 bulan tampil). Menggantikan `BalanceChart`, yang sudah dihapus.

Grafik diletakkan di dalam `AppCard` atau `SectionCard`. Bila tidak ada data, tampilkan `EmptyHint`, bukan grafik kosong.

### 6.12 Transaksi (`TransactionList.kt`)

- `groupByDay(items)`: mengelompokkan transaksi per hari menjadi `DayGroup` (tanggal, label, arus bersih, daftar item).
- `DayHeader(group)`: kepala kelompok harian dengan nama hari dan badge arus bersih tanpa kotak abu pembungkus.
- `TransactionRow(item, onClick)`: baris transaksi dengan lencana kategori, judul, badge wallet (`Tone.Neutral`), dan nominal bertanda.
- `LazyListScope.transactionGroups(groups, onOpen, onDelete)`: baris transaksi per hari dengan gaya Open List tanpa kotak pembungkus dan tanpa garis melintang.

### 6.13 Navigasi dan daftar lain

- `NavRow(title, icon, tone, onClick, subtitle)` (`NavRow.kt`): baris navigasi dengan lencana ikon dan chevron. Dipakai di daftar menu (Setting). Dibungkus `ListCard`.
- `SwipeToDeleteRow(onDelete, modifier, background, content)` (`SwipeToDeleteRow.kt`): geser untuk hapus. Wajib ada padanannya di layar detail (lihat §11).

### 6.14 Chat (`Chat.kt`, `ChatRichText.kt`)

- `ChatBubble(fromUser, modifier, content)`: pesan pengguna rata kanan memakai `primaryContainer`/`onPrimaryContainer` (sudut asimetris `16/16/16/4 dp`, lebar maks `280 dp`); balasan asisten rata kiri memakai `surfaceContainer`/`onSurface` (sudut asimetris `16/16/4/16 dp`, margin kanan `Spacing.lg`, lebar maks `340 dp`).
- `ChatBubbleText(text, fromUser, modifier)`: merender teks percakapan via `RichChatText` (`bodyMedium`) dengan dukungan Markdown ringan offline: heading (`#`–`###`), tebal (`**`), miring (`*`/`_`), tebal-miring (`***`), coret (`~~`), kode inline (`` ` ``), blok kode (```` ``` ````), daftar poin (`- `)/bernomor (`1. `), kutipan (`>`), dan tautan aman khusus `https://` tanpa userinfo.
- `ChatComposer(value, onValueChange, onSend, label, placeholder, sendDescription, modifier, sendEnabled)`: kolom ketik berbentuk kartu `shapes.large` berlatar `cardSurface` dan berbatas tipis `outlineVariant`, dilengkapi tombol kirim `44 dp` di sisi kanan.
- `EmptyChat` & `ChatScreen`: layar bersih tanpa glow dekoratif, menampilkan kartu saran prompt siap ketuk.

---

## 7. Keadaan kosong: aturan lengkap

Setiap daftar, picker, atau grafik **harus** menangani kosong. Gunakan pola ini:

1. **Judul**: apa yang tidak ada. "Belum ada transaksi", "Tidak ada wallet tujuan".
2. **Pesan**: kenapa kosong dan/atau apa yang akan muncul di sini. "Transfer butuh minimal dua wallet aktif, sedangkan saat ini hanya ada Tunai."
3. **Aksi**: tombol yang menyelesaikan masalah, bila ada. "Tambah wallet", "Catat transaksi", "Kelola kategori".
4. **Ikon dan tone** yang sesuai topik (ikon wallet untuk wallet, ikon struk untuk transaksi).

Bedakan "belum ada sama sekali" dengan "tidak ada hasil untuk filter ini":
- Belum ada: beri aksi untuk membuat.
- Hasil filter kosong: jelaskan dan sarankan filter lain, **tanpa** aksi membuat.

Tampilkan keadaan kosong **hanya setelah data selesai dimuat** (`ui.loaded == true`), supaya tidak berkedip saat layar dibuka.

Jika fitur butuh navigasi ke layar lain untuk menyelesaikan (mis. tambah wallet dari form transaksi), tambahkan parameter callback di composable layar (`onAddWallet: () -> Unit`) dan sambungkan di `navigation/AppRoot.kt`.

---

## 8. Tata letak dan jarak

| Situasi | Aturan |
|---------|--------|
| Kartu di `LazyColumn` tanpa padding horizontal | `Modifier.padding(horizontal = Spacing.gutter)` pada kartu |
| Kartu di `Column` yang sudah `padding(horizontal = Spacing.gutter)` | Tanpa padding tambahan |
| Teks lepas (judul bagian) di `LazyColumn` tanpa padding | `Modifier.padding(horizontal = Spacing.textGutter)` |
| Teks lepas di `Column` berpadding gutter | `Modifier.padding(horizontal = Spacing.xs)` (agar sejajar isi kartu) |
| Jarak antar kartu | `Arrangement.spacedBy(Spacing.lg)`, atau `padding(top = Spacing.lg)` di `LazyColumn` |
| Jarak antar ubin mosaik | `Spacing.sm` |
| Jarak antar elemen di dalam kartu | Sudah diatur `AppCard` (`Spacing.lg`); untuk form panjang `spacing = Spacing.xl` |
| Jarak antar chip atau tombol berdampingan | `Spacing.sm` |
| Padding bawah daftar dengan FAB | `Spacing.fabClearance` |
| Padding atas isi layar turunan | `Spacing.sm` |

Urutan isi layar yang umum, dari atas:
1. Header (`ScreenHeader`) atau app bar (`DetailScaffold`).
2. Satu kartu hero (bila ada), lalu ubin mosaik (bila ada).
3. Kartu ringkasan atau kontrol (`AppCard`, `SectionCard`).
4. `SectionLabel` lalu daftar (`ListCard`, `transactionGroups`) atau `EmptyHint`.
5. `InfoNote` penjelas di bagian paling bawah.

---

## 9. Pengganti komponen Material 3 mentah

| Jangan pakai | Pakai |
|--------------|-------|
| `Button`, `FilledTonalButton`, `OutlinedButton`, `TextButton`, `ElevatedButton` | `AppButton(variant = ...)` |
| `IconButton` | `ActionIcon` |
| `FloatingActionButton`, `ExtendedFloatingActionButton` | `AddFab` / `CatatButton` |
| `Card`, `ElevatedCard`, `OutlinedCard`, `Surface` sebagai kartu | `AppCard`, `SectionCard`, `ListCard` |
| `ListItem` | `ListRow` |
| `OutlinedTextField`, `TextField` | `AppTextField`, `SecretField`, `MoneyField` |
| `ExposedDropdownMenuBox` (pilihan tetap) | `Dropdown` |
| `ExposedDropdownMenuBox` (field yang juga bisa diketik) | `SuggestField` |
| `FilterChip`, `AssistChip`, `InputChip` | `PillChip` |
| `SegmentedButton` | `SegmentedChoice` |
| `AlertDialog`, `BasicAlertDialog` | `SoftDialog`, `ConfirmDialog` |
| `ModalBottomSheet` | `AppBottomSheet` |
| `TopAppBar`, `CenterAlignedTopAppBar` | `DetailScaffold` / `AppTopBar` |
| `Checkbox` + `Text` dalam `Row` | `CheckRow` |
| `Box` + `background(CircleShape)` + `Icon` | `IconBadge` |
| `Text` merah untuk galat | `ErrorBanner` |
| `Text` kecil abu sebagai penjelasan | `InfoNote` |
| `Text("Belum ada ...")` | `EmptyHint` / `EmptyState` |

Yang **boleh** dipakai langsung: `Text`, `Icon` (di dalam komponen), `Row`, `Column`, `Box`, `LazyColumn`, `LazyRow`, `Scaffold` (hanya tab utama), `Switch`, `RadioButton`, `DropdownMenu` + `DropdownMenuItem` (menu titik tiga, beri `shape = MaterialTheme.shapes.medium` dan `containerColor = surfaceContainerLowest`), `DatePickerDialog` (tombolnya `AppButton(variant = Text)`), `SnackbarHostState`, `HorizontalPager`.

---

## 10. Teks dan bahasa

- Semua teks UI dalam **Bahasa Indonesia**. Sapaan: **kamu** (bukan "Anda").
- Huruf kapital hanya di awal kalimat atau label: "Tambah wallet", bukan "Tambah Wallet". Pengecualian: nama fitur atau produk ("Kode Pemulihan", "Xenon", "API key").
- Label tombol berupa kata kerja singkat: "Simpan", "Hapus", "Tambah wallet", "Catat transaksi".
- Judul dialog konfirmasi berupa pertanyaan: "Hapus transaksi?".
- Placeholder berisi contoh: "Misalnya: BCA, GoPay, Dompet".
- Tanda minus uang: `−` (U+2212). Jangan memakai titik pemisah (` · `), bullet, tanda pisah panjang (`—`), atau en dash (`–`) di teks UI. Pecah jadi badge (§6.8) atau tulis dengan kata ("sampai", koma).
- Jangan menampilkan pesan teknis (stack trace, kode HTTP) kepada pengguna.

---

## 11. Aksesibilitas

- Setiap `ActionIcon` wajib punya `contentDescription` yang jelas. Ikon dekoratif (di dalam lencana, di sebelah teks) memakai `contentDescription = null`.
- Warna tidak boleh jadi satu-satunya pembeda: uang memakai tanda `+` atau `−`, status memakai teks di `StatusPill`.
- **Kontras teks minimal 4,5 banding 1** untuk teks biasa, dan 3 banding 1 untuk teks besar. Berlaku untuk teks di atas `primaryContainer`, `Tone.*`, dan ubin mosaik di kedua mode. Pastel tidak boleh dipakai sebagai latar di bawah teks putih.
- Target sentuh minimal 48 dp. Komponen standar sudah memenuhi; jangan mengecilkan `ActionIcon` atau `PillChip`.
- Pilihan tunggal memakai `role = Role.RadioButton` atau `Role.Tab` (sudah di `PillChip`, `SegmentedChoice`, `ListRow(role = ...)`).
- Aksi geser (swipe hapus) harus punya padanan: aksi aksesibilitas (sudah di `SwipeToDeleteRow`) atau tombol di layar detail.

---

## 12. Layar contoh untuk ditiru

| Butuh pola | Lihat |
|------------|-------|
| Tab utama dengan hero, ubin mosaik, kartu, dan daftar transaksi | `feature/dashboard/DashboardScreen.kt` |
| Tab utama dengan daftar di `ListCard` | `feature/wallets/WalletScreens.kt` → `WalletsScreen` |
| Menu pengaturan | `feature/settings/SettingsScreens.kt` → `SettingsScreen` |
| Form dengan `BottomActionBar`, picker, empty state di form | `feature/transactions/TransactionFormScreen.kt` → `TransactionFormScreen` |
| Form sederhana dengan pratinjau | `feature/wallets/WalletFormScreen.kt` → `WalletFormScreen` |
| `SectionCard` dengan status dan tombol | `feature/settings/SecurityScreen.kt`, `feature/settings/DataScreens.kt` |
| Daftar kartu dengan aksi per item | `feature/settings/AiScreens.kt` → `CredentialCard` |
| Pilihan radio dalam daftar | `feature/settings/AppearanceScreen.kt` |
| Bottom sheet form | `core/ui/components/CategoryEditorSheet.kt` → `CategoryEditorSheet` |
| Alur dialog bertahap | `feature/settings/DataScreens.kt` + `feature/settings/DataBackupDialogs.kt` (`BackupStage`) |
| Dialog dengan kode yang harus diketik | `feature/settings/DataBackupDialogs.kt` → `RecoveryDialog` |
| Layar penuh tanpa navigasi | `feature/lock/LockScreen.kt` |

---

## 13. Menambah komponen baru

Lakukan hanya bila tidak ada komponen di §6 yang cocok. Komponen baru **wajib** ditambahkan ke dokumen ini sebelum dianggap selesai.

### 13.1 Langkah

1. Pilih berkas yang sesuai kelompoknya di `core/ui/components/` (lihat §1.2). Buat berkas baru hanya bila tidak ada yang cocok, dan jaga berkas di bawah sekitar 400 baris.
2. Pakai token (`Spacing`, `Sizes`, `BadgeSize`, `MaterialTheme.shapes`, `ControlShape`, `PillShape`, `colorScheme`, `Tone`). Jangan angka atau warna lepas.
3. Parameter `modifier: Modifier = Modifier` adalah **parameter opsional pertama** (aturan lint `ModifierParameter`).
4. Tulis KDoc satu sampai dua kalimat: untuk apa dan kapan dipakai. Tulis juga apa yang tidak boleh dilakukan bila ada.
5. Pastikan tampil benar di mode terang dan gelap. Kontras minimal sesuai §11. Pakai `colorScheme.isLight` bila perlu membedakan, bukan `isSystemInDarkTheme()`.
6. Tambahkan entri komponen baru di dokumen ini: baris di §1.2, dan satu entri di kelompok yang sesuai di §6 dengan kapan dipakai, cara pakai, dan jangan.
7. Bila komponen itu menambah atau mengubah token, perbarui tabel di §2 atau §3 juga.
8. Tambahkan baris komponen baru ke tabel di `docs/architecture/06-ui-navigasi-state.md` §5.

### 13.2 Templat

```kotlin
/**
 * <Untuk apa>. <Kapan dipakai>. Jangan dipakai untuk <kasus yang salah>.
 */
@Composable
fun NamaKomponen(
    /* parameter wajib */,
    modifier: Modifier = Modifier,
    /* parameter opsional */,
) {
    val scheme = MaterialTheme.colorScheme
    // Pakai token. Tidak ada .dp atau Color(...) lepas.
}
```

### 13.3 Entri di §6 (templat)

```markdown
#### `NamaKomponen(parameter, modifier)`
Satu kalimat: apa yang ditampilkan.
- Kapan: ...
- Jangan: ...
```

---

## 14. Daftar periksa sebelum selesai

Centang semua sebelum menyatakan pekerjaan UI selesai:

- [ ] Tidak ada `.dp` lepas untuk jarak di layar fitur; semua dari `Spacing`.
- [ ] Tidak ada `Color(0x...)` atau `Color.Red/Gray/...` di layar fitur.
- [ ] Tidak ada `RoundedCornerShape(...)` lepas di layar fitur; pakai bentuk di §2.4.
- [ ] Tidak ada komponen dari kolom "Jangan pakai" di §9.
- [ ] Layar turunan memakai `DetailScaffold`; tab utama memakai `ScreenHeader`.
- [ ] Hanya satu tombol `Primary` atau FAB per layar.
- [ ] Setiap daftar, picker, atau grafik punya keadaan kosong yang menjelaskan dan (bila bisa) memberi aksi.
- [ ] Galat form tampil lewat `ErrorBanner`; penjelasan lewat `InfoNote`.
- [ ] Aksi merusak: tombol `DangerSoft` lalu `ConfirmDialog(destructive = true)`.
- [ ] Setiap `ActionIcon` punya `contentDescription` bahasa Indonesia.
- [ ] Nominal memakai `AmountText` atau tanda `+ ` atau `− `.
- [ ] Badge identitas memakai `Tone.Neutral`. Hijau hanya untuk pemasukan.
- [ ] Tidak ada pastel di mode gelap.
- [ ] Tidak ada ` · `, `–`, `—`, atau bullet di teks UI; keterangan ringkas memakai `BadgeRow` dan `StatusPill`.
- [ ] Flow dikumpulkan dengan `collectAsStateWithLifecycle()`; item `LazyColumn` atau `LazyRow` punya `key` yang stabil.
- [ ] Teks bahasa Indonesia, sapaan "kamu", kapital hanya di awal.
- [ ] `.\gradlew.bat :app:assembleDebug` berhasil.

---

## 15. Riwayat keputusan

| Tanggal | Keputusan | Catatan |
|---------|-----------|---------|
| 2026-10 | Palet navy bank, kartu putih tanpa bayangan | Digantikan oleh revamp di bawah |
| 2026-10-22 | Revamp: terang memakai sage pastel sebagai warna utama, gelap memakai abu netral murni | [Spesifikasi](superpowers/specs/2026-10-22-revamp-ui-design.md) |
| 2026-10-22 | Badge identitas dipindah ke `Tone.Neutral` | Hijau hanya untuk pemasukan |
| 2026-10-22 | Sudut diturunkan: kartu 12 dp, dialog 16 dp, tombol 8 dp, pil 6 dp, lencana 8 dp | Tidak bulat penuh |
| 2026-10-22 | Mosaik hanya di Beranda | Layar lain belum diputuskan |
| 2026-10-27 | Batang grafik (`BarChart`, `QuarterColumns`) dibuat persegi, sama dengan `GroupedBarChart` | [Rencana revamp](superpowers/plans/2026-10-27-revamp-ui-bertahap.md) tahap 1 |
| 2026-10-27 | Ringkasan hutang satu kartu per angka. Tombol Lunasi bulan ini jadi tonal supaya satu tombol utama per layar | Rencana tahap 6, aturan §0 nomor 6 |
| 2026-10-27 | Audit `feature/` bersih: tidak ada komponen Material mentah, `Color(0x…)`, atau `.dp` jarak lepas | Rencana tahap 10, langkah 3 |
| 2026-11-15 | Revamp UI keseluruhan bergaya **Google Gemini** | Digantikan oleh revamp di bawah |
| 2026-12-23 | Revamp **Soft Minimalist Mint-Teal & Ice-Slate** Material 3: kanvas `#F8FAFC`/`#FFFFFF`/`#178579`/`#DFF5F1`/`#E6F2FC` & dark-slate `#0E1418`/`#161F26`/`#4FD1C5`/`#153835`/`#162738`, radius `8–24 dp`, kontrol & FAB kapsul penuh, lencana ikon bulat, tanpa gradien/glow, dan multipreview Light + Dark (`@XenonScreenPreview`) di seluruh 29 layar `feature/` | Penyeragaman komponen, token, dan tooling Android Studio |
