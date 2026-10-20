# Alur Menambah Fitur dan Tes Otomatis di AVD

> Dokumen ini adalah urutan kerja untuk setiap fitur baru: dari aturan di domain sampai tes yang berjalan otomatis di emulator. Cara manual menyalakan AVD dan membaca logcat ada di [debug-avd.md](debug-avd.md). Cara rilis ada di [versioning.md](versioning.md).

## 1. Ringkasan

Sebuah fitur dianggap siap bila tiga hal lulus:

1. **Unit test** di `app/src/test` untuk aturan domain dan ViewModel.
2. **Instrumented test** di `app/src/androidTest` untuk perilaku yang bergantung pada Room (transaksi, rollback, kaskade).
3. **`scripts/test-avd.ps1`** lulus. Skrip ini menyalakan AVD, menjalankan kedua jenis tes di perangkat, lalu menulis `PASS` atau `FAIL`.

Layar (Compose) belum diuji otomatis. Setelah tes lulus, cek tampilannya di emulator secara manual.

## 2. Urutan kerja

Kerjakan dari dalam ke luar. Setiap langkah punya tes sendiri, jadi kesalahan cepat ketahuan.

### a. Aturan di domain

- Tulis fungsi murni di `domain/usecase/` (misalnya `DebtRules`). Jangan impor `android.*` atau `androidx.room`.
- Tambahkan tes di `app/src/test/.../domain/usecase/`. Beri nama tes dengan kalimat dalam bahasa Indonesia yang menjelaskan perilaku, seperti di `DebtRulesTest`.

### b. Repository

- Tambahkan method di interface (`domain/repository/Repositories.kt`), lalu implementasinya di `data/repository/`.
- Operasi yang harus berhasil semua atau tidak sama sekali dibungkus `db.withTransaction { }`. Bagian yang dipakai ulang dipisah ke helper privat di dalam transaksi, seperti `payOne` di `DebtRepositoryImpl`.
- Tambahkan instrumented test di `app/src/androidTest/` dengan Room in-memory, seperti `DebtPayMonthTest`. Uji dua hal: jalur sukses, dan jalur gagal yang memastikan tidak ada yang tersimpan.
- Tambahkan method baru juga ke **semua fake** di tes unit. Kompilasi akan gagal bila ada yang terlewat.

### c. Skema database (bila ada tabel atau kolom baru)

- Naikkan `DB_SCHEMA_VERSION` di `data/db/AppDatabase.kt`, tambahkan migrasi, lalu commit skema di `app/schemas/`.
- Jangan pakai `fallbackToDestructiveMigration()`.
- Aturan versi ada di [versioning.md](versioning.md) bagian 1.

### d. ViewModel

- Tes ViewModel memakai fake repository. Bila `ui` memakai `SharingStarted.WhileSubscribed`, tes harus berlangganan dulu, misalnya lewat helper `subscribe` di `HutangPayMonthTest`. Tanpa itu, `ui.value` tetap nilai awal.
- Jalankan `runCurrent()` setelah berlangganan, supaya nilai sudah terisi sebelum tes lanjut.

### e. UI

- Pakai komponen dari `core/ui/components/` dan jarak dari `Spacing`, sesuai [design-system.md](design-system.md).
- Setiap teks ke `res/values/strings.xml`. Kunci `MsgKey` baru harus sinkron di tiga tempat (lihat `CLAUDE.md`).
- Hapus string yang tidak terpakai. Lint akan menandainya.

### f. Jalankan tes di AVD

Lihat bagian 3.

## 3. Menjalankan tes di AVD

Dari root repo, di PowerShell:

```powershell
.\scripts\test-avd.ps1
```

Yang dilakukan skrip, berurutan:

1. Membaca lokasi SDK dari `local.properties`.
2. Mengecek `adb devices`. Bila belum ada emulator, skrip menyalakan AVD `Pixel_8_2` dengan `-no-snapshot-save`, supaya setiap tes mulai dari kondisi bersih.
3. Menunggu `sys.boot_completed` sampai `1`. Batas waktunya 300 detik, bisa diubah dengan `-BootTimeoutSec`.
4. Menjalankan `:app:testDebugUnitTest`, lalu `:app:connectedDebugAndroidTest`.
5. Membaca XML hasil tes dan menulis ringkasan. Hasilnya `PASS` bila tidak ada kegagalan dan jumlah tes lebih dari nol. Selain itu `FAIL`, dengan kode keluar 1.

Opsi lain:

| Perintah | Fungsi |
|----------|--------|
| `.\scripts\test-avd.ps1 -Filter DebtPayMonthTest` | Hanya kelas itu. Nama kelas harus di paket `com.andreas.smartmoney`. |
| `.\scripts\test-avd.ps1 -UnitOnly` | Hanya unit test. Tidak butuh perangkat. |
| `.\scripts\test-avd.ps1 -Avd Pixel_8` | Memakai AVD lain bila belum berjalan. |

Untuk pengecekan cepat saat menulis kode, pakai `-Filter` dengan kelas yang sedang dikerjakan. Sebelum menganggap fitur selesai, jalankan tanpa `-Filter` supaya seluruh suite ikut diuji.

## 4. Membaca hasil

- **Ringkasan** muncul di akhir output skrip: jumlah tes, gagal, dan galat untuk unit dan instrumented.
- **XML unit:** `app/build/test-results/testDebugUnitTest/`.
- **XML instrumented:** `app/build/outputs/androidTest-results/connected/debug/`. Logcat per tes ada di folder dengan nama perangkat di dalam folder yang sama.
- Tes yang sudah pernah lulus dan tidak berubah bisa terlihat `UP-TO-DATE` di Gradle. Itu normal. Hasil XML tetap dari run terakhir yang benar-benar menjalankan tes.

## 5. Hal yang perlu diingat

- **Hanya satu perangkat.** Skrip berhenti bila `adb devices` menampilkan lebih dari satu perangkat. Matikan emulator lain atau cabut perangkat fisik.
- **Tes spike ikut jalan** di `connectedDebugAndroidTest`. Itu normal. Keystore di emulator tidak mewakili HP fisik, terutama soal StrongBox (lihat [debug-avd.md](debug-avd.md) bagian 3).
- **Build debug dan rilis memakai `applicationId` yang sama.** Bila pemasangan gagal dengan `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, uninstall dulu.
- **Skrip tidak commit apa pun** dan tidak mengubah data aplikasi. Data di emulator dibersihkan oleh `-no-snapshot-save`, tidak oleh skrip.

## 6. Yang belum otomatis

- Tampilan layar Compose (posisi, teks yang terpotong, bottom sheet). Perlu dicek manual di emulator, atau dengan Compose test di `androidTest` bila layarnya penting.
- Alur yang bergantung pada izin atau sistem di luar aplikasi.
