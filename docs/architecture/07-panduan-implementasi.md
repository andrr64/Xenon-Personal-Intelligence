# 07 — Panduan Implementasi

> **Intinya:** kerjakan dari dasar ke atas. Jangan membuat layar sebelum database dan kunci terbukti bekerja. Setiap langkah punya "selesai bila…" yang bisa dicek.

## 1. Urutan kerja (milestone)

```
M0 Fondasi & Spike ─► M1 Domain+Data+Kripto ─► M2 Onboarding+Lock ─► M3 Transaksi+Wallet
                                                                         │
 M9 Polesan ◄─ M8 AI Setting ◄─ M7 Backup/Restore ◄─ M6 Setting+About ◄─ M5 Statistik ◄─ M4 Dashboard
```

### M0 — Fondasi dan spike (jangan dilewati)

Tujuan: membuktikan bahwa teknologi yang dipilih benar-benar jalan **sebelum** menulis fitur.

Checklist:
- [x] `git init` (sudah). `.gitignore` memuat `local.properties`, `build/`, `.gradle/`. **Commit awal belum dibuat**: menunggu persetujuan Anda.
- [x] Ganti nama: `rootProject.name = "SmartMoney"`; `namespace` dan `applicationId` = `com.andreas.smartmoney`; direktori paket dipindah; `app_name = "Smart Money"`; tema `Theme.SmartMoney`; `versionName = "1.0.0"`. `CLAUDE.md` sudah diperbarui.
- [x] Tambahkan plugin dan pustaka (KSP 2.3.12, Room 2.8.5, SQLCipher 4.19.1, argon2kt 1.6.0). `assembleDebug` berhasil.
- [x] Spike database: entitas dummy tersimpan di Room + SQLCipher; berkas mentah **tidak** mengandung teks polos; raw key ≈ 116 ms; kunci salah ditolak. *Lolos di emulator Pixel_8_2 (ADR-002).*
- [~] Spike kripto: Argon2id (**argon2kt**, ADR-003), HKDF, AES-GCM, dua faktor, dan jalur penuh PIN → DEK → database lolos di emulator. Argon2id ≈ 0,44 detik. **Belum diuji di perangkat fisik**: `isInsideSecureHardware` (TEE) dan StrongBox.
- [ ] Spike Tink: enkripsi/dekripsi aliran dengan kunci 32 byte dari Argon2id. *Ditunda ke M7 (backup). API `subtle` Tink perlu diverifikasi dulu.*
- [ ] Spike Navigasi: `NavHost` dengan `ViewModelStoreOwner` buatan sendiri. *Ditunda ke M2; tidak dibutuhkan sebelum layar pertama.*
- [ ] `SmartMoneyTheme` (dynamic color + cadangan, tipografi, `MoneyColors`). *Belum dikerjakan.*
- [ ] Tulis hasil spike di dokumen 03 §12 (centang tiap pertanyaan; bila ada yang gagal, buat ADR baru). *Hasil ada di ADR-002 dan ADR-003.*

**Selesai bila:** `.\gradlew.bat :app:assembleDebug` hijau, dan semua pertanyaan di dokumen 03 §12 terjawab tertulis.

### M1 — Domain, Data, dan Kripto

- [ ] `core/`: `Money`, `MoneyFormat`, `MoneyParser`, `AppClock`, `QuarterRange`, `DateRange`, `AppResult`, `AppError`.
- [ ] `domain/model` dan `domain/repository` (interface).
- [ ] `data/db`: entitas, DAO, `AppDatabase`, `DatabaseFactory`, `Seeds`, `IconCatalog` (kunci saja dulu).
- [ ] `data/repository`: implementasi Wallet, Category, Transaction.
- [ ] `data/crypto`: `KeyVault`, `WrappedKey`, `PinPolicy`, `PinThrottle`, `AppLockController`.
- [ ] Tes: seluruh daftar di dokumen 02 §10 dan dokumen 03 §13.

**Selesai bila:** semua unit test lapisan data dan kripto hijau, dan contoh angka Tunai/BCA lolos.

### M2 — Onboarding dan Lock

- [ ] `AppContainer`, `UnlockedScope`, `AppRoot`, splash sistem.
- [ ] Layar Intro, Fitur (pager), Setup, `InitializeApp`.
- [ ] `LockScreen`, kunci otomatis, `FLAG_SECURE`.

**Selesai bila:** instalasi bersih → onboarding → Dashboard kosong; membuka kembali tidak mengulang onboarding; dengan PIN aktif diminta PIN; PIN salah memicu hukuman.

### M3 — Transaksi dan Wallet

- [ ] `SaveTransaction`, form transaksi (tambah, ubah, hapus + Urungkan, transfer).
- [ ] Pemilih kategori + "kategori baru" inline; `IconCatalog` lengkap dan ikon vektor.
- [ ] Layar Wallets dan Wallet Detail (tambah/ubah/arsip wallet).

**Selesai bila:** Total Kekayaan dan saldo benar setelah rangkaian tambah/ubah/hapus/transfer.

### M4 — Dashboard
- [ ] `ObserveDashboard`, pemilih tahun, kartu Q1–Q4, daftar transaksi terbaru, FAB.

**Selesai bila:** angka cocok dengan data uji, termasuk batas kuartal.

### M5 — Statistik (halaman Transactions)
- [ ] Ringkasan, `QuarterBarChart`, `DonutChart`, filter, daftar lengkap.

**Selesai bila:** grafik dan ringkasan sinkron dengan daftar; deskripsi aksesibilitas ada.

### M6 — Setting dan About
- [ ] Setting › Keamanan (PIN: aktif/ubah/matikan, auto-lock).
- [ ] Setting › Kategori (editor, pemilih ikon dan warna, arsip/pindah/hapus).
- [ ] About (Smart Money, 1.0.0, Derza Andreas, lisensi). Baris "Still under development".

**Selesai bila:** siklus PIN lengkap lolos tes; kategori kustom bisa dibuat dan dipakai.

### M7 — Backup dan Restore
- [ ] `BackupCodec`, `RecoveryCode`, `BackupCrypto`, `RestoreApplier`.
- [ ] Wizard Backup (dialog "Enkripsi?"), Restore (pratinjau, konfirmasi), Reset aplikasi, pengingat.

**Selesai bila:** Backup → Reset → Restore menghasilkan data identik (polos dan terenkripsi); kegagalan di tengah tidak merusak data lama.

### M8 — AI di Setting
- [ ] Tabel AI, `UrlRules`, tiga adapter, `ErrorClassifier`, `CredentialPool`, `FailoverExecutor`.
- [ ] Layar Setting › AI: provider aktif, model, daftar key (seret urutan), form key, **tombol Tes per key** dan "Tes semua", riwayat.

**Selesai bila:** Tes berhasil untuk tiap provider dengan key asli, dan semua skenario di dokumen 05 §12 hijau.

### M9 — Polesan dan kandidat rilis
- [ ] Mode gelap, font besar, TalkBack, ikon aplikasi, R8, `debuggable=false`, pengecekan lisensi.
- [ ] Daftar periksa rilis (bagian 6).

## 2. Konfigurasi Gradle

Tambahkan ke `gradle/libs.versions.toml` (repositori hanya `google()` dan `mavenCentral()` di `settings.gradle.kts`, sesuai `CLAUDE.md`). **Versi: gunakan rilis stabil terbaru saat itu; jangan menyalin angka dari dokumen.**

| Alias (saran) | Pustaka |
|---------------|---------|
| `androidx-room-runtime`, `androidx-room-ktx`, `androidx-room-compiler` | `androidx.room` |
| `ksp` (plugin) | Google KSP — 🔎 cocokkan dengan Kotlin bawaan AGP 9 (2.2.10) |
| `androidx-navigation-compose` | Navigation Compose (rute type-safe) |
| `kotlinx-serialization-json` + plugin `kotlin-serialization` | Rute type-safe dan JSON backup |
| `androidx-lifecycle-viewmodel-compose`, `androidx-lifecycle-runtime-compose` | ViewModel dan `collectAsStateWithLifecycle` |
| `androidx-datastore-preferences` | Preferensi |
| `androidx-core-splashscreen` | Splash |
| `kotlinx-coroutines-android`, `kotlinx-coroutines-test` | Coroutine |
| `sqlcipher-android` (`net.zetetic`) + `androidx-sqlite` | Database terenkripsi (🔎 pilih versi dengan dukungan 16 KB page) |
| `tink-android` | AEAD streaming untuk berkas backup (M7). HKDF memakai implementasi sendiri di atas HMAC |
| `argon2kt` (Argon2id, dipilih di M0) | `com.lambdapioneer.argon2kt:argon2kt:1.6.0`, native. Bouncy Castle hanya untuk referensi tes |
| `okhttp`, `okhttp-mockwebserver` (test) | Jaringan AI |
| `androidx-biometric` | Hanya jika biometrik dikerjakan |

Konfigurasi modul `:app` yang perlu ditambah: plugin `ksp` dan `kotlin-serialization`; argumen KSP Room `room.schemaLocation=$projectDir/schemas`; `buildTypes.release { isMinifyEnabled = true }` setelah M9 (dengan aturan keep untuk SQLCipher/Argon2 bila diperlukan).

## 3. Perintah yang dipakai

| Tujuan | Perintah (PowerShell) |
|--------|----------------------|
| Build debug | `.\gradlew.bat :app:assembleDebug` |
| Unit test | `.\gradlew.bat :app:testDebugUnitTest` |
| Satu kelas test | `.\gradlew.bat :app:testDebugUnitTest --tests "com.andreas.smartmoney.core.time.QuarterRangeTest"` |
| Tes di perangkat/emulator | `.\gradlew.bat :app:connectedDebugAndroidTest` |
| Lint | `.\gradlew.bat :app:lintDebug` |

## 4. Piramida pengujian

| Level | Isi | Alat |
|-------|-----|------|
| Unit (cepat, JVM) | `Money`, saldo, kuartal, format, `PinPolicy`, `PinThrottle`, `ErrorClassifier`, `FailoverExecutor`, `BackupCodec`, `SaveTransaction` | JUnit 4, coroutines-test, jam palsu |
| Instrumented | DAO dan query (Room in-memory/terenkripsi), migrasi, Keystore asli, kripto kotak W, `RestoreApplier` | AndroidJUnit4 |
| Jaringan palsu | Adapter AI | `MockWebServer` |
| UI | Alur utama, layar Lock | Compose UI test |
| Manual | TalkBack, font besar, gelap, zona waktu | Daftar periksa M9 |

**Prioritas:** uang, kuartal, dan kripto diuji pertama dan paling teliti.

## 5. Definisi "selesai" untuk setiap tugas

1. Kode mengikuti aturan dependensi (dokumen 01 §2).
2. Unit test untuk logika baru ada dan hijau (wajib untuk uang, waktu, kripto, failover, backup).
3. Tidak ada rahasia di log (cari `Log.` pada kode baru).
4. Teks UI ada di `strings.xml`.
5. `@Preview` untuk Composable stateless baru.
6. `.\gradlew.bat :app:testDebugUnitTest` dan `:app:lintDebug` bersih.
7. Dokumen terkait diperbarui bila perilaku berubah.

## 6. Daftar periksa rilis 1.0.0

- [ ] `applicationId = com.andreas.smartmoney`, `versionName = 1.0.0`.
- [ ] `allowBackup=false`, `dataExtractionRules`, `usesCleartextTraffic=false`, hanya izin `INTERNET`.
- [ ] R8 aktif, `debuggable=false`; build rilis dites penuh (R8 bisa merusak refleksi/serialisasi).
- [ ] Tidak ada log yang memuat nominal, catatan, PIN, kunci, atau API key (cari manual).
- [ ] Semua tes hijau; migrasi diuji; `app/schemas/` di-commit.
- [ ] Backup → Reset → Restore dicoba di perangkat nyata (polos dan terenkripsi).
- [ ] Tes API untuk keempat provider dengan key asli.
- [ ] Atribusi lisensi (SQLCipher dll.) tampil di About.
- [ ] TalkBack, font 200%, mode gelap, zona waktu non-WIB.
- [ ] Ikon aplikasi dan splash final.

## 7. Jebakan umum (baca sebelum mulai)

| Jebakan | Cara menghindari |
|---------|------------------|
| Memakai `Double` untuk uang | Selalu `Money(Long)` |
| `SUM` mengembalikan `NULL` pada tabel kosong | `ELSE 0` / `COALESCE` |
| Kuartal salah di zona waktu berbeda | Hitung batas di Kotlin dengan `ZoneId`, bukan `strftime` |
| ViewModel masih mengumpulkan `Flow` setelah DB ditutup | `UnlockedScope.close()` mem-`clear()` ViewModelStore **sebelum** `database.close()` |
| PIN tersimpan di `String`/`StateFlow` | `CharArray` di ViewModel, isi nol setelah dipakai |
| Mengubah nama kunci ikon | Kunci `IconCatalog` hanya boleh ditambah |
| Menambah `CHECK` manual di tabel Room | Jangan; jaga aturan di Kotlin dan uji |
| `fallbackToDestructiveMigration()` | Dilarang |
| Menganggap offline = key rusak | `NETWORK` tidak mengubah status key |
| Tes AI yang memicu failover | Tes memanggil adapter langsung, bukan `FailoverExecutor` |
| Pustaka SQLCipher tanpa dukungan 16 KB page | Pilih versi yang mendukung; cek di M0 |
| R8 merusak serialisasi/refleksi | Uji build rilis di M9; tambahkan aturan keep seperlunya |
| Mengira Auto Backup menyelamatkan data | Dimatikan; satu-satunya jalan adalah Backup buatan sendiri |

## 8. Cara menambah hal baru nanti

| Ingin menambah | Langkah |
|----------------|---------|
| Provider AI baru | Buat kelas implementasi `AiProvider`; daftarkan di `ProviderId` dan registry; tambahkan kasus di `ErrorClassifier`; tes `MockWebServer` |
| Kolom/tabel baru | Naikkan versi Room, tulis `Migration` + tes, perbarui `BackupCodec` (naikkan `version` berkas bila perlu), perbarui dokumen 02 |
| Ikon kategori baru | Tambah vektor `ic_cat_*.xml` dan kunci baru di `IconCatalog` (jangan ubah yang lama) |
| Fitur AI untuk pengguna | Tulis use case yang memakai `FailoverExecutor`; **keluaran model selalu berupa draf yang dikonfirmasi pengguna**; buat ADR baru |
| Mata uang lain | Keputusan besar (kurs, `Money` berpasangan mata uang); buat ADR baru sebelum menyentuh kode |
