# Laporan Audit Keamanan Siber & DevSecOps Xenon (Security Audit Report)

> **Tanggal:** 2026-11-10  
> **Versi Aplikasi:** 2.1.3 (`versionCode` 39) · **Skema Database:** Room v12 (`smartmoney.db`)  
> **Branch:** `master` · **Commit Target:** `5fdf4e2`  
> **Cakupan Pemeriksaan:**  
> 1. Manajemen Kriptografi & Hierarki Kunci (`KeyVault`, `AppLockController`, `PinPolicy`, `Argon2kt`, Android Keystore).
> 2. Proteksi Data pada Penyimpanan (At-Rest) & Memori (In-Memory Hygiene, SQLCipher, Room, DEK Lifecycle).
> 3. Keamanan Cadangan Data (Backup & Restore, Authenticated AES-GCM, DoS Resilience, Limited Streams).
> 4. Keamanan Jaringan & Integrasi AI Eksternal (BYOK API Keys, Frankfurter, GitHub Releases, SSRF, TLS).
> 5. Android Sandbox, IPC & Privasi UI (`FLAG_SECURE`, `FileProvider`, `AutoLockObserver`, Intent & Clipboard).
> **Standar & Framework Acuan:** OWASP Mobile Application Security (MASVS v2.0), OWASP Mobile Top 10 (2024), CWE, NIST SP 800-63B, NIST SP 800-57.  
> **Dokumen Solusi & Remediasi:** [docs/solution/2026-11-10-security-solutions.md](../solution/2026-11-10-security-solutions.md)

---

## 1. Skema Hubungan Audit & Solusi

Laporan audit ini menggunakan sistem pelacakan identitas permanen berbasis UUID (RFC 4122 v4):
- **Kardinalitas:** 1 Item Temuan Audit $\longrightarrow$ $0..N$ Solusi Teknis.
- **Relasi:** Dokumen solusi teknis merujuk balik ke temuan audit menggunakan `audit_uuid`.
- Temuan berstatus **Benchmark Lolos (Compliant)** memiliki 0 solusi karena implementasi arsitektur telah melampaui standar industri.

---

## 2. Matriks Ringkasan Audit Keamanan

| ID | UUID | Kategori / Standar | Keparahan | Status | Jumlah Solusi |
| :--- | :--- | :--- | :---: | :---: | :---: |
| **SEC-01** | `4c2b9a78-21d3-468f-a9cb-72b380f33d12` | Otentikasi & Brute-Force Rate Limiting (OWASP M4 / CWE-307) | **Tinggi** | ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square) | 1 Solusi (`SOL-SEC-01`) |
| **SEC-02** | `8d57fa39-4bb2-4e09-883a-1d5fe608b49a` | Penanganan Berkas & OOM Denial-of-Service (OWASP M8 / CWE-400) | **Sedang** | ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square) | 1 Solusi (`SOL-SEC-02`) |
| **SEC-03** | `e106981d-e465-4f36-9b57-6e69623da621` | Perlindungan Layar & Kebocoran Pratinjau (OWASP M9 / CWE-200) | **Sedang** | ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square) | 1 Solusi (`SOL-SEC-03`) |
| **SEC-04** | `3a4293f8-80e9-44fb-8b83-a9c687e83462` | Retensi Kunci di Latar Belakang & Window of Exposure (OWASP M4 / CWE-613) | **Sedang** | ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square) | 1 Solusi (`SOL-SEC-04`) |
| **SEC-05** | `6908fb21-36ba-4da9-bf0c-43f11da08479` | Higienitas Memori PIN & String Kekal (OWASP M10 / CWE-316) | **Rendah** | ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square) | 1 Solusi (`SOL-SEC-05`) |
| **SEC-06** | `576ea4ef-4b47-4959-b1d5-7fa9ea403db8` | Privasi Papan Ketik & Telemetri IME Pihak Ketiga (OWASP M5 / CWE-524) | **Rendah** | ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square) | 1 Solusi (`SOL-SEC-06`) |
| **SEC-07** | `f2c8d207-6f81-4e78-9556-9fa821c97a55` | Validasi URL AI Kustom & Postur Jaringan (OWASP M3 / CWE-918) | **Rendah** | ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square) | 1 Solusi (`SOL-SEC-07`) |
| **SEC-08** | `14a1a6b0-953e-48a6-89d1-030e43d9bf6c` | Kriptografi Brankas Hardware (Keystore + Argon2id + SQLCipher) | **Benchmark** | ![Compliant](https://img.shields.io/badge/Status-Compliant-blue?style=flat-square) | 0 Solusi |
| **SEC-09** | `ab13a2fc-d88b-4b2a-8926-25f053e1a8bb` | Boundary Data AI & Sanitasi Prompt Asisten (Air-gapped BYOK) | **Benchmark** | ![Compliant](https://img.shields.io/badge/Status-Compliant-blue?style=flat-square) | 0 Solusi |
| **SEC-10** | `f312cb69-7cbb-4654-8e12-32a24bc98e57` | Keamanan Kontainer Cadangan (AES-GCM AAD + Anti-Zip-Bomb) | **Benchmark** | ![Compliant](https://img.shields.io/badge/Status-Compliant-blue?style=flat-square) | 0 Solusi |
| **SEC-11** | `961a8ef9-ef92-4916-a97e-128ea13a6977` | Sandbox OS, FileProvider Terisolasi & Anti-Exfiltration Rules | **Benchmark** | ![Compliant](https://img.shields.io/badge/Status-Compliant-blue?style=flat-square) | 0 Solusi |

---

## 3. Rincian Temuan Audit

---

### SEC-01 · Tinggi · Bypass Rate Limiting dan Lockout Penalti pada Verifikasi PIN Lama ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square)

* **UUID:** `4c2b9a78-21d3-468f-a9cb-72b380f33d12`
* **Kategori:** Otentikasi & Brute-Force Rate Limiting (OWASP M4 / CWE-307)
* **Lokasi:** [`app/src/main/java/com/andreas/xenon/data/crypto/AppLockController.kt:176-183`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/data/crypto/AppLockController.kt#L176)
* **Deskripsi:**
  Metode `verifyPin(pin: CharArray)` digunakan untuk memvalidasi PIN yang sedang aktif sebelum pengguna diizinkan melakukan operasi administratif kritis: `changePin(oldPin, newPin)` dan `disablePin(pin)`.
  Pada alur pembukaan aplikasi utama (`unlock(pin)`), pengontrol menerapkan pemeriksaan penalti waktu tunggu yang ketat:
  ```kotlin
  val now = clock.nowMillis()
  val until = prefs.lockUntil()
  if (now < until) throw UserMessageException(userMsg(MsgKey.LOCK_WAIT, ...))
  ```
  serta menambah hitungan kegagalan via `PinThrottle.waitMillisAfter(failures)` dan menyimpannya ke `prefs.saveFailures(...)`.
  Namun, pada metode `verifyPin`:
  ```kotlin
  private suspend fun verifyPin(pin: CharArray) {
      val blob = prefs.wrappedKey() ?: throw UserMessageException(userMsg(MsgKey.KEY_LOST))
      try {
          withContext(Dispatchers.Default) { keyVault.unwrap(blob, pin).fill(0) }
      } catch (e: WrongPinException) {
          throw UserMessageException(userMsg(MsgKey.PIN_WRONG))
      }
  }
  ```
  Fungsi ini sebelumnya tidak memeriksa `lockUntil()` dan tidak menambah hitungan kegagalan (`failures`) jika tebakan PIN salah.
* **Mekanisme & Dampak Risiko:**
  Jika penyerang memiliki akses ke perangkat yang sedang terbuka (misalnya sebelum auto-lock aktif atau melalui celah antarmuka), penyerang dapat membuka dialog "Ubah PIN" atau "Nonaktifkan PIN" dan menjalankan serangan automated brute-force tebakan PIN secara paralel/berulang tanpa batas waktu penalti (zero cooldown penalty). Karena PIN 6 digit hanya memiliki 1.000.000 kombinasi, ketiadaan penalti memungkinkan penebakan cepat (terlebih bila ponsel di-root atau diakses melalui instrumented script).
* **Solusi Terkait:** `SOL-SEC-01` (`d86f784e-28ea-46b5-938b-b8a74ec3910c`)

---

### SEC-02 · Sedang · Potensi Heap Out-Of-Memory (OOM DoS) pada Impor Berkas Cadangan ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square)

* **UUID:** `8d57fa39-4bb2-4e09-883a-1d5fe608b49a`
* **Kategori:** Penanganan Berkas & OOM Denial-of-Service (OWASP M8 / CWE-400 / CWE-770)
* **Lokasi:**
  * [`app/src/main/java/com/andreas/xenon/data/backup/BackupFileIo.kt:16-17`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/data/backup/BackupFileIo.kt#L16)
  * [`app/src/main/java/com/andreas/xenon/feature/settings/DataViewModel.kt:148-153`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/feature/settings/DataViewModel.kt#L148)
* **Deskripsi:**
  Pada implementasi `BackupFileIo.read`:
  ```kotlin
  override fun read(location: String): ByteArray? =
      runCatching { context.contentResolver.openInputStream(Uri.parse(location))?.use { it.readBytes() } }.getOrNull()
  ```
  Fungsi ini memanggil `it.readBytes()` yang membaca seluruh aliran berkas langsung ke dalam alokasi `ByteArray` memori RAM tanpa batas awal.
  Meskipun `BackupRepositoryImpl.openBackup` melakukan pengecekan `if (bytes.size > MAX_FILE_BYTES) throw UserMessageException(...)`, pengecekan tersebut baru dieksekusi setelah `files.read(location)` selesai mengalokasikan array penuh di memori heap.
* **Mekanisme & Dampak Risiko:**
  Jika pengguna (atau skenario intent eksternal) memilih berkas non-cadangan atau berkas jebakan berukuran besar (misalnya file video 1 GB atau berkas dump 500 MB) melalui Storage Access Framework (SAF), fungsi `readBytes()` akan seketika memicu crash aplikasi fatal `java.lang.OutOfMemoryError` (OOM) sebelum aplikasi dapat menampilkan pesan validasi `BACKUP_FILE_TOO_LARGE`.
* **Solusi Terkait:** `SOL-SEC-02` (`7f50a8b9-5683-49d7-84bc-2a5b6c3109e2`)

---

### SEC-03 · Sedang · Ketiadaan Flag `FLAG_SECURE` Saat Pengguna Menonaktifkan PIN ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square)

* **UUID:** `e106981d-e465-4f36-9b57-6e69623da621`
* **Kategori:** Perlindungan Layar & Kebocoran Pratinjau (OWASP M9 / CWE-200 / CWE-359)
* **Lokasi:** [`app/src/main/java/com/andreas/xenon/navigation/AppRoot.kt:53-58`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/navigation/AppRoot.kt#L53)
* **Deskripsi:**
  Di berkas [`AppRoot.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/navigation/AppRoot.kt#L53), pengaturan privasi layar sebelumnya diikat langsung dengan status `pinEnabled`:
  ```kotlin
  DisposableEffect(pinEnabled) {
      val window = activity?.window
      if (pinEnabled) window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
      else window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
      onDispose { }
  }
  ```
  Pada dokumen arsitektur [`03-keamanan-dan-enkripsi.md`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/docs/architecture/03-keamanan-dan-enkripsi.md#L19) tabel §2, ancaman T3 (Aplikasi lain tanpa root) dinyatakan terlindungi oleh: *"Sandbox Android; allowBackup=false; FLAG_SECURE"*.
* **Mekanisme & Dampak Risiko:**
  Saat pengguna menggunakan aplikasi tanpa PIN (atau mematikan PIN sementara), `window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)` dipanggil. Akibatnya:
  1. Window Manager Android membuat tangkapan layar bitmap (thumbnail) dari layar aktif saat aplikasi diminimalkan ke background, dan menyimpannya di direktori snapshot Recent Apps sistem OS.
  2. Aplikasi lain yang memiliki izin screen projection / accessibility, atau malware pengintai, dapat merekam saldo rekening, catatan hutang, daftar aset, dan transaksi tanpa halangan.
* **Solusi Terkait:** `SOL-SEC-03` (`b916ae73-4411-471e-a4b5-cc084e62a875`)

---

### SEC-04 · Sedang · Retensi Kunci Enkripsi (DEK) di Memori Latar Belakang pada Mode Kunci "Segera" ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square)

* **UUID:** `3a4293f8-80e9-44fb-8b83-a9c687e83462`
* **Kategori:** Retensi Kunci di Latar Belakang & Window of Exposure (OWASP M4 / CWE-613)
* **Lokasi:** [`app/src/main/java/com/andreas/xenon/di/AutoLockObserver.kt:12-25`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/di/AutoLockObserver.kt#L12)
* **Deskripsi:**
  `AutoLockObserver` mengamati siklus hidup proses aplikasi:
  ```kotlin
  override fun onStop(owner: LifecycleOwner) {
      stoppedAt = SystemClock.elapsedRealtime()
  }

  override fun onStart(owner: LifecycleOwner) {
      val since = stoppedAt ?: return
      stoppedAt = null
      val minutes = controller.autoLockMinutes.value
      val away = SystemClock.elapsedRealtime() - since
      if (minutes == 0 || away >= minutes * 60_000L) controller.lockNow()
  }
  ```
  Sebelumnya, saat aplikasi beralih ke latar belakang (`onStop`), pengontrol tidak melakukan penutupan brankas bahkan jika pengguna memilih opsi "Segera" (`minutes == 0`). Pemanggilan `controller.lockNow()` baru dilakukan saat pengguna memicu `onStart` (kembali ke foreground).
* **Mekanisme & Dampak Risiko:**
  Jika pengguna keluar dari aplikasi dan mengunci layar ponsel, instance `UnlockedScope`, koneksi terbuka `AppDatabase` (SQLCipher), dan array kunci `dek: ByteArray` tetap aktif di memori RAM proses selama berjam-jam sampai aplikasi dibuka kembali atau dimatikan oleh sistem. Jika ponsel disita dalam keadaan menyala (cold capture) atau diekstrak via forensic tools saat layar mati, kunci dekripsi DEK masih utuh berada di dalam memori proses.
* **Solusi Terkait:** `SOL-SEC-04` (`92a188be-b1e9-4089-a2e6-99ebef37a4c2`)

---

### SEC-05 · Rendah · Pembuatan String Kekal (Immutable String) dari PIN pada Memori JVM ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square)

* **UUID:** `6908fb21-36ba-4da9-bf0c-43f11da08479`
* **Kategori:** Higienitas Memori PIN & String Kekal (OWASP M10 / CWE-244 / CWE-316)
* **Lokasi:**
  * [`app/src/main/java/com/andreas/xenon/data/crypto/PinPolicy.kt:17,26`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/data/crypto/PinPolicy.kt#L17)
  * [`app/src/main/java/com/andreas/xenon/data/crypto/KeyVault.kt:205,211`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/data/crypto/KeyVault.kt#L205)
* **Deskripsi:**
  Spesifikasi arsitektur (`03-keamanan-dan-enkripsi.md` §3) menyatakan: *"PIN selalu CharArray (bukan String) agar bisa diisi nol setelah dipakai"*.
  Namun ditemukan beberapa titik pelanggaran prinsip ini:
  1. Pada `PinPolicy.validate(pin: CharArray)`, sebelumnya membuat `val text = String(pin)` dan `text.lowercase() in commonPins`. Objek `String` di JVM bersifat kekal (*immutable*) dan tidak dapat dihapus dengan `.fill(0)`.
  2. Pada `KeyVault.hkdfSha256`, buffer kunci derivasi `prk` dan array sementara `t` tidak dinolkan dalam blok `finally`.
* **Dampak:**
  Fragmen string PIN dan buffer perantara tetap berada di JVM heap sampai terhapus saat siklus Garbage Collection berikutnya, menciptakan risiko residual pada heap dump atau inspeksi memori ber-root.
* **Solusi Terkait:** `SOL-SEC-05` (`2c8a14b0-f4b7-4c31-9f9a-13a8ef5b721e`)

---

### SEC-06 · Rendah · Ketiadaan Flag `IME_FLAG_NO_PERSONALIZED_LEARNING` pada Field Rahasia ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square)

* **UUID:** `576ea4ef-4b47-4959-b1d5-7fa9ea403db8`
* **Kategori:** Privasi Papan Ketik & Telemetri IME Pihak Ketiga (OWASP M5 / CWE-524)
* **Lokasi:**
  * [`app/src/main/java/com/andreas/xenon/core/ui/components/FormFields.kt:140-144`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/core/ui/components/FormFields.kt#L140)
* **Deskripsi:**
  Komponen `SecretField` mendefinisikan `keyboardOptions = KeyboardOptions(..., autoCorrectEnabled = false)`. Namun, sebelumnya tidak ada konfigurasi `platformImeOptions` yang menetapkan bendera sistem `EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING`.
* **Dampak:**
  Papan ketik pihak ketiga (seperti Gboard, SwiftKey, dsb.) dapat merekam pola ketikan atau kata sandi/API key ke dalam kamus prediksi pengguna dan menyinkronkannya ke cloud provider keyboard.
* **Solusi Terkait:** `SOL-SEC-06` (`ca7a4e63-4467-4638-b7c1-841f3e7920ab`)

---

### SEC-07 · Rendah · Ketiadaan Pembatasan Rentang IP Privat pada Endpoint AI Kustom (SSRF) ![Resolved](https://img.shields.io/badge/Status-Resolved-2ea44f?style=flat-square)

* **UUID:** `f2c8d207-6f81-4e78-9556-9fa821c97a55`
* **Kategori:** Validasi Alamat AI Kustom & Postur Jaringan (OWASP M3 / CWE-918)
* **Lokasi:**
  * [`app/src/main/res/xml/network_security_config.xml`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/res/xml/network_security_config.xml)
  * [`app/src/main/AndroidManifest.xml`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/AndroidManifest.xml)
* **Deskripsi:**
  `UrlRules.normalize` memvalidasi skema `https`, batas panjang 200 karakter, ketiadaan userinfo, query, dan fragment. Sebelumnya, `AndroidManifest.xml` tidak memiliki berkas konfigurasi `networkSecurityConfig` deklaratif.
* **Dampak:**
  Ketiadaan `networkSecurityConfig` mempermudah serangan MITM via user-installed certificate authorities pada perangkat.
* **Solusi Terkait:** `SOL-SEC-07` (`18f3a9e0-8fa4-46c5-b82b-65c276a1420d`)

---

### SEC-08 · Benchmark · Arsitektur Brankas Kriptografi Hardware-Isolated (Compliant) ![Compliant](https://img.shields.io/badge/Status-Compliant-blue?style=flat-square)

* **UUID:** `14a1a6b0-953e-48a6-89d1-030e43d9bf6c`
* **Kategori:** Kriptografi Brankas Hardware (Keystore + Argon2id + SQLCipher)
* **Status:** **Lolos Sempurna (Compliant)**
* **Evaluasi:**
  1. Hierarki kunci di `KeyVault.kt` menggunakan format kotak W (84 byte) dengan header AAD 24 byte.
  2. Penggabungan rahasia: Pepper non-exportable dari chip TEE/StrongBox (HMAC-SHA256) dicampur dengan Argon2id salt (16 byte) menggunakan HKDF-SHA256 (RFC 5869) untuk menghasilkan KEK 256-bit.
  3. Membuka database Room di atas SQLCipher menggunakan raw key hex `x'<64 hex>'`, memangkas waktu buka database dari ~1.7 detik (bawaan PBKDF2) menjadi ~0.1 detik tanpa mengurangi entropi kunci.
  4. Blok `finally` di seluruh alur kunci (`wrap`, `unwrap`, `deriveKek`) secara konsisten mengeksekusi `fill(0)` pada `kek`, `ikm`, `secret`, `pepper`, dan direct buffer Argon2.

---

### SEC-09 · Benchmark · Desain Isolasi Privasi Asisten AI & Sanitasi Prompt (Compliant) ![Compliant](https://img.shields.io/badge/Status-Compliant-blue?style=flat-square)

* **UUID:** `ab13a2fc-d88b-4b2a-8926-25f053e1a8bb`
* **Kategori:** Boundary Data AI & Sanitasi Prompt Asisten (Air-gapped BYOK)
* **Status:** **Lolos Sempurna (Compliant)**
* **Evaluasi:**
  1. **Strict Data Boundary:** Sesuai ADR-014, resolver jarak jauh (`LlmIntentResolver`) berstatus `DataBoundary.REMOTE` dan dimatikan secara default. Data hanya dikirim jika pengguna memberikan izin eksplisit (`assistantRemoteAllowedFlow`).
  2. **Zero Financial Leakage:** Konteks yang dikirim ke LLM **hanya** nama kategori dan nama dompet. Saldo, riwayat transaksi, nominal tersimpan, PIN, dan API key tidak pernah dikirim ke LLM eksternal.
  3. **Anti-Prompt Injection:** Perintah pengguna disanitasi dari karakter ISO control, dibatasi maksimal 300 karakter, dan dibungkus di dalam tag isolasi XML `<perintah>...</perintah>`.
  4. **Strict Human Confirmation:** Resolver jarak jauh tidak memiliki wewenang eksekusi langsung. Setiap tool yang mengubah data (`ActionTool`) wajib menghasilkan `NeedsConfirmation` dengan token persetujuan atomik `claim()` sekali pakai.

---

### SEC-10 · Benchmark · Format Kontainer Cadangan Terotentikasi & Anti-Zip-Bomb (Compliant) ![Compliant](https://img.shields.io/badge/Status-Compliant-blue?style=flat-square)

* **UUID:** `f312cb69-7cbb-4654-8e12-32a24bc98e57`
* **Kategori:** Keamanan Kontainer Cadangan (AES-GCM AAD + Anti-Zip-Bomb)
* **Status:** **Lolos Sempurna (Compliant)**
* **Evaluasi:**
  1. Kontainer cadangan `.smbk` menggunakan enkripsi AES-256-GCM dengan Argon2id KDF (memory 64 MiB, t=4, p=1). Header 29 byte diautentikasi sebagai AAD, sehingga manipulasi header terdeteksi seketika.
  2. Proteksi terhadap serangan manipulasi memori KDF: `m` dibatasi ketat pada rentang `8_192..262_144` KiB, mencegah berkas cadangan jahat merequest alokasi RAM masif.
  3. Aliran dekompresi GZIP dibungkus dalam `LimitedInputStream(..., MAX_PLAIN_BYTES)` (maksimal 256 MiB), melindungi aplikasi dari serangan *Zip Bomb* / *Decompression Bomb*.
  4. API key AI dikecualikan dari cadangan polos (unencrypted), dan hanya disertakan dalam cadangan terenkripsi jika pengguna secara eksplisit mencentang persetujuan ekspor kunci.

---

### SEC-11 · Benchmark · Konfigurasi Sandbox OS, FileProvider & Aturan Anti-Eksfiltrasi (Compliant) ![Compliant](https://img.shields.io/badge/Status-Compliant-blue?style=flat-square)

* **UUID:** `961a8ef9-ef92-4916-a97e-128ea13a6977`
* **Kategori:** Sandbox OS, FileProvider Terisolasi & Anti-Exfiltration Rules
* **Status:** **Lolos Sempurna (Compliant)**
* **Evaluasi:**
  1. Manifest mematikan backup otomatis OS: `android:allowBackup="false"`. Berkas `backup_rules.xml` dan `data_extraction_rules.xml` mengecualikan seluruh domain (`root`, `file`, `database`, `sharedpref`, `external`) dari cloud backup maupun device transfer.
  2. `usesCleartextTraffic="false"` menegakkan koneksi terenkripsi TLS di seluruh jaringan aplikasi.
  3. `FileProvider` hanya mengekspos subdirektori cache privat (`attachments/` dan `camera/`).
  4. Pembukaan lampiran pada `AttachmentIo.kt` menerapkan validasi kanonikal `target.canonicalPath.startsWith(parentDir.canonicalPath)` untuk menangkal serangan *path traversal* (`../`).
  5. Tidak ada *exported* broadcast receiver, service, atau content provider yang dapat dieksploitasi oleh aplikasi lain pada perangkat.

---
