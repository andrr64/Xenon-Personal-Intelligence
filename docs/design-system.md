# Design System Smart Money

Dokumen ini adalah **aturan wajib** untuk semua kode UI di aplikasi Smart Money (Jetpack Compose, Material 3).
Tujuannya: setiap layar terlihat seragam, siapa pun (manusia atau model AI) yang menulisnya.

Baca dokumen ini **sebelum** menulis atau mengubah kode di `feature/**` atau `core/ui/**`.
Kalau aturan di sini bertentangan dengan kebiasaan Material 3 bawaan, **ikuti dokumen ini**.

---

## 0. Aturan emas (hafalkan ini dulu)

1. **Jangan membuat komponen visual sendiri di layar.** Pakai komponen dari `core/ui/components/`. Kalau komponen yang dibutuhkan belum ada, tambahkan dulu ke `core/ui/components/`, baru dipakai di layar.
2. **Jangan menulis angka jarak atau ukuran lepas** (`16.dp`, `24.dp`, dst.) di layar. Pakai `Spacing`, `Sizes`, dan `BadgeSize` dari `core/ui/theme/Dimens.kt`.
3. **Jangan menulis warna lepas** (`Color(0xFF...)`, `Color.Red`, dst.) di layar. Pakai `MaterialTheme.colorScheme.*`, `LocalMoneyColors.current`, atau `Tone`.
4. **Jangan memakai komponen Material 3 mentah** yang sudah punya pengganti (lihat tabel di §9). Contoh: jangan `Button`, pakai `AppButton`. Jangan `OutlinedTextField`, pakai `AppTextField`.
5. **Bagian yang kosong tidak boleh hanya menampilkan label.** Selalu tampilkan `EmptyHint` atau `EmptyState` yang menjelaskan *kenapa kosong* dan *apa yang bisa dilakukan* (lihat §7).
6. **Satu layar, satu tombol utama.** Hanya satu `AppButton` dengan `ButtonVariant.Primary` (atau satu FAB) per layar.
7. **Nominal uang selalu lewat `AmountText`** (atau pola `+ `/`− ` yang sama), tidak pernah mengandalkan warna saja.
8. **Badge, bukan pemisah.** Keterangan ringkas (wallet, tanggal, catatan, jumlah, periode) ditampilkan sebagai beberapa `StatusPill` di dalam `BadgeRow`, bukan satu kalimat yang disambung ` · `, `–`, atau `—` (lihat §6.9).

Kalau ragu, cari layar yang sudah ada dengan pola serupa dan tiru strukturnya (lihat §11).

---

## 1. Lokasi berkas

| Berkas | Isi |
|--------|-----|
| `core/ui/theme/Theme.kt` | Skema warna terang/gelap, `MoneyColors`, `SmartMoneyTheme` |
| `core/ui/theme/Type.kt` | Tipografi dan bentuk sudut (`SmartMoneyShapes`) |
| `core/ui/theme/Dimens.kt` | Token jarak (`Spacing`), ukuran (`Sizes`), ukuran lencana (`BadgeSize`), helper `isLight`, `raised`, `ledgerHead`/`onLedgerHead` |
| `core/ui/components/Components.kt` | `AmountText`, `Tone`, `IconBadge`, `CategoryAvatar`, `WalletAvatar`, `TransferAvatar`, kartu saldo, `SectionLabel`, `ScreenHeader`, `KeyValueRow`, `SwipeToDeleteRow`, `YearPicker`, `LoadingBox`, `Dot` |
| `core/ui/components/Buttons.kt` | `AppButton`, `ButtonVariant`, `ButtonSize`, `ActionIcon`, `AddFab`, `CatatButton` |
| `core/ui/components/Surfaces.kt` | `AppCard`, `ListCard`, `ListDivider`, `SectionCard`, `ListRow`, `Chevron`, `BadgeRow`, `StatusPill` |
| `core/ui/components/Feedback.kt` | `EmptyState`, `EmptyHint`, `EmptyAction`, `InfoNote`, `NoteKind`, `ErrorBanner` |
| `core/ui/components/Forms.kt` | `AppTextField`, `SecretField`, `Dropdown`, `SuggestField`, `MoneyField`, `SelectField`, `FormSection`, `CheckRow`, `SegmentedChoice`, `PillChip`, `CategoryPicker`, `WalletPicker`, `ColorChoices`, `AmountEntry` |
| `core/ui/components/Dialogs.kt` | `SoftDialog`, `ConfirmDialog`, `DialogText`, `AppBottomSheet` |
| `core/ui/components/Bars.kt` | `AppTopBar`, `DetailScaffold`, `BottomActionBar` |
| `core/ui/components/TransactionList.kt` | `groupByDay`, `DayHeader`, `TransactionRow`, `transactionGroups` |
| `core/ui/components/Charts.kt` | `BarChart`, `QuarterColumns`, `DonutChart`, `BalanceChart` |

Semua komponen berada di paket `com.andreas.smartmoney.core.ui.components`.
Token berada di paket `com.andreas.smartmoney.core.ui.theme`.

---

## 2. Token

### 2.1 Jarak: `Spacing`

| Token | Nilai | Dipakai untuk |
|-------|-------|---------------|
| `Spacing.xxs` | 2 dp | Jarak judul–subjudul di dalam baris |
| `Spacing.xs` | 4 dp | Jarak sangat rapat (label kecil, ikon kecil) |
| `Spacing.sm` | 8 dp | Jarak antar chip, antar tombol berdampingan, label form ke isinya |
| `Spacing.md` | 12 dp | Jarak antar item di dalam kartu kecil, antar kartu di daftar AI |
| `Spacing.lg` | 16 dp | Jarak standar antar kartu di satu layar, isi bottom sheet |
| `Spacing.xl` | 20 dp | Jarak antar bagian form di dalam kartu |
| `Spacing.xxl` | 24 dp | Padding dialog, jarak sebelum judul bagian |
| `Spacing.xxxl` | 32 dp | Padding `EmptyState` layar penuh |
| `Spacing.gutter` | 16 dp | **Tepi kiri-kanan kartu terhadap layar** |
| `Spacing.textGutter` | 20 dp | **Tepi kiri-kanan teks lepas** (judul bagian, header hari) |
| `Spacing.cardPadding` | 20 dp | Padding isi `AppCard` (sudah otomatis) |
| `Spacing.fabClearance` | 96 dp | Padding bawah daftar yang punya FAB |

Kalau butuh nilai di antara token, **jumlahkan token**, misalnya `Spacing.md + Spacing.xxs` (14 dp). Jangan menulis `14.dp`.

Pengecualian yang boleh memakai `.dp` langsung: ketebalan garis (`1.dp`, `2.dp`), ukuran ikon kecil di dalam komponen inti (`18.dp`, `20.dp`), dan tinggi grafik. Di layar fitur, hampir tidak pernah perlu.

### 2.2 Ukuran: `Sizes`

| Token | Nilai | Dipakai untuk |
|-------|-------|---------------|
| `Sizes.buttonLarge` | 52 dp | Tinggi tombol `ButtonSize.Large` |
| `Sizes.buttonMedium` | 44 dp | Tinggi tombol `ButtonSize.Medium` |
| `Sizes.listRowMin` | 64 dp | Tinggi minimum `ListRow` |
| `Sizes.field` | 56 dp | Tinggi minimum `SelectField` |

Biasanya tidak dipakai langsung di layar; komponen sudah memakainya.

### 2.3 Lencana ikon: `BadgeSize`

| Ukuran | Kotak | Ikon | Dipakai untuk |
|--------|-------|------|---------------|
| `BadgeSize.XSmall` | 24 dp | 14 dp | Di dalam chip, di dalam `InfoNote`, ubin arus kas |
| `BadgeSize.Small` | 32 dp | 18 dp | Kepala kartu saldo, latar swipe-hapus |
| `BadgeSize.Medium` | 44 dp | 22 dp | **Default.** Baris daftar, kepala `SectionCard`, `EmptyHint` |
| `BadgeSize.Large` | 56 dp | 28 dp | Dialog, `EmptyState`, pratinjau di form |
| `BadgeSize.Hero` | 88 dp | 40 dp | Identitas layar penuh: kunci PIN, onboarding, Tentang |

Bentuk lencana selalu kotak membulat 32% (`BadgeSize.shape()`). **Tidak ada lencana lingkaran.**

### 2.4 Sudut: `MaterialTheme.shapes`

| Bentuk | Radius | Dipakai untuk |
|--------|--------|---------------|
| `shapes.small` | 10 dp | Field input, `SelectField` |
| `shapes.medium` | 12 dp | Ubin arus kas, `InfoNote`, `EmptyHint`, menu dropdown |
| `shapes.large` | 16 dp | **Semua kartu** (`AppCard`, `ListCard`, `SectionCard`) |
| `shapes.extraLarge` | 20 dp | Kartu saldo (hero), dialog, bottom sheet |
| `ControlShape` | 12 dp | Tombol, chip, wadah `SegmentedChoice`, FAB |
| `CircleShape` | pil | `StatusPill`, titik indikator (`Dot`) |

### 2.5 Helper warna permukaan

- `MaterialTheme.colorScheme.isLight`: `true` bila tema aktif terang. **Jangan pakai `isSystemInDarkTheme()`** di komponen, karena pengguna bisa memilih tema berbeda dari sistem.
- `MaterialTheme.colorScheme.raised`: warna permukaan "terangkat" (putih di terang, lebih terang dari kartu di gelap). Dipakai untuk segmen terpilih.
- `MaterialTheme.colorScheme.ledgerHead` / `onLedgerHead`: latar dan teks kepala navy kartu saldo (navy `primary` di terang, navy tua `primaryContainer` di gelap). Sudah dipakai `BalanceHero`; jarang perlu dipanggil langsung.

---

## 3. Warna

Palet aplikasi adalah **navy bank** (dipilih pemilik, Oktober 2026): biru navy sebagai warna utama, latar abu kebiruan sangat terang, kartu putih tanpa bayangan. Mint, peach, dan mawar tetap dipakai sebagai aksen. Warnanya sudah final. **Jangan mengubah `Theme.kt`** kecuali diminta pemilik.

### 3.1 Peran warna permukaan

| Warna | Peran |
|-------|-------|
| `colorScheme.background` | Latar layar (semua `Scaffold`) |
| `colorScheme.surfaceContainerLowest` | Latar **kartu**, field, dialog, bottom sheet, menu |
| `colorScheme.surfaceContainerLow` | Latar `EmptyHint` dan `InfoNote` netral, kepala `SectionCard` dan kepala kartu harian transaksi |
| `colorScheme.surfaceContainer` | Latar `ActionIcon` tonal |
| `colorScheme.surfaceContainerHigh` | Track `SegmentedChoice`, `Tone.Neutral` |
| `colorScheme.primaryContainer` | Chip terpilih, tombol `Tonal`, `Tone.Lavender`, kepala kartu saldo di mode gelap |
| `colorScheme.primary` | Tombol `Primary`, FAB, kepala kartu saldo di mode terang |
| `colorScheme.outlineVariant` | Garis field, garis chip tidak terpilih, pemisah |
| `colorScheme.onSurfaceVariant` | Teks sekunder (subjudul, label, keterangan) |
| `colorScheme.outline` | Teks paling redup (placeholder, chevron) |
| `colorScheme.error` / `errorContainer` | Hanya untuk aksi merusak dan galat |

### 3.2 `Tone`: pasangan warna pastel

`Tone` dipakai untuk lencana ikon, badge (`StatusPill`), dan `InfoNote`. Setiap `Tone` punya latar (`tone.container()`) dan isi (`tone.onContainer()`).

| Tone | Warna | Arti yang disarankan |
|------|-------|----------------------|
| `Tone.Lavender` | Biru navy muda (`primaryContainer`; nama lama dipertahankan) | Utama, netral-positif, identitas aplikasi, transfer, badge wallet |
| `Tone.Mint` | Hijau mint | Berhasil, aktif, pemasukan, aman |
| `Tone.Peach` | Oranye muda | Peringatan ringan, "segera", "disarankan", diarsipkan |
| `Tone.Rose` | Merah muda | Bahaya, hapus, galat, pengeluaran, AI |
| `Tone.Neutral` | Abu | Tidak aktif, belum ada, bawaan |

Di daftar menu (mis. layar Setting), pakai `Tone` berselang-seling supaya tidak monoton, tetapi tetap pilih yang artinya cocok.

### 3.3 Warna uang

```kotlin
val money = LocalMoneyColors.current
money.income   // hijau, untuk pemasukan
money.expense  // merah, untuk pengeluaran
```

Aturan: warna uang **selalu** disertai tanda `+ ` atau `− ` (minus Unicode U+2212, bukan tanda hubung). `AmountText(money, type = ...)` sudah melakukannya.

### 3.4 Warna kategori dan wallet

Warna kustom kategori/wallet disimpan sebagai hex di database. Tampilkan lewat `CategoryAvatar`, `WalletAvatar`, atau `TintedBadge`; komponen ini sudah mengatur semburat dan kontras untuk mode gelap. Pilihan warna hanya dari `ColorChoices` (palet `CategoryPalette`).

---

## 4. Tipografi

Satu keluarga huruf (sans-serif sistem). Hierarki dari ukuran dan ketebalan.

| Gaya | Dipakai untuk |
|------|---------------|
| `BalanceAmountStyle` | Angka saldo besar di kartu hero (sudah dipakai `BalanceHero`) |
| `displaySmall` | Nominal yang sedang diketik di `AmountEntry` |
| `headlineMedium` | Judul tab utama (`ScreenHeader`), judul onboarding |
| `headlineSmall` | Judul dialog dan bottom sheet |
| `titleLarge` | Judul app bar layar turunan, judul `EmptyState` |
| `titleMedium` | Judul baris daftar, judul `SectionCard` berikon, nominal di baris |
| `titleSmall` | Judul bagian (`SectionLabel`), judul `SectionCard` tanpa ikon, judul `EmptyHint` |
| `bodyLarge` | Paragraf penjelas di layar onboarding/kunci |
| `bodyMedium` | Isi dialog, isi kartu |
| `bodySmall` | Subjudul baris, teks `InfoNote` |
| `labelLarge` | Teks tombol, chip, label `FormSection` |
| `labelMedium` | Label kecil di ubin |
| `labelSmall` | Teks `StatusPill` |

Teks sekunder memakai warna `onSurfaceVariant`. Jangan menurunkan alpha teks secara manual kecuali di atas kartu hero.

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
- Field dikelompokkan di dalam `AppCard`. Satu kartu = satu kelompok makna (nominal; wallet+kategori; tanggal+catatan).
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

Untuk setiap komponen: **kapan dipakai**, **cara pakai**, dan **jangan**.

### 6.1 Ikon

#### `IconBadge`
Satu-satunya cara menampilkan ikon dengan latar.
```kotlin
IconBadge(Icons.Rounded.Lock, Tone.Lavender)                          // Medium, default
IconBadge(Icons.Rounded.Warning, Tone.Rose, size = BadgeSize.Large)
IconBadge(icon, containerColor, contentColor, size = BadgeSize.Hero)  // warna khusus (jarang)
```
Jangan: `Box(Modifier.size(..).background(.., CircleShape)) { Icon(..) }`.

#### `CategoryAvatar(iconKey, colorHex, size = BadgeSize.Medium)`
Lencana kategori. `iconKey` dari database; kunci tak dikenal otomatis jadi ikon generik.

#### `WalletAvatar(type, colorHex, size = BadgeSize.Medium)`
Lencana wallet. Ikon otomatis sesuai `WalletType` (tunai, bank, e-wallet, tabungan, lainnya). Untuk mendapat ikonnya saja: `walletType.icon()`.

#### `TransferAvatar()`
Lencana transfer (ikon panah dua arah, lavender). Jangan memakai ikon wallet untuk transfer.

#### Ikon polos (tanpa latar)
Hanya di dalam `ActionIcon`, field (`leadingIcon`), menu dropdown, dan `Chevron()`. Pakai set `Icons.Rounded.*` (atau `Icons.AutoMirrored.Rounded.*` untuk ikon berarah). Jangan mencampur `Outlined`/`Filled`, kecuali ikon tab navigasi bawah yang sudah ada.

### 6.2 Tombol

#### `AppButton(text, onClick, modifier, variant, size, icon, enabled, loading)`

| `ButtonVariant` | Tampilan | Kapan |
|-----------------|----------|-------|
| `Primary` | Ungu penuh | Aksi utama layar/dialog. **Maksimal satu per layar.** |
| `Tonal` | Lavender muda | Aksi kedua yang penting (Ubah PIN, Uji pool, aksi di `EmptyHint`) |
| `Outline` | Transparan bergaris | Alternatif netral (Pulihkan, Tes koneksi, Arsipkan) |
| `DangerSoft` | Merah muda | **Membuka** aksi merusak (Atur ulang, Matikan PIN). Belum merusak. |
| `Danger` | Merah penuh | **Mengonfirmasi** aksi merusak. Hanya di dialog. |
| `Text` | Teks saja | Batal, Lewati, tombol di `DatePickerDialog` |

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

#### `ActionIcon(icon, contentDescription, onClick, enabled, tonal, tint)`
Tombol ikon. `contentDescription` **wajib** berisi teks bahasa Indonesia ("Kembali", "Hapus transaksi").
- `tonal = false` (default): di app bar dan di dalam baris.
- `tonal = true`: di header tab utama dan panah periode, supaya terlihat sebagai tombol.
- `tint = MaterialTheme.colorScheme.error` untuk ikon hapus.

#### `AddFab(label, onClick, icon = Add)` dan `CatatButton(onClick)`
FAB berbentuk pil dengan label. `CatatButton` = `AddFab("Catat", ...)`. Untuk layar lain: `AddFab("Kategori", ...)`, `AddFab("API key", ...)`. Jangan memakai `FloatingActionButton` bulat tanpa label.

### 6.3 Kartu dan daftar

#### `AppCard(modifier, contentPadding, spacing, onClick, content)`
Kartu dasar berpadding 20 dp, isi berjarak `Spacing.lg`. Untuk mengelompokkan field atau konten bebas.
```kotlin
AppCard(Modifier.padding(horizontal = Spacing.gutter)) { /* ... */ }   // di LazyColumn tanpa padding horizontal
AppCard { /* ... */ }                                                  // di Column yang sudah berpadding gutter
AppCard(spacing = Spacing.xl) { FormSection(...) ; FormSection(...) }  // banyak bagian form
```
Ingat: `AppCard` sudah `fillMaxWidth()`. Tepi layar diatur oleh pemanggil (lihat §8).

#### `SectionCard(title, modifier, subtitle, icon, tone, trailing, content)`
Kartu bergaya pernyataan rekening: kepala abu tipis (`surfaceContainerLow`) berisi lencana kecil + judul + subjudul + elemen kanan, lalu badan putih berisi `content`. Tanpa `content`, kartu hanya berisi kepalanya di atas latar putih. Pakai untuk kartu bertopik (Kunci PIN, Cadangan, Penyedia AI, Pengeluaran per kategori).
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

#### `ListCard` + `ListRow` + `ListDivider`
Untuk daftar item yang bisa diketuk (menu setting, wallet, tema). `ListCard` tanpa padding; setiap `ListRow` sudah berpadding. Letakkan `ListDivider()` **di antara** baris (bukan sebelum baris pertama).

```kotlin
ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
    items.forEachIndexed { index, item ->
        if (index > 0) ListDivider()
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

`ListRow` parameter penting:
- `leading`: hampir selalu sebuah lencana (`IconBadge`, `CategoryAvatar`, `WalletAvatar`).
- `trailing`: `Chevron()` (membuka layar lain), `AmountText`, `Switch`, `RadioButton(onClick = null)`, `StatusPill`, atau `ActionIcon` menu.
- `subtitleContent`: pengganti `subtitle` bila butuh isi khusus (mis. deretan `StatusPill`).
- `enabled = false`: baris redup dan tidak bisa diketuk (fitur "Segera").
- `role = Role.RadioButton` untuk pilihan tunggal.

Untuk daftar panjang di `LazyColumn` yang tiap barisnya item terpisah (transaksi, kategori), baris digabung jadi satu kartu dengan sudut atas di baris pertama dan sudut bawah di baris terakhir. Untuk transaksi, cukup panggil `transactionGroups(groups, onOpen, onDelete)`: satu hari = satu kartu dengan kepala abu (`DayHeader`: nama hari + badge arus bersih), lalu baris transaksi berbadge (wallet, wallet tujuan, catatan).

#### `StatusPill(text, modifier, tone = Tone.Neutral, dot = false)`
Badge kecil berbentuk pil: label status sekaligus keterangan ringkas (wallet, tanggal, catatan, jumlah). Teks panjang terpotong dengan elipsis. **Selalu tulis `tone =` dengan nama** (parameter kedua adalah `modifier`). Untuk beberapa badge berjajar, pakai `BadgeRow` (§6.9).
```kotlin
StatusPill("Aktif", tone = Tone.Mint, dot = true)
StatusPill("Diarsipkan", tone = Tone.Peach)
StatusPill("Segera")
```

#### Kartu saldo (gaya pernyataan rekening)
- `BalanceHero(title, amount, icon = ...)`: kartu putih bersudut `extraLarge` dengan kepala navy (ikon + judul) dan satu angka besar di badan.
- `BalanceSummary(title, amount, incomeLabel, income, expenseLabel, expense, icon = ...)`: kartu saldo plus baris mutasi pemasukan dan pengeluaran.
- `FlowTiles(incomeLabel, income, expenseLabel, expense)`: dua baris mutasi, masing-masing badge label (mint/mawar) di kiri dan nominal bertanda di kanan, dipisah garis putus-putus. Dipakai di dalam `AppCard` atau di kartu saldo (`onHero = true`).
Hanya satu kartu hero per layar, di bagian atas.

#### `KeyValueRow(label, value)`
Baris label kiri, nilai kanan. Untuk ringkasan (statistik, pratinjau cadangan).

### 6.4 Teks bagian dan header

- `ScreenHeader(title, subtitle, actions)`: hanya untuk tab utama.
- `SectionLabel(text, modifier, trailing)`: judul kecil di atas kartu/daftar. Beri `Modifier.padding(horizontal = Spacing.textGutter)` bila berada di `LazyColumn` tanpa padding. Untuk label pertama tepat di bawah header, tambahkan `.padding(top = 0.dp)` bila jaraknya terlalu besar.
- `DayHeader`: kepala kartu harian, sudah dipakai oleh `transactionGroups`, jangan dipanggil manual.

### 6.5 Form

#### `AppTextField(value, onValueChange, label, modifier, placeholder, supportingText, error, isError, singleLine, enabled, readOnly, prefix, leadingIcon, trailingIcon, keyboardOptions, keyboardActions, visualTransformation)`
Field teks standar. Sudah `fillMaxWidth()`.
- `error` (String) menggantikan `supportingText` dan membuat garis merah.
- `isError = true` tanpa `error` untuk menandai field tanpa teks galat (galat ditampilkan di `ErrorBanner`).
- Beri `placeholder` berisi contoh nyata: "Misalnya: makan siang".

#### `SecretField(value, onValueChange, label, ..., numeric, imeDone, keyboardActions)`
Untuk PIN, kata sandi, API key. Sudah punya tombol tampil/sembunyikan. Jangan memakai `PasswordVisualTransformation` manual.

#### `MoneyField(label, digits, onDigitsChange, error, supportingText, enabled)`
Field nominal kecil (saldo awal). `digits` adalah string angka mentah; titik ribuan hanya tampilan, dan kursor dipetakan lewat `MoneyInput` supaya tetap di tempat pengguna mengetik. Simpan `digits` lewat `MoneyInput.normalize`. Jangan menaruh `MoneyInput.grouped(...)` sebagai nilai field.

#### `AmountEntry(digits, onDigitsChange, accent, focusRequester)`
Nominal besar di form transaksi. Memakai pemetaan kursor yang sama dengan `MoneyField`. Bungkus dengan `AppCard`.

#### `Dropdown(label, items, selected, itemLabel, onSelect, modifier, enabled, placeholder)`
Pilihan dari daftar (lebih dari ±4 pilihan, atau pilihan berteks panjang). Tidak bisa diketik.

#### `SuggestField(value, onValueChange, label, suggestions, modifier, placeholder, supportingText)`
Field teks yang juga menawarkan saran dari `suggestions` yang cocok dengan isinya. Pengguna tetap bisa mengetik nilai baru. Saran tidak muncul bila tidak ada yang cocok. Dipakai untuk kreditur (daftar dari `DebtRules.creditorSuggestions`).

#### `SegmentedChoice(items, selected, label, onSelect, modifier, accent)`
Pilihan tunggal 2–3 opsi yang selalu terlihat (jenis transaksi, Bulan/Kuartal, jenis kategori). `accent` opsional memberi warna teks segmen terpilih.

Kapan pakai apa:

| Jumlah opsi | Komponen |
|-------------|----------|
| 2–3, singkat, sering diganti | `SegmentedChoice` |
| 2–6, sebagai filter daftar | `PillChip` di `LazyRow` |
| Banyak atau dinamis, untuk memilih data (wallet, kategori) | `WalletPicker` / `CategoryPicker` |
| Banyak, statis, berteks | `Dropdown` |
| 2–4 dengan penjelasan per opsi | `ListCard` + `ListRow(role = Role.RadioButton)` + `RadioButton` |

#### `PillChip(label, selected, onClick, leading, trailingIcon, contentDescription)`
Chip pilihan. Dipakai untuk filter dan oleh picker. Jangan memakai `FilterChip`/`AssistChip`.

#### `WalletPicker(wallets, selectedId, onSelect, emptyTitle, emptyMessage, emptyAction)` dan `CategoryPicker(categories, selectedId, onSelect, emptyAction)`
Chip berlencana. **Bila daftarnya kosong, komponen otomatis menampilkan `EmptyHint`.** Selalu isi `emptyAction` dengan aksi yang menyelesaikan masalah (mis. `EmptyAction("Tambah wallet", onAddWallet, Icons.Rounded.Add)`), dan isi `emptyTitle`/`emptyMessage` yang spesifik untuk konteks.

#### `SelectField(label, value, icon, onClick)`
Field yang membuka pemilih lain (tanggal). Tampilannya sama dengan field teks.

#### `FormSection(label, hint, content)`
Label kecil di atas sekelompok input (Wallet, Kategori, Warna, Ikon). Jangan menulis `Text(label, style = labelLarge)` sendiri.

#### `CheckRow(checked, onCheckedChange, label)`
Kotak centang; seluruh baris bisa diketuk.

#### `ColorChoices(selected, onSelect)`
Pilihan warna kategori/wallet. `null` = warna bawaan.

### 6.6 Umpan balik

#### `EmptyState(title, message, icon, tone, action)`
Kosong **satu layar penuh** (wallet tidak ditemukan, data tidak bisa dibuka).

#### `EmptyHint(title, message, icon, tone, action, modifier)`
Kosong **di dalam satu bagian** (daftar transaksi kosong, tidak ada wallet tujuan, belum ada API key, grafik tanpa data).

`EmptyAction(label, onClick, icon = null)` untuk tombol di keduanya. Tombolnya otomatis `Tonal`.

#### `InfoNote(text, modifier, kind = NoteKind.Info, title = null)`

| `NoteKind` | Kapan |
|------------|-------|
| `Info` | Penjelasan tambahan, cara kerja fitur |
| `Success` | Hasil berhasil (tes koneksi berhasil) |
| `Warning` | Peringatan sebelum aksi (tidak bisa dibatalkan, simpan kode ini) |
| `Error` | Galat dari sistem/penyedia |

Ganti semua `Text(..., style = bodySmall, color = onSurfaceVariant)` yang berdiri sendiri sebagai penjelasan dengan `InfoNote`.

#### `ErrorBanner(text)`
Galat form. Sama dengan `InfoNote(kind = NoteKind.Error)`. Letakkan di `BottomActionBar` di atas tombol Simpan, atau tepat di atas tombol utama.

#### Snackbar
Untuk konfirmasi singkat setelah aksi ("Transaksi dihapus" + "Urungkan"). Teruskan `SnackbarHostState` ke `DetailScaffold(snackbar = ...)`.

#### `LoadingBox()`
Indikator memuat di tengah. Pakai `loading = true` di `AppButton` untuk aksi tombol.

### 6.7 Modal

#### `SoftDialog(title, onDismissRequest, icon, tone, confirmLabel, onConfirm, confirmEnabled, destructive, secondaryLabel = "Batal", onSecondary, content)`
Dialog standar. Isi dialog berjarak `Spacing.md` dan bisa digulir.
- `icon` + `tone`: lencana besar di tengah atas. Disarankan untuk semua dialog.
- `destructive = true`: tombol konfirmasi merah (`Danger`).
- `confirmLabel = null`: tanpa tombol utama (mis. dialog yang isinya pilihan berupa tombol sendiri). Tombol kedua lalu tampil sebagai `Tonal`.
- `secondaryLabel` + `onSecondary`: pilihan kedua selain batal (mis. "Tanpa enkripsi").
- Isi teks memakai `DialogText(text, centered = true)` bila ada ikon.

#### `ConfirmDialog(title, text, confirmLabel, onConfirm, onDismiss, destructive, icon)`
Konfirmasi ya/tidak. `destructive = true` otomatis memberi ikon peringatan dan tone mawar.

Wajib dikonfirmasi: hapus data, atur ulang, ganti penyedia AI, arsipkan, pulihkan cadangan.

#### `AppBottomSheet(title, onDismissRequest, confirmLabel, onConfirm, confirmEnabled, content)`
Form singkat yang muncul dari bawah (buat/ubah kategori). Tombol simpan sudah ada di bawah sheet.

Jangan memakai `AlertDialog` atau `ModalBottomSheet` mentah.

### 6.8 Uang dan grafik

- `AmountText(money, type = TxType.INCOME/EXPENSE/TRANSFER)`: dengan tanda dan warna. Tanpa `type`: saldo apa adanya (minus asli dipertahankan).
- Saldo negatif di daftar: `AmountText(balance, color = if (balance.minor < 0) money.expense else Color.Unspecified)`.
- Grafik (`BarChart`, `QuarterColumns`, `DonutChart`) diletakkan di dalam `AppCard`/`SectionCard`. Bila tidak ada data, tampilkan `EmptyHint`, bukan grafik kosong.
- `BalanceChart(labels, values)`: batang saldo per bulan dengan garis nol. Nilai negatif turun ke bawah garis. Dipakai untuk proyeksi saldo di Future (`BarChart` tidak menggambar nilai ≤ 0).

### 6.9 Badge

Badge adalah cara utama menampilkan keterangan ringkas. Satu fakta = satu badge.

```kotlin
ListRow(
    title = debt.title,
    subtitleContent = {
        BadgeRow {
            StatusPill(debt.creditor, Modifier.weight(1f, fill = false), tone = Tone.Lavender)
            StatusPill(stringResource(R.string.hutang_badge_due, debt.dueDate.shortLabel()))
        }
    },
)
```

- `BadgeRow(modifier, content)`: deretan badge berjarak `Spacing.xs`, membungkus ke baris berikutnya bila tidak muat.
- `BadgeRow` memakai `FlowRow`: badge yang tidak muat pindah ke baris berikutnya. Jangan memakai `Modifier.weight` di dalam `BadgeRow`. Hanya satu badge yang lebih lebar dari seluruh baris yang terpotong dengan elipsis.
- Tone badge: `Lavender` untuk identitas (wallet, kreditur, jenis), `Mint`/`Rose` untuk uang masuk/keluar, `Peach` untuk peringatan ringan (hutang, diarsipkan), `Neutral` untuk tanggal dan catatan.
- Nominal di badge memakai `formatCompact()` bila lebih dari satu badge nominal berjajar.
- Jangan: `"BCA · Makan siang"`, `"Masuk Rp X · keluar Rp Y"`, `"15 Okt – Rp 50.000"`. Rentang ditulis dengan kata: "Okt sampai Des", "6 sampai 12 digit".

---

## 7. Keadaan kosong: aturan lengkap

Setiap daftar, picker, atau grafik **harus** menangani kosong. Gunakan pola ini:

1. **Judul**: apa yang tidak ada. "Belum ada transaksi", "Tidak ada wallet tujuan".
2. **Pesan**: kenapa kosong dan/atau apa yang akan muncul di sini. "Transfer butuh minimal dua wallet aktif, sedangkan saat ini hanya ada "Tunai"."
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
| Jarak antar elemen di dalam kartu | Sudah diatur `AppCard` (`Spacing.lg`); untuk form panjang `spacing = Spacing.xl` |
| Jarak antar chip / tombol berdampingan | `Spacing.sm` |
| Padding bawah daftar dengan FAB | `Spacing.fabClearance` |
| Padding atas isi layar turunan | `Spacing.sm` |

Urutan isi layar yang umum, dari atas:
1. Header (`ScreenHeader`) atau app bar (`DetailScaffold`).
2. Satu kartu hero (bila ada).
3. Kartu ringkasan/kontrol (`AppCard`, `SectionCard`).
4. `SectionLabel` + daftar (`ListCard`/`transactionGroups`) atau `EmptyHint`.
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
- Huruf kapital hanya di awal kalimat/label: "Tambah wallet", bukan "Tambah Wallet". Pengecualian: nama fitur/produk ("Kode Pemulihan", "Smart Money", "API key").
- Label tombol berupa kata kerja singkat: "Simpan", "Hapus", "Tambah wallet", "Catat transaksi".
- Judul dialog konfirmasi berupa pertanyaan: "Hapus transaksi?".
- Placeholder berisi contoh: "Misalnya: BCA, GoPay, Dompet".
- Tanda minus uang: `−` (U+2212). Jangan memakai titik pemisah (` · `), bullet, tanda pisah panjang (`—`), atau en dash (`–`) di teks UI; pecah jadi badge (§6.9) atau tulis dengan kata ("sampai", koma).
- Jangan menampilkan pesan teknis (stack trace, kode HTTP) kepada pengguna.

---

## 11. Aksesibilitas

- Setiap `ActionIcon` wajib punya `contentDescription` yang jelas. Ikon dekoratif (di dalam lencana, di sebelah teks) memakai `contentDescription = null`.
- Warna tidak boleh jadi satu-satunya pembeda: uang memakai tanda `+`/`−`, status memakai teks di `StatusPill`.
- Target sentuh minimal 48 dp. Komponen standar sudah memenuhi; jangan mengecilkan `ActionIcon`/`PillChip`.
- Pilihan tunggal memakai `role = Role.RadioButton`/`Role.Tab` (sudah di `PillChip`, `SegmentedChoice`, `ListRow(role = ...)`).
- Aksi geser (swipe hapus) harus punya padanan: aksi aksesibilitas (sudah di `SwipeToDeleteRow`) atau tombol di layar detail.

---

## 12. Layar contoh untuk ditiru

| Butuh pola | Lihat |
|------------|-------|
| Tab utama dengan hero, kartu, daftar transaksi | `feature/dashboard/DashboardScreen.kt` |
| Tab utama dengan daftar di `ListCard` | `feature/wallets/WalletScreens.kt` → `WalletsScreen` |
| Menu pengaturan | `feature/settings/SettingsScreens.kt` → `SettingsScreen` |
| Form dengan `BottomActionBar`, picker, empty state di form | `feature/transactions/TransactionScreens.kt` → `TransactionFormScreen` |
| Form sederhana dengan pratinjau | `feature/wallets/WalletScreens.kt` → `WalletFormScreen` |
| `SectionCard` dengan status dan tombol | `feature/settings/SettingsScreens.kt` → `SecurityScreen`, `feature/settings/DataScreens.kt` |
| Daftar kartu dengan aksi per item | `feature/settings/AiScreens.kt` → `CredentialCard` |
| Pilihan radio dalam daftar | `feature/settings/AppearanceScreen.kt` |
| Bottom sheet form | `feature/settings/SettingsScreens.kt` → `CategoryEditorSheet` |
| Alur dialog bertahap | `feature/settings/DataScreens.kt` → `DataScreen` (`BackupStage`) |
| Layar penuh tanpa navigasi | `feature/lock/LockScreen.kt` |

---

## 13. Menambah komponen baru

Lakukan hanya bila tidak ada komponen di §6 yang cocok.

1. Taruh di berkas yang sesuai kelompoknya di `core/ui/components/` (lihat §1).
2. Pakai token (`Spacing`, `BadgeSize`, `MaterialTheme.shapes`, `colorScheme`, `Tone`); jangan angka/warna lepas.
3. Parameter `modifier: Modifier = Modifier` adalah **parameter opsional pertama** (aturan lint `ModifierParameter`).
4. Tulis KDoc satu-dua kalimat: untuk apa dan kapan dipakai.
5. Pastikan tampil benar di mode terang dan gelap (pakai `colorScheme.isLight` bila perlu membedakan).
6. Tambahkan baris komponen baru ke dokumen ini (§1 dan §6) dan ke tabel di `docs/architecture/06-ui-navigasi-state.md` §5.

---

## 14. Daftar periksa sebelum selesai

Centang semua sebelum menyatakan pekerjaan UI selesai:

- [ ] Tidak ada `.dp` lepas untuk jarak di layar fitur; semua dari `Spacing`.
- [ ] Tidak ada `Color(0x...)` atau `Color.Red/Gray/...` di layar fitur.
- [ ] Tidak ada komponen dari kolom "Jangan pakai" di §9.
- [ ] Layar turunan memakai `DetailScaffold`; tab utama memakai `ScreenHeader`.
- [ ] Hanya satu tombol `Primary`/FAB per layar.
- [ ] Setiap daftar/picker/grafik punya keadaan kosong yang menjelaskan dan (bila bisa) memberi aksi.
- [ ] Galat form tampil lewat `ErrorBanner`; penjelasan lewat `InfoNote`.
- [ ] Aksi merusak: tombol `DangerSoft` → `ConfirmDialog(destructive = true)`.
- [ ] Setiap `ActionIcon` punya `contentDescription` bahasa Indonesia.
- [ ] Nominal memakai `AmountText` atau tanda `+ `/`− `.
- [ ] Tidak ada ` · `, `–`, `—`, atau bullet di teks UI; keterangan ringkas memakai `BadgeRow` + `StatusPill`.
- [ ] Flow dikumpulkan dengan `collectAsStateWithLifecycle()`; item `LazyColumn`/`LazyRow` punya `key` yang stabil.
- [ ] Teks bahasa Indonesia, sapaan "kamu", kapital hanya di awal.
- [ ] `.\gradlew.bat :app:assembleDebug` dan `.\gradlew.bat :app:lintDebug` berhasil.
