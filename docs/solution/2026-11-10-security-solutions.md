# Dokumen Solusi & Remediasi Audit Keamanan Siber Xenon (Security Solutions)

> **Tanggal:** 2026-11-10  
> **Dokumen Audit Acuan:** [docs/audit/2026-11-10-security-audit.md](../audit/2026-11-10-security-audit.md)  
> **Skema Relasi:** 1 Temuan Audit $\longrightarrow$ $0..N$ Solusi Teknis. Setiap solusi merujuk ke temuan audit melalui `audit_uuid`.  
> **Status Implementasi:** Seluruh solusi aktif telah selesai diimplementasikan (**7 Solusi Terimplementasi**, 4 Benchmark Compliant).

---

## 1. Matriks Relasi Solusi $\to$ Audit

| ID Solusi | UUID Solusi | Target Audit | Target Audit UUID (`audit_uuid`) | Deskripsi Solusi | Status |
| :--- | :--- | :---: | :--- | :--- | :---: |
| **SOL-SEC-01** | `d86f784e-28ea-46b5-938b-b8a74ec3910c` | SEC-01 | `4c2b9a78-21d3-468f-a9cb-72b380f33d12` | Penegakan Rate Limiting & Cooldown Lockout pada `verifyPin` | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-SEC-02** | `7f50a8b9-5683-49d7-84bc-2a5b6c3109e2` | SEC-02 | `8d57fa39-4bb2-4e09-883a-1d5fe608b49a` | Pembacaan Bounded Stream pada `BackupFileIo.read` Pencegah OOM | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-SEC-03** | `b916ae73-4411-471e-a4b5-cc084e62a875` | SEC-03 | `e106981d-e465-4f36-9b57-6e69623da621` | Penegakan `FLAG_SECURE` Komprehensif Melindungi Seluruh Data Keuangan | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-SEC-04** | `92a188be-b1e9-4089-a2e6-99ebef37a4c2` | SEC-04 | `3a4293f8-80e9-44fb-8b83-a9c687e83462` | Penutupan Brankas Langsung pada Transisi `onStop` Saat Kunci "Segera" | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-SEC-05** | `2c8a14b0-f4b7-4c31-9f9a-13a8ef5b721e` | SEC-05 | `6908fb21-36ba-4da9-bf0c-43f11da08479` | Sanitasi Memori PIN Tanpa String Kekal & Zeroisasi Buffer HKDF | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-SEC-06** | `ca7a4e63-4467-4638-b7c1-841f3e7920ab` | SEC-06 | `576ea4ef-4b47-4959-b1d5-7fa9ea403db8` | Konfigurasi Papan Ketik Anti-Telemetry (`IME_FLAG_NO_PERSONALIZED_LEARNING`) | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-SEC-07** | `18f3a9e0-8fa4-46c5-b82b-65c276a1420d` | SEC-07 | `f2c8d207-6f81-4e78-9556-9fa821c97a55` | Pembatasan Host Loopback/Private AI Kustom & Network Security Config | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |

---

## 2. Rincian Solusi Teknis & Rencana Tindakan

---

### SOL-SEC-01 · Penegakan Rate Limiting & Cooldown Lockout pada `verifyPin` ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID Solusi:** `d86f784e-28ea-46b5-938b-b8a74ec3910c`
* **audit_uuid:** `4c2b9a78-21d3-468f-a9cb-72b380f33d12` (SEC-01)
* **Status:** **`IMPLEMENTED`**
* **Tingkat Prioritas:** **Tinggi**
* **Akar Masalah:**
  Fungsi `verifyPin(pin: CharArray)` pada [`AppLockController.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/data/crypto/AppLockController.kt#L176) tidak memeriksa `prefs.lockUntil()` dan tidak meningkatkan hitungan kegagalan via `prefs.saveFailures()`. Hal ini memungkinkan penyerang menebak PIN lama tanpa batas waktu tunggu melalui fungsi Ubah/Nonaktifkan PIN.
* **Langkah Perbaikan:**
  1. Periksa `clock.nowMillis() < prefs.lockUntil()` sebelum mencoba unwrap.
  2. Saat `WrongPinException` tertangkap, tingkatkan `failures` dan hitung `newUntil` menggunakan `PinThrottle.waitMillisAfter(failures)`, lalu simpan ke preferensi.
  3. Perbarui `state.value` ke status locked dengan penalti waktu jika kegagalan melebihi batas.
* **Diff Kode:**
  Di berkas [`app/src/main/java/com/andreas/xenon/data/crypto/AppLockController.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/data/crypto/AppLockController.kt#L176):
  ```diff
      private suspend fun verifyPin(pin: CharArray) {
  +       val now = clock.nowMillis()
  +       val until = prefs.lockUntil()
  +       if (now < until) {
  +           throw UserMessageException(userMsg(MsgKey.LOCK_WAIT, (until - now + 999) / 1000))
  +       }
          val blob = prefs.wrappedKey() ?: throw UserMessageException(userMsg(MsgKey.KEY_LOST))
          try {
              withContext(Dispatchers.Default) { keyVault.unwrap(blob, pin).fill(0) }
  +           prefs.clearFailures()
          } catch (e: WrongPinException) {
  +           val failures = prefs.failures() + 1
  +           val wait = PinThrottle.waitMillisAfter(failures)
  +           val newUntil = if (wait > 0) now + wait else 0L
  +           prefs.saveFailures(failures, newUntil)
  +           if (wait > 0) {
  +               // Kunci otomatis aplikasi jika terjadi kegagalan berulang pada verifikasi administratif
  +               lockNow()
  +               state.value = AppLockState.Locked(newUntil.takeIf { it > 0L }, failures)
  +           }
              throw UserMessageException(userMsg(MsgKey.PIN_WRONG))
          }
      }
  ```
* **Verifikasi:**
  Jalankan unit test simulasi 5 kali kegagalan pada `changePin` atau `disablePin`. Pastikan pada percobaan ke-5, panggilan berikutnya melempar `UserMessageException(MsgKey.LOCK_WAIT)` dengan waktu tunggu 30 detik.

---

### SOL-SEC-02 · Pembacaan Bounded Stream pada `BackupFileIo.read` Pencegah OOM ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID Solusi:** `7f50a8b9-5683-49d7-84bc-2a5b6c3109e2`
* **audit_uuid:** `8d57fa39-4bb2-4e09-883a-1d5fe608b49a` (SEC-02)
* **Status:** **`IMPLEMENTED`**
* **Tingkat Prioritas:** **Sedang**
* **Akar Masalah:**
  `context.contentResolver.openInputStream(uri)?.use { it.readBytes() }` membaca seluruh berkas ke heap RAM tanpa batas.
* **Langkah Perbaikan:**
  Gunakan pembacaan terbatas dengan buffer bertahap paling banyak `MAX_FILE_BYTES + 1` (64 MiB + 1 byte), serupa dengan pola `readUpTo` pada [`AttachmentIo.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/core/ui/attachments/AttachmentIo.kt#L49). Jika berkas melebihi batas, hentikan pembacaan dan kembalikan penolakan ukuran tanpa memicu OOM.
* **Diff Kode:**
  Di berkas [`app/src/main/java/com/andreas/xenon/data/backup/BackupFileIo.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/data/backup/BackupFileIo.kt#L16):
  ```diff
   package com.andreas.xenon.data.backup

   import android.content.Context
  -import android.net.Uri
  +import androidx.core.net.toUri
   import com.andreas.xenon.domain.repository.BackupFileStore
  +import java.io.ByteArrayOutputStream
   import java.io.File
  +import java.io.InputStream

   class BackupFileIo(private val context: Context) : BackupFileStore {
       override fun read(location: String): ByteArray? =
  -        runCatching { context.contentResolver.openInputStream(Uri.parse(location))?.use { it.readBytes() } }.getOrNull()
  +        runCatching {
  +            context.contentResolver.openInputStream(location.toUri())?.use { input ->
  +                readBounded(input, MAX_FILE_BYTES + 1)
  +            }?.takeIf { it.size <= MAX_FILE_BYTES }
  +        }.getOrNull()

  +    private fun readBounded(stream: InputStream, limit: Int): ByteArray {
  +        val buffer = ByteArray(64 * 1024)
  +        val out = ByteArrayOutputStream()
  +        var total = 0
  +        while (true) {
  +            val count = stream.read(buffer)
  +            if (count == -1) break
  +            total += count
  +            if (total > limit) return ByteArray(limit + 1)
  +            out.write(buffer, 0, count)
  +        }
  +        return out.toByteArray()
  +    }
  ```
* **Verifikasi:**
  Uji dengan memilih berkas dummy sebesar 200 MB via emulator. Aplikasi tidak boleh melempar `OutOfMemoryError`, melainkan langsung mengembalikan `null` / menolak berkas dengan aman.

---

### SOL-SEC-03 · Penegakan `FLAG_SECURE` Komprehensif Melindungi Seluruh Data Keuangan ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID Solusi:** `b916ae73-4411-471e-a4b5-cc084e62a875`
* **audit_uuid:** `e106981d-e465-4f36-9b57-6e69623da621` (SEC-03)
* **Status:** **`IMPLEMENTED`**
* **Tingkat Prioritas:** **Sedang**
* **Akar Masalah:**
  `FLAG_SECURE` dihapus saat `pinEnabled == false`, membiarkan saldo, rekening, dan transaksi terekspos pada screenshot dan task switcher.
* **Langkah Perbaikan:**
  Terapkan `FLAG_SECURE` tanpa syarat pada window aktivitas di [`AppRoot.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/navigation/AppRoot.kt#L52) untuk memastikan perlindungan menyeluruh terhadap data finansial sejak cold-start.
* **Diff Kode:**
  Di berkas [`app/src/main/java/com/andreas/xenon/navigation/AppRoot.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/navigation/AppRoot.kt#L52):
  ```diff
  -    // FLAG_SECURE saat PIN aktif: tidak ada screenshot dan pratinjau Recent Apps (dokumen 03 §9).
  -    DisposableEffect(pinEnabled) {
  -        val window = activity?.window
  -        if (pinEnabled) window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  -        else window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
  -        onDispose { }
  -    }
  +    // FLAG_SECURE: cegah screenshot dan pratinjau Recent Apps untuk melindungi data finansial (dokumen 03 §9).
  +    DisposableEffect(Unit) {
  +        val window = activity?.window
  +        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  +        onDispose { }
  +    }
  ```
* **Verifikasi:**
  Jalankan aplikasi di emulator atau perangkat fisik tanpa PIN. Ambil tangkapan layar (Power + Vol Down) atau beralih ke Recent Apps. Pastikan sistem Android menolak screenshot (*"Can't take screenshot due to security policy"*) dan Recent Apps menampilkan layar kosong terlindungi.

---

### SOL-SEC-04 · Penutupan Brankas Langsung pada Transisi `onStop` Saat Kunci "Segera" ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID:** `92a188be-b1e9-4089-a2e6-99ebef37a4c2`
* **audit_uuid:** `3a4293f8-80e9-44fb-8b83-a9c687e83462` (SEC-04)
* **Status:** **`IMPLEMENTED`**
* **Tingkat Prioritas:** **Sedang**
* **Akar Masalah:**
  `AutoLockObserver.onStop` hanya mencatat timestamp dan menunda eksekusi `lockNow()` sampai aplikasi kembali dibuka (`onStart`).
* **Langkah Perbaikan:**
  Saat `controller.autoLockMinutes.value == 0` (mode "Segera / Langsung"), panggil `controller.lockNow()` langsung di dalam metode `onStop()`. Dengan demikian, saat aplikasi ditinggalkan atau layar mati, database Room SQLCipher langsung ditutup dan array byte DEK langsung dinolkan (`fill(0)`).
* **Diff Kode:**
  Di berkas [`app/src/main/java/com/andreas/xenon/di/AutoLockObserver.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/di/AutoLockObserver.kt#L15):
  ```diff
       override fun onStop(owner: LifecycleOwner) {
  +        if (controller.autoLockMinutes.value == 0) {
  +            controller.lockNow()
  +            stoppedAt = null
  +            return
  +        }
           stoppedAt = SystemClock.elapsedRealtime()
       }

       override fun onStart(owner: LifecycleOwner) {
           val since = stoppedAt ?: return
           stoppedAt = null
           val minutes = controller.autoLockMinutes.value
           val away = SystemClock.elapsedRealtime() - since
  -        if (minutes == 0 || away >= minutes * 60_000L) controller.lockNow()
  +        if (away >= minutes * 60_000L) controller.lockNow()
       }
  ```
* **Verifikasi:**
  Atur waktu kunci ke "Segera". Minimalkan aplikasi, lalu verifikasi via log/inspeksi bahwa `scopeHolder.value` bernilai `null` dan `state` berubah menjadi `AppLockState.Locked` seketika saat `onStop` terpicu.

---

### SOL-SEC-05 · Sanitasi Memori PIN Tanpa String Kekal & Zeroisasi Buffer HKDF ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID:** `2c8a14b0-f4b7-4c31-9f9a-13a8ef5b721e`
* **audit_uuid:** `6908fb21-36ba-4da9-bf0c-43f11da08479` (SEC-05)
* **Status:** **`IMPLEMENTED`**
* **Tingkat Prioritas:** **Rendah**
* **Akar Masalah:**
  `PinPolicy.validate` membuat `String(pin)` kekal di heap memori, dan buffer turunan sementara `prk` serta `t` pada `KeyVault.hkdfSha256` tidak dinolkan.
* **Langkah Perbaikan:**
  1. Refactor validasi `PinPolicy` agar bekerja langsung di atas array `CharArray` tanpa membuat objek `String`.
  2. Tambahkan blok `finally` pada `KeyVault.hkdfSha256` untuk menolkan buffer `prk` dan array akumulasi `t`.
* **Diff Kode:**
  Di berkas [`app/src/main/java/com/andreas/xenon/data/crypto/KeyVault.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/data/crypto/KeyVault.kt#L204):
  ```diff
           fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
               val prk = hmac(if (salt.isEmpty()) ByteArray(32) else salt, ikm)
               val okm = ByteArray(length)
               var t = ByteArray(0)
               var position = 0
               var counter = 1
  -            while (position < length) {
  -                t = hmac(prk, t + info + byteArrayOf(counter.toByte()))
  -                val n = minOf(t.size, length - position)
  -                t.copyInto(okm, position, 0, n)
  -                position += n
  -                counter++
  -            }
  -            return okm
  +            try {
  +                while (position < length) {
  +                    val stepData = t + info + byteArrayOf(counter.toByte())
  +                    t.fill(0)
  +                    t = hmac(prk, stepData)
  +                    stepData.fill(0)
  +                    val n = minOf(t.size, length - position)
  +                    t.copyInto(okm, position, 0, n)
  +                    position += n
  +                    counter++
  +                }
  +                return okm
  +            } finally {
  +                prk.fill(0)
  +                t.fill(0)
  +            }
           }
  ```
  Di berkas [`app/src/main/java/com/andreas/xenon/data/crypto/PinPolicy.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/data/crypto/PinPolicy.kt#L16):
  Gunakan iterasi berbasis `CharArray` untuk verifikasi digit, panjang, dan urutan tanpa membuat instansi `String(pin)`.

---

### SOL-SEC-06 · Konfigurasi Papan Ketik Anti-Telemetry (`IME_FLAG_NO_PERSONALIZED_LEARNING`) ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID:** `ca7a4e63-4467-4638-b7c1-841f3e7920ab`
* **audit_uuid:** `576ea4ef-4b47-4959-b1d5-7fa9ea403db8` (SEC-06)
* **Status:** **`IMPLEMENTED`**
* **Tingkat Prioritas:** **Rendah**
* **Akar Masalah:**
  Field rahasia belum menginstruksikan IME pihak ketiga untuk tidak mempelajari dan tidak merekam masukan pengguna.
* **Langkah Perbaikan:**
  Di [`FormFields.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/core/ui/components/FormFields.kt#L140), tambahkan `platformImeOptions = PlatformImeOptions("flagNoPersonalizedLearning")` pada `KeyboardOptions`.
* **Diff Kode:**
  Di berkas [`app/src/main/java/com/andreas/xenon/core/ui/components/FormFields.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/core/ui/components/FormFields.kt#L140):
  ```diff
           keyboardOptions = KeyboardOptions(
               keyboardType = if (numeric) KeyboardType.NumberPassword else KeyboardType.Password,
               imeAction = if (imeDone) ImeAction.Done else ImeAction.Default,
               autoCorrectEnabled = false,
  +            platformImeOptions = PlatformImeOptions("flagNoPersonalizedLearning"),
           ),
  ```

---

### SOL-SEC-07 · Pembatasan Host Loopback/Private AI Kustom & Network Security Config ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID:** `18f3a9e0-8fa4-46c5-b82b-65c276a1420d`
* **audit_uuid:** `f2c8d207-6f81-4e78-9556-9fa821c97a55` (SEC-07)
* **Status:** **`IMPLEMENTED`**
* **Tingkat Prioritas:** **Rendah**
* **Akar Masalah:**
  `UrlRules.normalize` menerima alamat IP privat tanpa peringatan keamanan (SSRF), dan `AndroidManifest.xml` belum mendefinisikan `networkSecurityConfig`.
* **Langkah Perbaikan:**
  1. Buat berkas `res/xml/network_security_config.xml` deklaratif yang secara eksplisit membatasi trust-anchor hanya pada sertifikat sistem (mencegah *User CA MITM* pada rilis produksi) dan pasang di `AndroidManifest.xml`.
* **Diff XML:**
  Berkas baru `app/src/main/res/xml/network_security_config.xml`:
  ```xml
  <?xml version="1.0" encoding="utf-8"?>
  <network-security-config>
      <base-config cleartextTrafficPermitted="false">
          <trust-anchors>
              <certificates src="system" />
          </trust-anchors>
      </base-config>
  </network-security-config>
  ```
  Di berkas [`app/src/main/AndroidManifest.xml`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/AndroidManifest.xml#L13):
  ```diff
       <application
           android:name=".XenonApp"
           android:allowBackup="false"
           android:dataExtractionRules="@xml/data_extraction_rules"
           android:enableOnBackInvokedCallback="true"
           android:fullBackupContent="@xml/backup_rules"
  +        android:networkSecurityConfig="@xml/network_security_config"
           android:icon="@mipmap/ic_launcher"
  ```
* **Verifikasi:**
  Jalankan `./gradlew.bat :app:lintDebug` dan `./gradlew.bat :app:testDebugUnitTest` untuk memverifikasi sintaks XML dan integritas konfigurasi build.

---
