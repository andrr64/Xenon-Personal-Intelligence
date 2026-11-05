# Xenon — Personal Intelligence

Sistem Personal Intelligence lokal untuk Android yang mengintegrasikan 3 pilar kedaulatan data pribadi: **Keuangan (Finance)**, **Manajemen Waktu & Tugas (Time-Management & Tasks)**, dan **Kalender (Calendars)**. Semua data disimpan secara zero-knowledge di ponsel dalam database terenkripsi, tanpa backend atau pelacak pihak ketiga.

Paket: `com.andreas.xenon` · Versi: **2.0.4** (lihat [Releases](https://github.com/andrr64/Xenon-Personal-Intelligence/releases)).

## Tiga Dimensi Personal Intelligence

1. **Keuangan (Finance)**:
   - **Dompet dan transaksi**: pemasukan, pengeluaran, dan transfer antar dompet. Transaksi punya jam, lampiran berkas, foto dari galeri atau kamera, dan catatan yang bisa diisi dengan suara.
   - **Kategori**: bawaan dan kustom, dengan ikon dari katalog bawaan aplikasi.
   - **Hutang**: hutang sekali bayar dan cicilan, dengan filter, grafik, dan statistik. Pembayaran bisa penuh atau sebagian. "Lunasi bulan ini" bisa membagi nominal total secara merata ke beberapa hutang, dan sumber dana bisa campuran per hutang.
   - **Transaksi berulang**: pengingat tagihan rutin. Tagihan menjadi transaksi saat ditekan Bayar.
   - **Masa depan**: proyeksi saldo mulai dari bulan ini, rencana pemasukan dan pengeluaran, dan pengeluaran rutin.

2. **Waktu & Tugas (Time-Management & Tasks)**:
   - Pelacakan tugas dan prioritas mandiri yang sepenuhnya tersimpan lokal tanpa ketergantungan cloud.
   - Manajemen fokus dan alokasi waktu untuk produktivitas pribadi.

3. **Kalender (Calendars)**:
   - Manajemen agenda dan komitmen terjadwal yang terhubung dengan konteks hidup pengguna.
   - Penjadwalan berulang dan integrasi batas waktu tugas serta tagihan rutin.

## Kecerdasan & Keamanan

- **Asisten AI** (opsional): chat dengan teks atau suara untuk berinteraksi dengan multi-dimensi context (BYOK: Gemini, OpenAI, Claude, OpenRouter).
- **Cadangan terenkripsi**: ekspor dan pulihkan data dengan kata sandi atau Kode Pemulihan.
- **PIN dan kunci otomatis**: database hanya terbuka saat aplikasi dipakai.

## Privasi

- Data disimpan di perangkat dalam database SQLCipher (AES-256). Kunci dibungkus dengan PIN dan Android Keystore.
- Data keluar dari perangkat hanya bila kamu membuat cadangan ke berkas, atau memakai fitur AI.
- Fitur AI memakai API key milikmu sendiri (Gemini, OpenAI, Claude, atau OpenRouter). Key disimpan di dalam database terenkripsi dan tidak ikut cadangan kecuali kamu memilihnya.

## Persyaratan

- Android 10 (minSdk 29) atau lebih baru. Target SDK 36.
- Untuk membangun: JDK 11 dan Android SDK. Gradle wrapper sudah disertakan (Gradle 9.3.1, AGP 9.1.1).

## Membangun

Di PowerShell (Windows):

```powershell
.\gradlew.bat :app:assembleDebug
```

Build rilis butuh berkas `keystore.properties` (tidak di-commit). Tanpa berkas itu, APK rilis tidak ditandatangani.

```powershell
.\gradlew.bat :app:assembleRelease
```

Tes:

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\scripts\test-avd.ps1
```

`test-avd.ps1` menjalankan unit test dan instrumented test di emulator, lalu menampilkan PASS atau FAIL untuk tiap tes. Parameter `-UnitOnly` hanya menjalankan unit test.

## Struktur

Tiga lapis dalam satu modul `:app`:

- **UI** (`feature/`, `navigation/`, `core/ui/`): Jetpack Compose dengan Material 3.
- **Domain** (`domain/`): Kotlin murni, tanpa Android atau Room.
- **Data** (`data/`): Room di atas SQLCipher, kripto, jaringan, dan cadangan.

Uang selalu disimpan sebagai `Long` dalam rupiah utuh.

## Dokumentasi

- [docs/architecture/00-baca-ini-dulu.md](docs/architecture/00-baca-ini-dulu.md): pintu masuk ke seluruh arsitektur.
- [docs/adr/](docs/adr/): catatan keputusan arsitektur.
- [docs/versioning.md](docs/versioning.md): cara versi dan rilis.
- [docs/debug-avd.md](docs/debug-avd.md): menjalankan aplikasi dan tes di emulator.
- [docs/feature-workflow.md](docs/feature-workflow.md): alur menambah fitur.
- [docs/design-system.md](docs/design-system.md): komponen dan aturan UI.

Dokumentasi berbahasa Indonesia.
