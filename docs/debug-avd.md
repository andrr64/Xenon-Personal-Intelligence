# Debug dan Tes di AVD (Emulator Android)

> Dokumen ini menjelaskan cara menjalankan aplikasi dan tes di emulator (AVD) di mesin ini. Dokumen ini berlaku untuk Windows dengan PowerShell atau Git Bash.

## 1. Lingkungan di mesin ini

| Item | Nilai |
|------|-------|
| SDK | `C:\Users\Andreas\AppData\Local\Android\Sdk` (`sdk.dir` di `local.properties`, tidak di-commit) |
| `adb` | `C:\Users\Andreas\AppData\Local\Android\Sdk\platform-tools\adb.exe` (**tidak ada di PATH**) |
| Emulator | `C:\Users\Andreas\AppData\Local\Android\Sdk\emulator\emulator.exe` |
| AVD | `Pixel_8` dan `Pixel_8_2`. Di Android Studio, `Pixel_8_2` tampil sebagai **"Pixel 8 (2)"** |

Daftar AVD yang tersedia:

```bash
"C:/Users/Andreas/AppData/Local/Android/Sdk/emulator/emulator.exe" -list-avds
```

Dalam perintah di bawah, `<SDK>` berarti path SDK di atas dan `<ADB>` berarti `<SDK>\platform-tools\adb.exe`.

## 2. Alur standar

### a. Nyalakan AVD

AVD bisa dinyalakan dari Android Studio (Device Manager) atau dari terminal:

```bash
"<SDK>/emulator/emulator.exe" -avd Pixel_8_2 -no-snapshot-save
```

Jalankan di background. Flag `-no-snapshot-save` membuat tiap boot bersih, karena snapshot lama bisa menyimpan data aplikasi dari sesi sebelumnya.

### b. Tunggu sampai boot selesai

Emulator sering tampil sebagai `offline` sebentar sebelum siap. Tunggu sampai ini mengembalikan `1`:

```bash
"<ADB>" -s emulator-5554 shell getprop sys.boot_completed
```

### c. Cek perangkat

```bash
"<ADB>" devices -l
```

Jika daftarnya kosong padahal emulator sudah jalan, mulai ulang server adb:

```bash
"<ADB>" kill-server
"<ADB>" start-server
```

### d. Tes instrumented

```bash
.\gradlew.bat :app:connectedDebugAndroidTest
```

Gradle memasang APK aplikasi dan APK tes, lalu menjalankan semua tes di `app/src/androidTest`. Gunakan hanya satu perangkat yang terhubung. Jika ada lebih dari satu, matikan emulator lain atau cabut perangkat fisik sebelum menjalankan perintah ini.

Hasilnya:
- **Ringkasan:** keluaran Gradle, dengan `BUILD SUCCESSFUL` atau `BUILD FAILED`.
- **XML per kelas:** `app/build/outputs/androidTest-results/connected/debug/`.
- **Logcat per tes:** folder dengan nama perangkat di dalam folder yang sama, berisi berkas `logcat-<kelas>-<tes>.txt`.

### e. Pasang aplikasi saja, lalu buka

```bash
.\gradlew.bat :app:installDebug
"<ADB>" shell am start -n com.andreas.smartmoney/.MainActivity
```

### f. Baca log aplikasi

Ambil PID aplikasi, lalu filter logcat ke PID itu:

```bash
"<ADB>" shell pidof -s com.andreas.smartmoney
"<ADB>" logcat --pid=<PID>
```

Konvensi log di `docs/architecture/01` §11: hanya `Log.d` di build debug, lewat pembungkus `AppLog`, dan tidak pernah mencatat nominal, catatan, PIN, atau kunci. Jangan menyalin isi log yang memuat hal-hal itu ke chat.

### g. Reset data aplikasi di emulator

Hapus data aplikasi supaya aplikasi kembali ke onboarding:

```bash
"<ADB>" shell pm clear com.andreas.smartmoney
```

Untuk menghapus aplikasinya sepenuhnya:

```bash
"<ADB>" uninstall com.andreas.smartmoney
```

Kedua perintah ini menghapus data aplikasi, termasuk database terenkripsi. Data itu tidak bisa dipulihkan kecuali dari cadangan.

## 3. Hal yang perlu diingat

- **Build debug dan rilis memakai `applicationId` yang sama** (`com.andreas.smartmoney`, tanpa suffix), tetapi ditandatangani kunci berbeda. Memasang debug di atas rilis (atau sebaliknya) gagal dengan `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Uninstall dulu, lalu pasang ulang.
- **Keystore di emulator tidak sama dengan HP.** Tes di `spike` (misalnya `DeviceSpikeTest.keystore_strongBoxTersediaAtauTidak`) berjalan di emulator, jadi hasilnya tidak mewakili HP fisik, terutama soal StrongBox.
- **Tes spike ikut jalan** di `connectedDebugAndroidTest`. Itu normal, dan tidak perlu dihapus untuk menjalankan tes lain.
- **Kalau `connectedDebugAndroidTest` gagal dengan pesan "no devices"**, periksa lagi `adb devices -l`. Pastikan emulator sudah selesai boot.

## 4. Perangkat fisik (alternatif)

Pixel 8 fisik bisa dipakai dengan USB debugging atau Wireless debugging. Alur di atas sama, hanya ID perangkatnya berbeda. Jalankan `adb devices -l` untuk melihat ID-nya.
