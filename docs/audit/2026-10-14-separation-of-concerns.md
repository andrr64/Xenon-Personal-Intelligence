# Audit Pemisahan Tanggung Jawab (Separation of Concerns)

> Tanggal: 2026-10-14 · Cakupan: `app/src/main/java/com/andreas/smartmoney/` (± 10.600 baris Kotlin)
> Acuan: `docs/architecture/01-gambaran-besar.md` (§2 aturan dependensi, §4 `UnlockedScope`, §6 Composable), `03` (PIN dan kunci), `05` (AI), `06` (UI), `07` (urutan kerja, `InitializeApp`), dan ADR-005.

## 1. Ringkasan

Pelanggaran terbesar ada di empat tempat:

1. **Aturan bisnis berada di lapisan yang salah.** Validasi nama, syarat arsip wallet, larangan menghapus kategori bawaan, dan validasi kredensial AI ada di `data/` (repository). Perhitungan agregasi (kuartal, periode bawaan, total wallet) ada di ViewModel.
2. **ViewModel bergantung pada seluruh kontainer** (`UnlockedScope`), sehingga bisa menjangkau database Room mentah dan kunci DEK. Kontainer itu sebenarnya hanya boleh dipakai oleh komposisi akar.
3. **Rahasia dan I/O bocor ke UI.** PIN disimpan sebagai `String` di state ViewModel dan dialog. Berkas cadangan dibaca dan ditulis langsung dari Composable.
4. **Arah dependensi terbalik.** `core/time` mengimpor `domain` (`TimeRange`), dan domain memuat teks UI (label enum, alamat penyedia AI).

Setelah perbaikan, pemeriksaan impor mekanis untuk semua aturan lapisan di `01 §2` lolos (lihat §4). Pelanggaran yang tersisa dicatat di §5, termasuk yang butuh keputusan Anda.

## 2. Temuan dan status

Status: **Diperbaiki** = selesai dan diverifikasi sejauh yang bisa di sandbox (lihat §4). **Sebagian** = ada sisa yang dicatat. **Belum** = tidak dikerjakan, alasannya di §5.

| ID | Lapisan / berkas | Temuan | Status |
|----|------------------|--------|--------|
| L1 | `core/time/Periods.kt` → `domain` | `core` bergantung ke `domain` (`TimeRange`). | Diperbaiki: dipindah ke `core/time/TimeRange.kt`. |
| L2 | `domain/model/Models.kt` | Enum domain memuat teks UI (`WalletType.label`, `TxType.label`, `AiProviderId.label`, `CredentialStatus.label`, `ThemeMode.label/hint`). | Diperbaiki: label dipindah ke `core/ui/labels/EnumLabels.kt`, label tema ke `AppearanceScreen.kt`. |
| L3 | `domain/model/Models.kt` | `AiProviderId.defaultBaseUrl` adalah detail jaringan di domain. | Diperbaiki: dipindah ke `ProviderEndpoints` di `data/ai/AiClient.kt`. |
| L4 | `data/ai/AiRepositoryImpl.kt` | Pesan pengguna memakai label penyedia (`provider.label`). | Diperbaiki: pesan dibuat netral ("penyedia aktif"), agar data tidak bergantung ke UI. |
| B1 | `data/repository/Repositories.kt` | Aturan nama, saldo arsip, kategori bawaan, jenis pemindahan, dan total kekayaan ada di repository. | Diperbaiki: `NameRules`, `WalletRules`, `CategoryRules` (domain). Repository hanya I/O dan pemetaan. |
| B2 | `data/ai/AiRepositoryImpl.kt` | Validasi label/key/URL kredensial ada di repository. | Diperbaiki: `AiCredentialRules` (domain). |
| B3 | `feature/dashboard/DashboardScreen.kt` (VM) | Agregasi kuartal, pemilihan periode bawaan, dan `LocalDate.now` di ViewModel. | Diperbaiki: `Stats.periods`. |
| B4 | `feature/transactions/TransactionScreens.kt` (VM) | Hitungan hari berjalan untuk rata-rata harian di ViewModel. | Diperbaiki: `Stats.elapsedDays`. |
| B5 | `WalletScreens.kt` (VM) | Total wallet memakai `Stats.summary(days = 1)` sebagai penjumlah; detail wallet menjumlah sendiri. | Diperbaiki: `Stats.totals`, `Stats.walletTotals`. |
| B6 | `SettingsScreens.kt` (`CategoriesViewModel`) | Aturan "kategori tujuan pemindahan" di ViewModel. | Diperbaiki: `CategoryRules.transferTargets`. |
| B7 | `di/…` + `data/crypto/AppLockController.kt` | Alur onboarding (seed kategori dan wallet pertama) dijalankan oleh pengendali kunci. `07 M2` menugaskannya ke `InitializeApp`. | Diperbaiki: `InitializeApp` (domain), dipanggil lewat `firstRun` dari `AppContainer`. |
| U1 | Semua ViewModel | Menerima `UnlockedScope`, sehingga menjangkau `database` dan `dek`. | Diperbaiki: setiap ViewModel menerima repository atau clock yang dibutuhkan saja. `AppRoot` disesuaikan. |
| U2 | `LockScreen.kt`, `SettingsScreens.kt` | PIN sebagai `String` di `LockUi.input`, `SecurityViewModel`, dan pemanggilan dialog. | **Sebagian**: ViewModel dan UiState sekarang memakai `CharArray` (diisi nol setelah dipakai) dan `pinLength`/`attempt`. Lihat §5 untuk sisa di `TextField`. |
| U3 | `DataScreens.kt` | `ContentResolver` dan `Dispatchers.IO` dipanggil dari Composable. ViewModel memegang `Uri`. | Diperbaiki: `BackupFileStore` (domain, berbasis String) dan `BackupFileIo` (data). Composable hanya meneruskan alamat. |
| U4 | `DataScreens.kt` (`createBackup`) | Kata sandi/kode pemulihan tidak dinolkan saat pembuatan cadangan gagal. | Diperbaiki (`finally`). |
| U5 | `AppContainer` | `prefs` dan `lockController` publik, sehingga implementasi data bisa dijangkau UI. | Diperbaiki: keduanya `private`. |
| U6 | `di/AppContainer.kt` | Observer siklus hidup (kunci otomatis) berada di berkas DI. | Diperbaiki: pindah ke `di/AutoLockObserver.kt`. |
| U7 | `ViewModel` (VM) | Waktu sistem langsung (`System.currentTimeMillis`, `LocalDate.now`) di repository, ViewModel, dan pengendali kunci. | Diperbaiki: `AppClock` disuntik. Sisa di §5. |
| U8 | `MoneyInput`, `TransactionFormViewModel` | Parsing uang dan batas catatan (`200`) ditulis ulang di ViewModel. | Diperbaiki: `MoneyInput.parse`, `TransactionRules.MAX_NOTE_LENGTH`. |
| E1 | `core/result/UserMessageException`, data, domain | Exception lintas lapisan dengan teks UI, bertentangan dengan ADR-005 butir 6 (`AppResult`). | **Diperbaiki (2026-10-15)**: galat membawa `UserMsg` (kunci `MsgKey` + argumen), diterjemahkan di UI. Lihat `docs/strings-migration.md`. |
| E2 | `feature/`, `data/` | Teks UI ditulis langsung di Kotlin (±290 literal), `strings.xml` hanya berisi `app_name` (`01 §11`). | **Diperbaiki (2026-10-15)**: lebih dari 440 resource di `strings.xml`, dan copy dirapikan. Lihat `docs/strings-migration.md`. |
| V1 | Semua layar | Tidak ada pemisahan `XScreen` (stateful) dan `XContent` (stateless), dan tidak ada `@Preview` (`01 §6`, `06 §8`). | **Belum**: lihat §5. |
| V2 | `TransactionScreens.kt`, `WalletScreens.kt`, dll. | ViewModel dan Composable berada dalam satu berkas. | **Belum**: berisiko tanpa kompilasi Compose; nilai rendah. |
| V3 | `navigation/AppRoot.kt` | Gerbang, `NavHost`, dan daftar tab dalam satu berkas (`01 §3` memetakan `MainScaffold.kt` dan `AppNavHost.kt`). | **Belum**: nilai rendah. |
| V4 | `data/backup/Backup.kt` (±500 baris) | DTO, kripto, repository, dan validator dalam satu berkas. | **Belum**: nilai rendah. |
| V5 | `UnlockedScope.dek` | Kunci DEK dapat dibaca dari kontainer. Hanya pengendali kunci yang perlu. | **Belum**: lihat §5. |
| V6 | `AppContainer` (`themeMode`, `setThemeMode`) | Preferensi tema dilayani kontainer, bukan repository preferensi. | **Belum**: nilai rendah. |
| V7 | `TransactionList.kt`, data class UI | Nilai default memanggil `LocalDate.now()` / `Periods.currentYear()` (hanya nilai placeholder). | Diterima; tidak mengubah perilaku. |

## 3. Ringkasan perubahan kode

- **Domain baru** (`domain/usecase/`): `NameRules`, `WalletRules`, `CategoryRules`, `AiCredentialRules`, `InitializeApp`. Ditambah `Stats.periods`, `elapsedDays`, `totals`, `walletTotals`, dan `FlowTotals`/`PeriodSeries`.
- **Domain antarmuka baru**: `BackupFileStore` (`domain/repository/Repositories.kt`), tanpa tipe Android.
- **Core baru**: `core/time/AppClock.kt` (`AppClock`, `SystemAppClock`), `core/time/TimeRange.kt`, `core/ui/labels/EnumLabels.kt`.
- **Data**: repository dan `AiRepositoryImpl` memakai aturan domain; `BackupFileIo` mengimplementasikan `BackupFileStore`; `ProviderEndpoints` baru.
- **Feature**: setiap ViewModel menerima dependensi spesifik. Dialog dan layar PIN memakai `CharArray` di batas ViewModel. Layar data tidak lagi menyentuh `ContentResolver`.
- **Tes baru** (`app/src/test/java/com/andreas/smartmoney/domain/usecase/`): `StatsTest` (8 kasus) dan `RulesTest` (7 kasus), untuk aturan dan agregasi yang dipindah.

## 4. Verifikasi

**Yang berhasil dijalankan di sandbox:**

- Kompilasi `kotlinc` 2.2.10 untuk `core/` (tanpa Compose), `domain/`, `data/ai/AiClient.kt`, dan `core/ui/labels/EnumLabels.kt`: **lolos**.
- Tes JVM untuk `StatsTest` dan `RulesTest`: **15 dari 15 lulus**.
- Pemeriksaan impor mekanis (dependensi lapisan): **lolos**. Tidak ada `domain` yang mengimpor Android/Room/OkHttp/data/feature. `core` (non-UI) tidak mengimpor lapisan atas. `feature` tidak mengimpor `data`, `di`, atau Room. `data` tidak mengimpor `feature`, `navigation`, atau `core/ui`.
- Pemeriksaan sintaks seluruh basis kode: **tidak ada galat sintaks**. Jumlah galat tipe per berkas dibandingkan dengan `HEAD`. Selisihnya hanya pada berkas yang bergantung ke simbol Compose/AndroidX/ViewModel yang tidak tersedia di sandbox (`LockScreen.kt`, `AppRoot.kt`, `TransactionScreens.kt`, `AutoLockObserver.kt`).

**Yang tidak bisa dijalankan di sandbox:**

- `dl.google.com` (tempat AndroidX dan Android SDK) diblokir kebijakan egress (403). Karena itu tidak ada `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lintDebug`, atau tes instrumentasi yang dijalankan di sini. `argon2kt` juga tidak tersedia di Maven Central, sehingga `KeyVault` tidak bisa dikompilasi di sandbox.
- **Perlu dijalankan di mesin Anda:** `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. Perubahan di lapisan Compose dan Room belum pernah dikompilasi oleh kompilator Android.

## 5. Yang belum diperbaiki dan alasannya

_Catatan 2026-10-15: butir 1 dan 2 di bawah sudah dikerjakan. Lihat `docs/strings-migration.md`._

1. **E1 — Model galat.** Kode memakai `UserMessageException` dengan pesan pengguna lintas lapisan, sedangkan ADR-005 butir 6 meminta `AppResult`. Model exception sudah konsisten di seluruh kode, jadi saya **tidak mengubahnya** di pass ini. Migrasi menyentuh hampir setiap repository dan ViewModel, dan tidak bisa diverifikasi tanpa kompilasi Android. **Keputusan Anda:** (a) migrasi ke `AppResult` sebagai pekerjaan tersendiri, atau (b) perbarui ADR-005 agar mencerminkan model exception. Saya sarankan (b) dulu, lalu (a) bila dibutuhkan.
2. **E2 — Teks UI di kode.** Sekitar 290 literal dalam bahasa Indonesia tersebar di `feature/`, sedangkan `01 §11` meminta `strings.xml`. Pemindahan ini mekanis tetapi besar, dan lebih aman dikerjakan bersama build yang bisa dijalankan.
3. **V1 — Pemisahan stateful/stateless.** Tidak ada `XContent` dan tidak ada `@Preview`. Ini pelanggaran terhadap `01 §6` dan `06 §8` dan pekerjaan terbesar yang tersisa (sekitar 20 layar). Tanpa kompilasi Compose, risiko salah ketik signature terlalu tinggi. Saya sarankan dikerjakan layar per layar, dengan build yang bisa dijalankan.
4. **U2 — Sisa PIN di `TextField`.** ViewModel dan UiState sudah bebas dari PIN sebagai `String`. Namun `SecretField` (Compose) tetap menyimpan teks yang diketik di memori UI, dan itu tidak bisa dihindari tanpa keypad. Docs `03 §6` dan `06 §3.2` memang mendesain keypad (`LockEvent.Digit/Delete/Submit`). Mengganti layar kunci dengan keypad adalah perubahan UX dan butuh persetujuan Anda.
5. **V5 — `UnlockedScope.dek`.** Kunci DEK masih publik di kontainer. Pemakainya hanya `AppLockController` (`enablePin`, `changePin`, `disablePin`). Memindahkannya ke pengendali kunci sederhana, tetapi belum dikerjakan agar perubahan tetap terbatas.
6. **U7 — Waktu default.** Nilai default `Periods.currentYear()` di data class UI dan `LocalDate.now` di `TransactionList` (parameter default) belum memakai `AppClock`. Ini placeholder dan tidak memengaruhi logika.
7. **V2–V4, V6.** Lihat tabel §2. Nilainya rendah dan semuanya bisa dikerjakan setelah build tersedia.

## 6. Perubahan perilaku yang perlu diketahui

- Pesan galat pool AI sekarang berbunyi "Pilih model untuk penyedia aktif dulu" dan "Tidak ada key yang aktif untuk penyedia ini" (tanpa nama penyedia), karena data tidak lagi boleh mengambil teks dari UI.
- Jika menulis berkas cadangan gagal, aplikasi sekarang menampilkan "Cadangan gagal disimpan". Sebelumnya aplikasi bisa crash.
- Kata sandi dan kode pemulihan cadangan selalu dinolkan, termasuk saat pembuatan cadangan gagal.
- Layar kunci: pesan galat hilang saat pengguna mengetik ulang (sama seperti sebelumnya). Setelah PIN salah, kolom dikosongkan lewat `attempt`.
