# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Status proyek

Aplikasi **Smart Money** (`com.andreas.smartmoney`, versi **0.1.1**, `versionCode` 2; skema database Room **versi 1**). Sedang di **M0 (fondasi dan spike)**; rencana lengkap ada di `docs/`. Mulai dari `docs/architecture/00-baca-ini-dulu.md`, dan keputusan dicatat di `docs/adr/`.

Yang sudah ada: nama proyek sudah konsisten (`rootProject.name = "SmartMoney"`, namespace/applicationId `com.andreas.smartmoney`, tema `Theme.SmartMoney`, folder paket `com/andreas/smartmoney`). Plugin KSP dan dependensi Room + SQLCipher + argon2kt sudah ditambahkan dan build debug berhasil. Bouncy Castle hanya dipakai sebagai referensi di tes. Repository git sudah di-init tanpa commit. Kode aplikasinya masih `MainActivity.kt` placeholder; spike kripto ada di folder test (`spike/`) dan belum masuk kode produksi.

## Perintah

Gradle wrapper (Gradle 9.3.1, AGP 9.1.1). Di PowerShell/Windows gunakan `.\gradlew.bat`:

- Build debug APK: `.\gradlew.bat :app:assembleDebug`
- Unit test: `.\gradlew.bat :app:testDebugUnitTest`
- Satu test: `.\gradlew.bat :app:testDebugUnitTest --tests "com.andreas.smartmoney.ExampleUnitTest"`
- Instrumented test (perlu device/emulator): `.\gradlew.bat :app:connectedDebugAndroidTest`
- Lint: `.\gradlew.bat :app:lintDebug`

## UI dan design system

**Wajib dibaca sebelum mengubah UI:** `docs/design-system.md`. Ringkasannya:

- Pakai komponen dari `core/ui/components/` (`AppButton`, `AppCard`, `SectionCard`, `ListCard`/`ListRow`, `IconBadge`, `AppTextField`, `EmptyHint`, `InfoNote`, `SoftDialog`, `DetailScaffold`, dll.), bukan komponen Material 3 mentah (`Button`, `Card`, `OutlinedTextField`, `AlertDialog`, `TopAppBar`, ...).
- Jarak/ukuran dari `Spacing`, `Sizes`, `BadgeSize` (`core/ui/theme/Dimens.kt`); warna dari `MaterialTheme.colorScheme`, `LocalMoneyColors`, atau `Tone`. Jangan angka `.dp` atau `Color(...)` lepas di layar.
- Bagian yang kosong selalu memakai `EmptyHint`/`EmptyState` dengan penjelasan dan aksi, tidak pernah hanya label.
- Satu tombol `Primary` per layar; aksi merusak lewat `ConfirmDialog(destructive = true)`.
- Warna tema sudah final; jangan ubah `Theme.kt` tanpa diminta.

## Konfigurasi build

- Single module `:app`; dependency dikelola lewat version catalog `gradle/libs.versions.toml` (tambahkan library di sana, lalu rujuk sebagai `libs.*`).
- `minSdk 29`, `targetSdk 36`, `compileSdk` 36 (minor API level 1), Java 11.
- `settings.gradle.kts` memakai `FAIL_ON_PROJECT_REPOS`: repository hanya boleh dideklarasikan di settings (google + mavenCentral), bukan di `build.gradle.kts` modul.
- UI memakai Jetpack Compose (Material 3). Kotlin dibawa oleh AGP 9 (bawaan, 2.2.10), jadi hanya plugin `org.jetbrains.kotlin.plugin.compose` yang ditambahkan; versinya di catalog (`kotlin`) harus sama dengan versi Kotlin bawaan AGP. Versi Compose diatur lewat BOM.
- Tema XML (`Theme.SmartMoney`) hanya tema window tanpa action bar; styling sebenarnya lewat `MaterialTheme` di Compose. Tidak ada lagi AppCompat/MaterialComponents.
- Penyimpanan memakai Room di atas SQLCipher, dengan KSP (`com.google.devtools.ksp`) untuk Room compiler. KSP diterapkan di `build.gradle.kts` root dengan `apply false`, lalu di modul `:app`. Jangan menerapkan `kotlin-android`: Kotlin sudah bawaan AGP 9.
- Library native SQLCipher harus dimuat manual (`System.loadLibrary("sqlcipher")`) sebelum database dibuka.
- `local.properties` (path SDK lokal) tidak boleh di-commit.
