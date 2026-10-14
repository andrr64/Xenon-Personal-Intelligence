# 03 — Keamanan, PIN, dan Enkripsi

> **Intinya:** database dienkripsi dengan satu kunci acak bernama **DEK**. DEK disimpan terbungkus di dalam kotak **W**. Kotak W hanya bisa dibuka dengan dua hal sekaligus: **PIN** pengguna dan **kunci chip Keystore** di ponsel ini. Saat aplikasi dikunci, DEK dihapus dari memori.

## 1. Analogi: brankas dan dua kunci

1. Seluruh catatan keuangan ada di **brankas** (database terenkripsi).
2. Brankas dibuka oleh **kunci brankas** (DEK) — deretan 32 angka acak yang tidak mungkin ditebak.
3. Kunci brankas tidak boleh tergeletak. Ia disimpan di **kotak kecil** (W) yang digembok.
4. Gembok kotak punya **dua lubang**: satu untuk **PIN** (ada di kepala pengguna) dan satu untuk **kunci chip** (hanya ada di dalam ponsel ini, tidak bisa disalin).
5. Tanpa salah satunya, kotak tidak bisa dibuka. Jadi pencuri yang menyalin berkas aplikasi tetap tidak bisa membuka apa pun.

## 2. Apa yang dilindungi, apa yang tidak

| # | Ancaman | Terlindungi? | Mengapa |
|---|---------|--------------|---------|
| T1 | Ponsel hilang/dicuri, data dibaca dari penyimpanan | ✅ | Database terenkripsi; kunci butuh chip Keystore dan PIN |
| T2 | Seseorang menyalin berkas aplikasi (adb, cloud) tanpa ponsel | ✅ | Tanpa "pepper" dari chip, berkas tidak bisa dibuka berapa pun panjang PIN-nya |
| T3 | Aplikasi lain tanpa root | ✅ | Sandbox Android; `allowBackup=false`; `FLAG_SECURE` |
| T4 | Orang memegang ponsel dan menebak PIN | ✅ | Hukuman waktu bertingkat + kunci otomatis |
| T5 | **Ponsel di-root / proses disuntik** | ⚠️ **Tidak dijamin** | Penyerang bisa meminta chip menghitung pepper; PIN pendek lalu bisa ditebak. PIN panjang membantu |

Cara menyebutnya kepada pengguna: **"melindungi data di ponsel yang hilang atau dicuri."** Jangan menjanjikan lebih dari itu.

Kekuatan PIN terhadap penyerang ber-root:

| Rahasia | Kemungkinan | Kesimpulan |
|---------|-------------|-----------|
| 6 digit | 1.000.000 | Lemah |
| 8 digit | 100.000.000 | Jauh lebih baik |
| Kata sandi ≥ 10 karakter acak / frasa ≥ 4 kata | ≥ 10¹⁵ | Praktis aman |

## 3. Komponen dan tanggung jawab

| Komponen | File | Tugas |
|----------|------|-------|
| `KeyVault` | `data/crypto/KeyVault.kt` | Membuat DEK; membungkus dan membuka W; satu-satunya kelas yang menyentuh Keystore dan KDF |
| `KdfParams` | `data/crypto/KdfParams.kt` | Menyimpan jenis KDF dan parameternya |
| `WrappedKey` | `data/crypto/WrappedKey.kt` | Format biner W (bagian 5) |
| `Argon2` | `data/crypto/Argon2.kt` | Pembungkus tipis atas pustaka Argon2id yang dipilih |
| `PinPolicy` | `data/crypto/PinPolicy.kt` | Menilai apakah PIN/kata sandi boleh dipakai |
| `PinThrottle` | `data/crypto/PinThrottle.kt` | Menghitung hukuman waktu tunggu |
| `AppLockController` | `data/crypto/AppLockController.kt` | Mesin status kunci; membuka/menutup `UnlockedScope` |
| `DatabaseFactory` | `data/db/DatabaseFactory.kt` | Membuka Room + SQLCipher dengan DEK |

Antarmuka yang dilihat bagian lain (di `domain/`):

```kotlin
interface AppLock {
    val state: StateFlow<AppLockState>
    suspend fun unlock(pin: CharArray): AppResult<Unit>
    suspend fun enablePin(newPin: CharArray): AppResult<Unit>
    suspend fun changePin(oldPin: CharArray, newPin: CharArray): AppResult<Unit>
    suspend fun disablePin(pin: CharArray): AppResult<Unit>
    fun lockNow()
    suspend fun resetApp(): AppResult<Unit>        // menghapus DB dan kunci
}
```

PIN selalu `CharArray` (bukan `String`) agar bisa diisi nol setelah dipakai.

## 4. Hierarki kunci

```
 PIN / kata sandi ──Argon2id(salt, m, t, p)──────────► S      (32 byte)
 Keystore (kunci HMAC, tidak bisa diekspor)
        ──HMAC-SHA256(salt ‖ "smartmoney/pepper/v1")──► P      (32 byte, hanya bisa dihitung di ponsel ini)

 KEK = HKDF-SHA256( ikm = S ‖ P,  salt = salt,  info = "smartmoney/kek/v1/" + kdfId,  panjang = 32 )

 DEK (32 byte acak dari SecureRandom)
        ──AES-256-GCM(KEK, IV 12 byte acak, AAD = header W)──► W     (disimpan di DataStore)

 Membuka:   W ──(KEK)──► DEK ──(kunci mentah x'<64 hex>')──► SQLCipher membuka database
 Tanpa PIN: S tidak ada; ikm = P saja; kdfId = 0
```

Mengapa begini:
- **Argon2id** sengaja berat memori → tebakan massal di GPU sangat mahal.
- **Pepper dari chip** → tanpa ponsel itu, kunci tidak bisa dihitung.
- **HKDF** → mencampur dua rahasia dengan aman, dan `info` memisahkan tujuan kunci.
- **Tidak ada "verifier PIN"** yang disimpan: PIN benar atau salah hanya diketahui dari apakah segel GCM pada W cocok.

### Parameter

| Item | Nilai awal | Catatan |
|------|-----------|---------|
| Argon2id | m = 64 MiB, t = 3, p = 1 | **Dikalibrasi** di perangkat sampai ≈ 0,3–0,6 detik; m minimum 32 MiB untuk RAM kecil |
| Salt | 16 byte acak | Baru setiap kali W dibungkus ulang |
| IV GCM | 12 byte acak | Baru setiap operasi bungkus |
| DEK | 32 byte acak | Dibuat sekali di `InitializeApp`, tidak pernah berubah |
| Keystore alias | `sm_pepper_v1` | Kunci HMAC-SHA256; StrongBox bila ada, jika tidak TEE. 🔎 **VERIFIKASI** dukungan HMAC di StrongBox |
| Cadangan KDF | PBKDF2-HMAC-SHA256 ≥ 600.000 iterasi | Dipakai hanya bila Argon2id gagal di spike M0 (`kdfId = 2`) |

## 5. Format kotak W (biner, versi 1)

| Offset | Panjang | Isi |
|--------|---------|-----|
| 0 | 1 | `version` = 1 |
| 1 | 1 | `kdfId`: 0 = tanpa PIN, 1 = Argon2id, 2 = PBKDF2 |
| 2 | 4 | `param1` (uint32): Argon2id = m dalam KiB; PBKDF2 = jumlah iterasi |
| 6 | 1 | `param2`: Argon2id = t |
| 7 | 1 | `param3`: Argon2id = p |
| 8 | 16 | `salt` |
| 24 | 12 | `iv` |
| 36 | 48 | `ciphertext` (32 byte DEK) + `tag` GCM (16 byte) |

Total 84 byte, disimpan sebagai Base64 di DataStore (`wrappedDek`). **AAD** untuk GCM = byte 0 sampai 23 (header + salt), sehingga mengubah parameter apa pun membuat pembukaan gagal.

## 6. Algoritma langkah demi langkah

### 6.1 Pertama kali (di `InitializeApp`)
1. `KeyVault.createDek()` → 32 byte dari `SecureRandom`.
2. Pastikan kunci Keystore `sm_pepper_v1` ada; kalau belum, buat (coba StrongBox, jatuh ke TEE).
3. `salt` baru; `kdfId = 0` (belum ada PIN); hitung `P`; `KEK = HKDF(P)`.
4. Bungkus DEK → W; simpan Base64 ke DataStore.
5. Buka database baru terenkripsi dengan DEK; seed; buat wallet pertama.
6. Set `onboardingDone = true` **terakhir**.

### 6.2 Membuka tanpa PIN (`pinEnabled = false`)
1. Baca W dari DataStore; parse; pastikan `kdfId = 0`.
2. Hitung `P`, `KEK = HKDF(P)`; buka W → DEK.
3. Buka database; buat `UnlockedScope`.

### 6.3 Membuka dengan PIN
1. Pastikan tidak sedang dalam masa hukuman (`PinThrottle`). Jika ya → tolak tanpa mencoba.
2. Baca W; hitung `S = Argon2id(pin, salt, m, t, p)` (di `Dispatchers.Default`).
3. Hitung `P`, `KEK = HKDF(S ‖ P)`; buka W.
4. **Berhasil** → reset hitungan gagal; DEK → buka database; **nolkan** `pin`, `S`, `P`, `KEK`.
5. **Segel GCM gagal** → tambah hitungan gagal, tentukan hukuman berikutnya, kembalikan `Err(Crypto(PIN_SALAH))`.
6. **Kunci Keystore hilang** (`containsAlias == false`) → bukan PIN salah, tetapi `Err(Crypto(KEYSTORE_HILANG))` → layar Fatal dengan opsi Restore/Reset.

### 6.4 Mengaktifkan PIN
1. Pastikan sedang `Unlocked` (DEK ada di memori).
2. Periksa PIN dengan `PinPolicy`; minta pengguna mengetik dua kali.
3. `salt` baru, kalibrasi/ambil parameter Argon2id, hitung `S`, `P`, `KEK`.
4. Bungkus DEK dengan `kdfId = 1` → W baru.
5. Simpan W baru **secara atomik**, lalu set `pinEnabled = true`.
6. Tampilkan peringatan **"PIN hilang = data tidak bisa dipulihkan"** dan tawarkan membuat backup.

### 6.5 Mengubah PIN
Verifikasi PIN lama (langkah 6.3 tanpa membuka scope baru) → ulangi 6.4 dengan PIN baru dan `salt` baru.

### 6.6 Mematikan PIN
Verifikasi PIN → bungkus ulang DEK dengan `kdfId = 0` → `pinEnabled = false`.

### 6.7 Lupa PIN / Reset aplikasi
Tidak ada jalan belakang. Satu-satunya jalan: **Reset aplikasi**:
1. Tutup scope bila terbuka; hapus `smartmoney.db*`, hapus W dan seluruh preferensi, hapus kunci Keystore.
2. Kembali ke status `NeedsOnboarding`.
3. Pulihkan data dengan **Restore** dari berkas backup (dokumen 04).

## 7. Kebijakan PIN (`PinPolicy`)

| Aturan | Detail |
|--------|--------|
| Mode angka | 6 sampai 12 digit. UI menyarankan ≥ 8 digit dan menampilkan meter kekuatan |
| Mode kata sandi | ≥ 8 karakter |
| Ditolak | Semua digit sama (`000000`), urutan naik/turun (`123456`, `654321`), pola bergantian (`121212`), dan daftar PIN terpopuler (blocklist kecil dalam `res/raw`) |
| Field input | Tipe password, tanpa autofill, `IME_FLAG_NO_PERSONALIZED_LEARNING`, tidak masuk log |
| Memori | `CharArray`/`ByteArray`, diisi nol (`fill(0)`) setelah dipakai |

## 8. Hukuman setelah PIN salah (`PinThrottle`)

| Gagal ke- | Tunggu |
|-----------|--------|
| 1–4 | tidak ada |
| 5 | 30 detik |
| 6 | 1 menit |
| 7 | 2 menit |
| 8 | 4 menit |
| 9 | 8 menit |
| 10 | 16 menit |
| 11 | 32 menit |
| ≥ 12 | 60 menit (batas atas) |

Rumus: `tunggu = min(30 detik × 2^(n − 5), 60 menit)` untuk `n ≥ 5`.

- Waktu mulai hukuman disimpan dua kali: `lockUntilElapsed` (jam sejak boot) dan `lockUntilWall` (jam dinding). Hukuman dianggap berlaku bila **salah satu** menyatakan belum selesai → memutar jam tidak membantu.
- Hitungan disimpan permanen; berhasil membuka → hitungan jadi 0.
- **Tidak ada** penghapusan data otomatis setelah N gagal (terlalu berbahaya bagi pemilik yang sah).

## 9. Mesin status kunci (`AppLockState`)

```kotlin
sealed interface AppLockState {
    data object Booting : AppLockState                       // sedang membaca preferensi
    data object NeedsOnboarding : AppLockState               // belum pernah diatur
    data class Locked(val lockedUntilMillis: Long?, val attemptsFailed: Int) : AppLockState
    data class Unlocked(val scope: UnlockedScope) : AppLockState
    data class Fatal(val reason: FatalReason) : AppLockState // KEYSTORE_HILANG, DB_RUSAK
}
```

```
                 ┌───────────────┐   onboardingDone=false   ┌─────────────────┐
   start ──────► │    Booting    │ ────────────────────────►│ NeedsOnboarding │
                 └──────┬────────┘                          └────────┬────────┘
        pinEnabled=true │  pinEnabled=false                          │ InitializeApp selesai
                        │  (buka otomatis)                           ▼
                 ┌──────▼───────┐  PIN benar / buka sukses   ┌────────────────┐
                 │    Locked    │ ──────────────────────────►│    Unlocked    │
                 └──────▲───────┘                            └───────┬────────┘
                        │       lockNow() / auto-lock                 │
                        └─────────────────────────────────────────────┘

   dari Booting/Locked  ──(Keystore hilang / DB tidak bisa dibuka)──►  Fatal
```

| Kejadian | Dari | Ke | Efek samping |
|----------|------|----|--------------|
| Aplikasi mulai | – | `Booting` | Baca DataStore |
| Belum onboarding | `Booting` | `NeedsOnboarding` | |
| PIN aktif | `Booting` | `Locked` | |
| PIN tidak aktif | `Booting` | `Unlocked` | Buka otomatis via Keystore |
| PIN benar | `Locked` | `Unlocked` | Buka DB, buat `UnlockedScope` |
| PIN salah | `Locked` | `Locked` | Tambah hitungan, set hukuman |
| `lockNow()` atau batas waktu lewat | `Unlocked` | `Locked` | **Urutan:** ubah state → UI membuang `MainScaffold` → `scope.close()` → nolkan DEK |
| Reset | semua | `NeedsOnboarding` | Hapus semua |
| Kunci hilang / DB rusak | `Booting`/`Locked` | `Fatal` | Tawarkan Restore atau Reset |

### Kunci otomatis
- Pasang pengamat `ProcessLifecycleOwner`.
- `ON_STOP`: catat `elapsedRealtime`. Jika `autoLockMinutes == 0` langsung `lockNow()`.
- `ON_START`: jika `elapsedRealtime − stopTime ≥ autoLockMinutes` → `lockNow()`.
- Jika proses dimatikan sistem, saat dibuka kembali (cold start) aplikasi selalu mulai dari `Locked` bila PIN aktif — DEK memang tidak pernah ada di disk.
- Batas pilihan: segera, 1, 5, 15 menit; bawaan 1 menit.

### Perlindungan layar
Saat `pinEnabled = true`, jendela diberi `FLAG_SECURE` (mencegah tangkapan layar dan pratinjau di Recent Apps).

## 10. Manifest dan konfigurasi wajib

```xml
<application
    android:allowBackup="false"
    android:dataExtractionRules="@xml/data_extraction_rules"
    android:enableOnBackInvokedCallback="true"
    android:usesCleartextTraffic="false"
    ... >
```

```xml
<!-- res/xml/data_extraction_rules.xml : keluarkan SEMUA dari cloud backup dan transfer perangkat -->
<data-extraction-rules>
  <cloud-backup>
    <exclude domain="root"/><exclude domain="file"/><exclude domain="database"/>
    <exclude domain="sharedpref"/><exclude domain="external"/>
  </cloud-backup>
  <device-transfer>
    <exclude domain="root"/><exclude domain="file"/><exclude domain="database"/>
    <exclude domain="sharedpref"/><exclude domain="external"/>
  </device-transfer>
</data-extraction-rules>
```

Izin: hanya `INTERNET`. Build rilis: R8 aktif, `debuggable=false`.

## 11. Hal yang DILARANG

1. Menulis DEK, PIN, `S`, `P`, atau `KEK` ke log, berkas, `SavedStateHandle`, `Bundle`, crash report, atau `toString()`.
2. Memakai `String` untuk menyimpan PIN lebih lama dari yang perlu.
3. Memakai kembali IV GCM dengan kunci yang sama.
4. Menulis algoritma kripto sendiri; pakai `javax.crypto`, Tink, dan pustaka Argon2id yang dipilih.
5. Membuat `AppDatabase` atau Repository sebelum state `Unlocked`.
6. Menambahkan "PIN cadangan", "pertanyaan keamanan", atau jalan belakang apa pun.
7. Mengirim PIN atau DEK ke jaringan.

## 12. Hal yang harus diverifikasi di spike M0 🔎

| # | Pertanyaan | Jika gagal |
|---|-----------|------------|
| 1 | SQLCipher + Room + KSP + AGP 9 membangun dan membuka DB? | Catat versi pustaka yang berhasil; jika benar-benar buntu, naikkan ke keputusan baru (ADR) |
| 2 | Kunci mentah `x'<64 hex>'` diterima `SupportOpenHelperFactory` tanpa KDF tambahan? | Pakai passphrase heksa biasa dan terima KDF internal SQLCipher |
| 3 | Pustaka Argon2id mana yang lolos (ukuran APK, 16 KB page, kecepatan)? | Cadangan PBKDF2 ≥ 600.000 iterasi (`kdfId = 2`) |
| 4 | HMAC Keystore bekerja di perangkat nyata dan emulator? StrongBox? | Jatuh ke TEE/software-backed, catat di dokumen |
| 5 | `NavHost` jalan dengan `ViewModelStoreOwner` buatan sendiri? | Alternatif: satu `NavController` dibuat di dalam cabang `Unlocked` + `clear()` manual |
| 6 | `SupportOpenHelperFactory` punya opsi `clearPassphrase` untuk membersihkan passphrase? | Nolkan sendiri array sumbernya |

## 13. Tes wajib

- Bungkus → buka W dengan PIN yang benar menghasilkan DEK yang sama.
- PIN salah → ditolak; hitungan gagal naik; hukuman sesuai tabel.
- **Dua faktor wajib:** `S` saja atau `P` saja tidak membuka W.
- Mengubah satu bit pada header W → pembukaan gagal.
- Ubah PIN: DEK tetap sama; W berubah; PIN lama tidak berlaku.
- `PinPolicy` menolak `000000`, `123456`, `121212`, dan menerima `739204`.
- Setelah `lockNow()`, `scope.database.isOpen == false` dan array DEK berisi nol.
- Hukuman tetap berlaku setelah proses dimulai ulang.
- Berkas database mentah tidak mengandung string polos.
- Vektor uji resmi Argon2id dan HKDF lolos.
