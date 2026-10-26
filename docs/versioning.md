# Versioning dan Rilis

> Dokumen ini adalah cara kerja versi dan rilis Smart Money. Sumber kebenaran ada di `app/build.gradle.kts` (`versionCode`, `versionName`) dan di git tag. Jangan menebak nilai dari ingatan; baca file itu. Rilis juga dipublikasikan ke repositori publik `andrr64/smart-money-releases` untuk cek pembaruan di aplikasi, lihat [update-check.md](update-check.md). Langkah rilis lengkap, dari branch sampai verifikasi endpoint publik, ada di [cara-rilis.md](cara-rilis.md).

## 1. Empat angka yang berbeda

| Angka | Lokasi | Nilai saat ini | Fungsi |
|-------|--------|----------------|--------|
| `versionName` | `app/build.gradle.kts` | 1.6.0 | Versi yang dilihat pengguna |
| `versionCode` | `app/build.gradle.kts` | 28 | Angka pembaruan Android. Harus naik setiap rilis |
| `DB_SCHEMA_VERSION` | `data/db/AppDatabase.kt` | 11 | Versi skema Room. Naik saat tabel atau kolom berubah |
| `BACKUP_JSON_VERSION` | `data/backup/Backup.kt` | 6 | Versi format berkas cadangan. Naik saat isi berkas berubah |

Keempatnya **tidak terkait** dan naik sendiri-sendiri. `DB_SCHEMA_VERSION` dan `BACKUP_JSON_VERSION` kebetulan sama-sama 6, tetapi jangan menaikkannya bersamaan karena alasan itu. Menaikkan `versionName` tidak otomatis menaikkan skema atau format cadangan.

## 2. Aturan bump

- **`versionName` (MAJOR.MINOR.PATCH):**
  - **MAJOR** naik hanya bila versi lama tidak bisa membuka data atau cadangan dari versi baru, atau redesign besar yang mengubah cara pakai. Sebut alasannya di catatan rilis. `1.0.0` adalah rilis stabil pertama.
  - **MINOR** naik untuk fitur baru yang tidak memutus data atau cadangan.
  - **PATCH** naik untuk perbaikan bug, penyempurnaan tampilan, dan perubahan kecil lainnya.
  - Kalau ragu, pilih PATCH.
  - Skema database dan format cadangan punya angka sendiri. Naikkan hanya bila keduanya berubah, dan jangan dianggap otomatis mengubah `versionName`.
- **Setiap rilis wajib menaikkan `versionCode`** (+1) dan `versionName` sesuai aturan di atas. Rilis tanpa perubahan `versionCode` tidak boleh dibuat.
- **`versionCode`:** naik setiap rilis dan harus lebih besar dari rilis sebelumnya. Android menolak pembaruan dengan `versionCode` yang lebih kecil.
- **Tag:** `vX.Y.Z` ditempel pada commit bump versi. Tag yang sudah ada: `v0.1.0`, `v0.1.1`, `v0.1.2`, `v0.2.0`, `v0.2.1`, `v0.3.0`, `v0.4.0` sampai `v0.4.11`. Jangan memakai ulang tag yang sudah dipush.
- **Pesan commit:** `Naikkan versi ke X.Y.Z (versionCode N)`.

## 3. Langkah rilis

1. **Branch.** `master` adalah branch default, jadi jangan commit rilis langsung ke sana. Buat `release/X.Y.Z` dari `master`.
2. **Ubah versi.** Ubah `versionCode` dan `versionName` di `app/build.gradle.kts`. Perbarui baris "Status proyek" di `CLAUDE.md`.
3. **Tes.** Jalankan `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest`. Untuk instrumented test, lihat [debug-avd.md](debug-avd.md).
4. **Commit dan tag.** `git commit`, lalu `git tag vX.Y.Z`.
5. **APK rilis.** Jalankan `.\gradlew.bat :app:assembleRelease`. Hasilnya `app/build/outputs/apk/release/app-release.apk`. Perintah ini butuh `keystore.properties`, yang tidak di-commit.
6. **Cek sertifikat.** Bandingkan sertifikat APK baru dengan APK rilis sebelumnya:
   ```bash
   "<SDK>/build-tools/<versi>/apksigner.bat" verify --print-certs app/build/outputs/apk/release/app-release.apk
   ```
   `apksigner` ada di `<SDK>\build-tools\<versi>\`, tidak di PATH. Di mesin ini versinya 37.0.0.
   Bandingkan `SHA-256 digest`-nya. Sertifikat rilis saat ini adalah `CN=Smart Money Release, O=andrr64, C=ID` dengan SHA-256 `b6ff2f7a056363c945020810ceaf09276fa8e571eb94e03bcb95ca806c4f08bd`. Kalau sertifikat berubah, pengguna tidak bisa menimpa tanpa uninstall. Tulis itu di catatan rilis.
7. **Push.** `git push -u origin release/X.Y.Z`, lalu `git push origin vX.Y.Z`.
8. **GitHub release di dua repositori.** APK diberi nama `smart-money-X.Y.Z.apk`. Rilis dibuat di repositori privat, dan juga di repositori publik `andrr64/smart-money-releases`. Aplikasi hanya membaca repositori publik untuk cek pembaruan, jadi langkah kedua wajib. Detailnya di [update-check.md](update-check.md), bagian 4.
   - Repositori privat (rilis biasa, bukan pra-rilis):
     ```bash
     gh release create vX.Y.Z smart-money-X.Y.Z.apk --target release/X.Y.Z --title "Smart Money X.Y.Z" --notes-file catatan.md
     ```
   - Repositori publik (jangan pakai `--target`, karena branch release ada di repositori privat):
     ```bash
     gh release create vX.Y.Z smart-money-X.Y.Z.apk --repo andrr64/smart-money-releases --title "Smart Money X.Y.Z" --notes-file catatan.md
     ```
   - Verifikasi tanpa login: `curl -s https://api.github.com/repos/andrr64/smart-money-releases/releases/latest` harus berstatus 200 dengan tag baru.

## 4. Format catatan rilis

Ikuti rilis 0.4.5 dan 0.4.6:

1. Baris pembuka: `Rilis uji (versionCode N, skema database versi M)`, lalu instruksi unduh APK.
2. **Catatan instalasi:** apakah sertifikat sama dengan rilis sebelumnya, apakah pembaruan bisa langsung menimpa, dan apakah cadangan dari versi ini bisa dipulihkan di versi sebelumnya. Cadangan format baru tidak bisa dipulihkan di versi yang hanya membaca format lama.
3. **Perubahan:** daftar dalam bahasa Indonesia. Sebutkan perubahan skema database dan format cadangan bila ada.

## 5. Riwayat yang perlu diketahui

- Rilis 0.4.1 sampai 0.4.5 semua pre-release (dilihat dari `gh release list`).
- Keystore berganti antara 0.4.3 dan 0.4.4. Rilis 0.4.5 menyebut bahwa ia tidak bisa menimpa 0.4.3 atau yang lebih lama. Rilis 0.4.4 dan seterusnya memakai keystore yang sama.
- Rilis 0.4.10 (versionCode 17) adalah rilis pertama dengan skema database v6 dan format cadangan v6. Versi 0.4.9 dan yang lebih lama tidak bisa membuka database atau memulihkan cadangan dari 0.4.10. Pre-release ini sudah dipasang di emulator (`emulator-5554`) dan bisa dibuka tanpa crash untuk pengecekan awal. Migrasi database dari data 0.4.9 belum diuji, karena emulator tidak punya data lama.
- Tag `v0.3.0` ada. Versi ini sempat keliru ditulis di `CLAUDE.md` sebagai "tidak punya tag".

## 6. Kompatibilitas database dan cadangan (keputusan pemilik)

Disetujui pemilik pada 2026-10-24. Pendekatan ini dipakai untuk semua rilis berikutnya.

- **Database hanya maju, tidak mundur.** Migrasi naik (misalnya v7 ke v8) berjalan otomatis. Room tidak bisa menurunkan skema, dan aplikasi tidak memakai `fallbackToDestructiveMigration`. Karena itu versi lama tidak bisa membuka database yang sudah naik ke versi baru, misalnya 1.0.0 tidak bisa membuka database v8. Ini diterima sebagai batasan.
- **Mundur lewat cadangan.** Kalau perlu kembali ke versi lama: buat cadangan di versi baru, pasang versi lama setelah menghapus aplikasi, lalu pulihkan cadangan. Data yang dibuat setelah cadangan terakhir tidak ikut.
- **Cadangan hanya didukung untuk versi 1.0.0 dan seterusnya.** Format cadangan saat ini v6. Berkas v6 bisa dipulihkan di 1.0.0 dan versi yang lebih baru. Impian dan batas pengeluaran ada di berkas v6 sebagai bidang opsional, dan versi yang tidak mengenalnya mengabaikannya.
- **Kolom atau tabel baru tidak menaikkan format cadangan** bila bisa ditulis sebagai bidang opsional. Format naik hanya bila versi lama tidak bisa membaca berkas baru, dan kenaikan seperti itu termasuk aturan MAJOR di bagian 2.
