# ADR-003: Hierarki kunci — Argon2id + pepper Keystore + HKDF

**Status:** Accepted (kriptografi dan parameter sudah diuji; pepper di perangkat fisik dan StrongBox belum, lihat "Hasil spike M0")
**Tanggal:** 2026-10-14 (diperbarui setelah spike M0)
**Pemutus:** Derza Andreas

## Context
Pengguna menginginkan enkripsi AES-256 berbasis PIN. PIN pendek (6 digit = 1 juta kemungkinan) lemah bila kunci hanya diturunkan darinya. Pengguna mendelegasikan keputusan "lebih aman dari arahan awal" kepada arsitek.

## Decision
1. DEK = 32 byte acak (`SecureRandom`), dibuat sekali.
2. DEK dibungkus dalam kotak `W` memakai AES-256-GCM dengan **KEK**.
3. `KEK = HKDF-SHA256(ikm = S ‖ P)` di mana:
   - `S = Argon2id(PIN, salt, m = 64 MiB, t = 3, p = 1)`, pustaka **argon2kt 1.6.0** (native),
   - `P = HMAC-SHA256` oleh kunci **Android Keystore** non-exportable atas `salt ‖ "smartmoney/pepper/v1"` ("pepper").
4. HKDF memakai implementasi sendiri di atas `HmacSHA256` (JCA), diuji dengan RFC 5869. Tidak memakai Bouncy Castle di aplikasi.
5. Tanpa PIN: `ikm = P` saja (data tetap terenkripsi, terbuka otomatis).
6. PIN aplikasi: 6–12 digit atau kata sandi; blocklist PIN umum; throttling bertingkat.
7. Detail format dan algoritma: dokumen `03-keamanan-dan-enkripsi.md`.

## Options Considered

### Opsi A: Argon2id (argon2kt, native) + pepper Keystore + HKDF (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Kompleksitas | Sedang |
| Keamanan | Tinggi untuk ancaman T1–T4; terbatas untuk T5 (root) |
| Kecepatan (diukur) | ≈ 370–700 ms per turunan di emulator x86_64 (target 0,3–0,6 s) |
| Ketergantungan | argon2kt (≈ 0,5 MB per ABI, sudah diverifikasi 16 KB page) |

**Pro:** tanpa perangkat, berkas tak bisa dibuka; tebakan massal mahal; satu pembungkus, mudah diuji; cukup cepat.
**Kontra:** pustaka native tambahan; kalau kunci Keystore hilang (reset pabrik), data hanya bisa dipulihkan dari backup.

### Opsi A2: Argon2id dengan Bouncy Castle (pure Java)
**Pro:** API lengkap (secret, data tambahan), bisa diuji di JVM, tanpa native.
**Kontra:** ±2,1–2,4 detik per turunan pada parameter yang sama, sekitar 5× lebih lambat. Tidak bisa dipakai untuk pengalaman buka kunci. **Dipakai hanya sebagai referensi di tes.**

### Opsi B: PBKDF2 saja
**Pro:** bawaan, tanpa pustaka. **Kontra:** tahan GPU jauh lebih rendah. Tetap menjadi **cadangan** (`kdfId = 2`) bila argon2kt bermasalah di perangkat fisik.

### Opsi C: PBKDF2 + pembungkusan Keystore bertingkat (rancangan awal)
**Pro:** tanpa pustaka tambahan. **Kontra:** dua lapis pembungkus, lebih rumit, KDF lebih lemah — digantikan.

### Opsi D: Kunci terikat kunci layar/biometrik perangkat (`setUserAuthenticationRequired`)
**Pro:** dijaga perangkat keras; terkuat. **Kontra:** data terkunci permanen bila kunci layar dihapus atau biometrik berubah — dijadikan opsi **backlog** ("Mode Maksimum"), bukan bawaan.

## Trade-off Analysis
Kita menerima satu pustaka native tambahan dan kerumitan wajar demi menutup jalur serangan paling realistis (berkas disalin tanpa ponsel). Batas yang tersisa (ponsel di-root + PIN pendek) dinyatakan terbuka kepada pengguna, bukan disembunyikan.

Pilihan argon2kt dibanding Bouncy Castle diambil dari pengukuran di perangkat, bukan dari selera: BC lolos vektor uji tetapi terlalu lambat untuk buka kunci.

## Consequences
- Mudah: ganti/matikan PIN = bungkus ulang W (ditambah satu turunan Argon2id, sekitar 0,5 detik).
- Sulit: tidak ada pemulihan PIN; tes kripto harus teliti; buka kunci memakan ≈ 0,5 detik.
- argon2kt memegang rahasia dalam `ByteBuffer` langsung di sisi native. **Gunakan overload `ByteBuffer`** untuk PIN dan hasil turunan, dan nolkan setelah dipakai. Overload `ByteArray` kurang melindungi rahasia di memori (menurut dokumentasi pustaka).
- Ditinjau ulang bila: argon2kt gagal di perangkat ARM fisik; muncul API Android yang membatasi percobaan di perangkat keras; pengguna meminta biometrik.

## Action Items
1. [x] Spike M0: pilih pustaka Argon2id (ukuran, 16 KB page, kecepatan). Hasil: argon2kt.
2. [~] Spike M0: HMAC Keystore bekerja. Tes ditulis dan lolos di emulator; **belum diuji di perangkat fisik**; StrongBox tidak tersedia di emulator.
3. [ ] Implementasi `KeyVault`, `WrappedKey`, `PinPolicy`, `PinThrottle` di M1, dengan seluruh tes (dokumen 03 §13). Spike ada di `app/src/test/.../spike/` dan `app/src/androidTest/.../spike/`.
4. [ ] Dokumentasikan "melindungi data di ponsel hilang/dicuri" sebagai klaim resmi, bukan lebih.

## Hasil spike M0 (2026-10-14, perangkat: Pixel_8_2 emulator, Android 15 / API 35, x86_64)

| Pemeriksaan | Hasil |
|-------------|-------|
| Argon2id, vektor uji RFC 9106 §5.3 (pustaka referensi BC) | ✅ cocok di JVM |
| HKDF-SHA256 (implementasi sendiri), vektor uji RFC 5869 kasus 1 | ✅ cocok di JVM |
| AES-256-GCM membungkus DEK, menolak data diubah dan AAD salah | ✅ lolos di JVM |
| Dua faktor: PIN saja atau pepper saja tidak membuka DEK | ✅ lolos di JVM |
| argon2kt sama keluarannya dengan Bouncy Castle (m = 8 MiB, t = 2) | ✅ lolos di perangkat |
| Pepper HMAC Keystore: deterministik, tidak bisa diekspor | ✅ lolos di perangkat |
| Jalur penuh PIN → Argon2id + pepper → HKDF → unwrap DEK → buka SQLCipher | ✅ lolos di perangkat |
| PIN salah ditolak dengan tag GCM gagal | ✅ lolos di perangkat |

**Waktu (warm, setelah pemanasan):**

| Operasi | Waktu |
|---------|-------|
| argon2kt, m = 64 MiB, t = 3, p = 1 | 370–500 ms (rata-rata ≈ 440 ms) |
| Bouncy Castle, parameter sama | 2.060–2.410 ms |
| Jalur penuh PIN benar (Argon2id + pepper + HKDF) | 440–690 ms |
| Jalur penuh PIN salah sampai ditolak | ≈ 700 ms |

**Catatan waktu:** run pertama di emulator lebih lambat (Argon2id ±8–22 detik pada AVD lama yang sedang penuh). Angka di atas dari run kedua dan seterusnya, pada AVD baru yang bersih. **Ini emulator x86_64, bukan perangkat fisik ARM.** Angka perangkat sebenarnya perlu diukur lagi.

**Belum diverifikasi (perlu perangkat fisik):**
- `isInsideSecureHardware` pada emulator bernilai `false` (Keystore berbasis perangkat lunak). Di perangkat fisik harus `true` (TEE) agar pepper benar-benar terlindungi.
- StrongBox tidak tersedia di emulator (`StrongBoxUnavailableException`). Di perangkat dengan chip khusus, kunci pepper sebaiknya memakai StrongBox.
