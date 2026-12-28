# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Status proyek

Aplikasi **Xenon** (`com.andreas.xenon`), versi **4.0.0** (`versionCode` 51), skema database Room **versi 14**. Tag `v0.1.0` sampai `v4.0.0` sudah ada (termasuk `v0.1.1`, `v0.1.2`, `v0.2.0`, `v0.3.0`, `v0.4.12`). Xenon diposisikan sebagai sistem **Personal Intelligence** lokal yang mengintegrasikan 3 dimensi: **Keuangan (Finance)**, **Waktu & Tugas (Time-Management & Tasks)**, dan **Kalender (Calendars)**. Dimensi Keuangan adalah mesin fondasi yang saat ini berjalan: wallet, transaksi (dengan jam dan shortcut Pagi/Siang/Malam, pemilih kategori model list dengan pencarian, lampiran berkas, foto galeri, atau foto kamera), kategori, hutang (sekali bayar, cicilan tetap, dan cicilan jadwal variabel per bulan dengan input JSON + Copy Rules AI, tampilan ringkas mode Normal dan rekap per kreditur mode Bulanan, filter, grafik, statistik, dan lunasi bulan ini per kreditur dengan sumber dana campuran dan nominal total yang dibagi rata, serta bayar sebagian per hutang dengan kelebihan cicilan turun ke bulan berikutnya, dan pembatalan per aksi bayar), transaksi berulang per bulan (pengingat tagihan; tagihan menjadi transaksi saat ditekan Bayar atau Terima, dengan tanggal dan jam yang dipilih), Masa depan (proyeksi saldo mulai dari bulan ini tanpa prediksi pengeluaran dari riwayat, rencana pemasukan dan pengeluaran dengan bulan aktif, nonaktif dan pengurangan nominal per bulan untuk hutang, rencana pengeluaran, dan rencana pemasukan, dan pengeluaran rutin), chat asisten (teks, bubble user & AI simetris dengan dukungan Markdown ringan aman dan balasan percakapan opsional `reply`, tipografi editorial Newsreader di balasan & rich text), cadangan terenkripsi format v7 (metadata standar & checksum SHA-384 CNSA 2.0), cek pembaruan dari repositori rilis publik (Pengaturan › Tentang, hanya saat ditekan), dan API key AI dengan failover. Arsitektur asisten (`domain/assistant`) modular untuk menggabungkan konteks multi-dimensi. Tema visual **Soft Lavender-Stone — Editorial Minim Outline** (Light Mode `#F4F3F8`/`#FFFFFF`/`#57516E` lavender-stone dengan 6 pastel editorial `#E2DFEC`/`#D6EFE7`/`#DAE7F6`/`#F4DCE2`/`#F5E2D4`/`#F1E8CE` & Dark Mode `#16151C`/`#201F28`/`#C7C1D9` dengan 6 rona gelap tenang `#2E2C3A`/`#193430`/`#222B3B`/`#3B222A`/`#382B24`/`#353023`, tipografi offline-first `Newsreader` Medium + `Inter`, elevasi datar `0 dp` dengan pemisahan tonal tanpa border kartu/divider keras, input `TextField` tonal tanpa garis tepi, balasan chat asisten editorial langsung di atas kanvas tanpa bubble, tangga radius lembut `8–24 dp`, kontrol & FAB kapsul penuh, lencana ikon bulat, tanpa gradien atau glow AI, Zero-Emoji & ikon solid Pure Flat 2D Monochrome di `XenonIcons`/`XenonNavIcons`).

Mulai dari `docs/architecture/00-baca-ini-dulu.md`; keputusan dicatat di `docs/adr/`. Bila dokumen dan kode berbeda, ikuti kode lalu catat selisihnya. Contoh selisih yang sudah ada: pohon folder di `docs/architecture/01` §3 tidak literal (kode memakai `data/db/Daos.kt`, `Entities.kt`, dan `data/repository/*RepositoryImpl.kt`), dan model galat (ADR-005 menyebut `AppResult`, kode memakai `UserMessageException`).

Yang masih berlaku: nama proyek konsisten (`rootProject.name = "Xenon"`, namespace dan applicationId `com.andreas.xenon`, tema `Theme.Xenon`). Bouncy Castle hanya dipakai di tes. Spike kripto ada di `src/test` dan `src/androidTest` (paket `spike`) dan tidak dirujuk dari kode produksi. Data persisten (nama DB `smartmoney.db`, label kripto, format cadangan `smartmoney-backup`) sengaja dipertahankan untuk kompatibilitas cadangan lama (ADR-016).

Dokumen tambahan: cara versi dan rilis ada di `docs/versioning.md` (empat angka versi yang berbeda, aturan bump, format catatan rilis). Langkah rilis lengkap, dari branch sampai dua repositori rilis, ada di `docs/cara-rilis.md`. Cara debug dan tes di emulator ada di `docs/debug-avd.md`. Alur menambah fitur dan tes otomatis di AVD ada di `docs/feature-workflow.md`. Cek pembaruan (Pengaturan › Tentang) dan dua repositori rilis (privat untuk source, publik `andrr64/Xenon-Personal-Intelligence` untuk APK) ada di `docs/update-check.md`. Jangan pernah membuat repositori rilis publik menjadi privat atau mengarahkan cek pembaruan ke repositori privat.

## Perintah

Gradle wrapper (Gradle 9.3.1, AGP 9.1.1). Di PowerShell/Windows gunakan `.\gradlew.bat`:

- Build debug APK: `.\gradlew.bat :app:assembleDebug`
- Build rilis: `.\gradlew.bat :app:assembleRelease` (butuh `keystore.properties`; tanpa berkas itu APK tidak bertanda tangan)
- Unit test: `.\gradlew.bat :app:testDebugUnitTest`
- Satu kelas test: `.\gradlew.bat :app:testDebugUnitTest --tests "com.andreas.xenon.domain.usecase.StatsTest"`
- Instrumented test (perlu device/emulator): `.\gradlew.bat :app:connectedDebugAndroidTest`
- Lint: `.\gradlew.bat :app:lintDebug`
- Semua tes (unit + instrumented di AVD) dengan PASS/FAIL: `.\scripts\test-avd.ps1` (`-Filter NamaKelas` untuk satu kelas, `-UnitOnly` tanpa perangkat)

## Arsitektur (gambaran besar)

- **Tiga lapis:** UI (`feature/`, `navigation/`, `core/ui/`) → Domain (`domain/`, Kotlin murni, tanpa `android.*` atau `androidx.room`) ← Data (`data/`: Room, SQLCipher, kripto, jaringan, backup). Interface repository ada di `domain/repository/Repositories.kt`, implementasinya di `data/repository/`. Layar tidak boleh mengimpor `data/` atau `androidx.room`.
- **Gerbang kunci:** `MainActivity` → `XenonApp.container` → `di/AppContainer` (hidup selama proses, memegang `AppLockController`). State kunci `AppLockState` (`domain/repository/Repositories.kt`) memilih layar di `navigation/AppRoot.kt`.
- **Dua tingkat objek:** `UnlockedScope` dibuat di `AppContainer.openScope` hanya saat DEK tersedia. Urutan tutup wajib (dokumen `01` §4): `viewModelStore.clear()` dulu, baru `database.close()`. Kunci otomatis lewat `di/AutoLockObserver`.
- **Uang** selalu `Long` dalam rupiah (ADR-004), tidak pernah `Double`.
- **Galat dan teks:** domain dan data melempar `UserMessageException(UserMsg)` yang berisi kunci `MsgKey`, bukan kalimat. Kalimat untuk pengguna ada di `res/values/strings.xml`. Kunci baru harus sinkron di tiga tempat: `core/result/MsgKey.kt`, `core/ui/text/MsgKeyRes.kt`, dan `strings.xml` (`msg_*`).
- **Skema database:** `exportSchema = true`, skema di-commit ke `app/schemas/`. Jangan memakai `fallbackToDestructiveMigration()`.
- **Asisten** (`domain/assistant/`): invarian di `docs/architecture/08` §3 dijaga `AssistantArchitectureTest`. Tool yang menghapus data selalu `STRICT`. Resolver jarak jauh hanya dipanggil bila pengguna mengizinkan (ADR-014).
- **Pecahan file:** satu ViewModel per file (`feature/<fitur>/<Nama>ViewModel.kt`, atau subfolder konteks seperti `detail/`, `form/`, `plan/`, `ai/`, `backup/`, `categories/`, `security/` untuk fitur besar), dan layar tidak menyimpan kelas ViewModel. Rute tiap fitur ada di `navigation/routes/<Fitur>Routes.kt` sebagai extension `NavGraphBuilder`; `navigation/MainScaffold.kt` hanya merangkai rute dan bilah tab. Komponen UI bersama dikelompokkan di `core/ui/components/` (`layout/`, `input/`, `chart/`, `feedback/`, `finance/`, plus `Chat.kt`), dan logika multi-file di `domain/usecase/` dikelompokkan dalam `debt/`, `future/`, `transaction/` (selaras dengan `src/test`). Jaga file di bawah sekitar 400 baris, dan pecah per komponen atau per kelompok bila lebih panjang.
- **Helper bersama:** `stateInUi` (`core/ui/state`) untuk StateFlow di ViewModel; `NavRow` dan komponen `core/ui/components` lain untuk baris navigasi dan kartu. Pakai ulang sebelum menulis komponen baru yang mirip.

## UI dan design system

**Wajib dibaca sebelum mengubah UI:** `docs/design-system.md`. Ringkasannya:

- Pakai komponen dari `core/ui/components/` (`AppButton`, `AppCard`, `SectionCard`, `ListCard`/`ListRow`, `IconBadge`, `AppTextField`, `EmptyHint`, `InfoNote`, `SoftDialog`, `DetailScaffold`, dll.), bukan komponen Material 3 mentah (`Button`, `Card`, `OutlinedTextField`, `AlertDialog`, `TopAppBar`, ...).
- Semua layar di `feature/` dipisahkan menjadi wrapper `*Screen(vm, ...)` dan composable stateless `internal fun *Content(...)` dengan anotasi `@XenonScreenPreview` (`core/ui/preview/XenonPreviews.kt`) untuk pratinjau Light + Dark di Android Studio.
- Jarak/ukuran dari `Spacing`, `Sizes`, `BadgeSize` (`core/ui/theme/Dimens.kt`); warna dari `MaterialTheme.colorScheme`, `LocalMoneyColors`, atau `Tone`. Jangan angka `.dp` atau `Color(...)` lepas di layar.
- Keterangan ringkas memakai `BadgeRow` berisi `StatusPill`. `BadgeRow` membungkus ke baris berikutnya (`FlowRow`), jadi tidak terpotong. Jangan memakai `Modifier.weight` di dalamnya.
- Bagian yang kosong selalu memakai `EmptyHint`/`EmptyState` dengan penjelasan dan aksi, tidak pernah hanya label.
- Satu tombol `Primary` per layar; aksi merusak lewat `ConfirmDialog(destructive = true)`.
- Warna tema sudah final; jangan ubah `Theme.kt` tanpa diminta.

## Konfigurasi build

- Single module `:app`; dependency dikelola lewat version catalog `gradle/libs.versions.toml` (tambahkan library di sana, lalu rujuk sebagai `libs.*`).
- `minSdk 29`, `targetSdk 36`, `compileSdk` 36 (minor API level 1), Java 11.
- `settings.gradle.kts` memakai `FAIL_ON_PROJECT_REPOS`: repository hanya boleh dideklarasikan di settings (google + mavenCentral), bukan di `build.gradle.kts` modul.
- UI memakai Jetpack Compose (Material 3). Kotlin dibawa oleh AGP 9 (bawaan, 2.2.10), jadi hanya plugin `org.jetbrains.kotlin.plugin.compose` yang ditambahkan; versinya di catalog (`kotlin`) harus sama dengan versi Kotlin bawaan AGP. Versi Compose diatur lewat BOM.
- Plugin `kotlinx.serialization` aktif. JSON dipakai di domain (`LlmIntentResolver`) dan di data.
- Tema XML (`Theme.Xenon`) hanya tema window tanpa action bar; styling sebenarnya lewat `MaterialTheme` di Compose. Tidak ada lagi AppCompat/MaterialComponents.
- Penyimpanan memakai Room di atas SQLCipher, dengan KSP (`com.google.devtools.ksp`) untuk Room compiler. KSP diterapkan di `build.gradle.kts` root dengan `apply false`, lalu di modul `:app`. Jangan menerapkan `kotlin-android`: Kotlin sudah bawaan AGP 9.
- Library native SQLCipher harus dimuat manual (`System.loadLibrary("sqlcipher")`) sebelum database dibuka.
- `local.properties` (path SDK lokal) tidak boleh di-commit.
