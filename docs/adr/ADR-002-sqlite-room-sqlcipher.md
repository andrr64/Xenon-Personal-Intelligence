# ADR-002: SQLite via Room dengan SQLCipher, selalu terenkripsi

**Status:** Accepted (sudah diuji di emulator; perangkat fisik belum)
**Tanggal:** 2026-10-14
**Pemutus:** Derza Andreas

## Context
Data keuangan butuh query agregasi (jumlah per kuartal, per kategori, saldo), transaksi atomik, dan pembaruan reaktif ke UI. Data sensitif harus terenkripsi di penyimpanan. PIN opsional; enkripsi tidak boleh bergantung pada pengguna menyalakannya.

## Decision
Pakai **SQLite** melalui **Room**, dengan engine **SQLCipher** (`net.zetetic:sqlcipher-android`) lewat `SupportOpenHelperFactory`. Database **selalu terenkripsi sejak instalasi pertama**, memakai kunci acak 256-bit (DEK). PIN hanya mengatur cara DEK dibuka (ADR-003), bukan apakah DB terenkripsi.

## Options Considered

### Opsi A: Room + SQLCipher, selalu terenkripsi (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Kompleksitas | Sedang |
| Keamanan | Tinggi: seluruh berkas AES-256 + HMAC per halaman |
| Kinerja | Overhead ringan |
| Ukuran APK | + ± 3–5 MB per ABI |

**Pro:** SQL penuh (SUM, GROUP BY, indeks) tetap bekerja; menyalakan PIN tidak perlu menulis ulang DB.
**Kontra:** pustaka native; harus cocok dengan AGP 9/KSP dan dukungan 16 KB page; atribusi lisensi.

### Opsi B: Room polos + enkripsi saat backup saja
**Pro:** sederhana. **Kontra:** data diam tidak terlindungi — ditolak.

### Opsi C: Enkripsi per kolom (nominal, catatan)
**Pro:** tanpa pustaka native. **Kontra:** merusak `SUM`, filter, indeks; sangat rumit — ditolak.

### Opsi D: Room polos, lalu mengenkripsi saat PIN dinyalakan
**Pro:** APK lebih kecil bila PIN tidak dipakai. **Kontra:** harus menyalin seluruh DB saat PIN dinyalakan (`sqlcipher_export`), rawan gagal di tengah — ditolak.

## Trade-off Analysis
Kita menukar ukuran APK dan satu pustaka native demi keamanan data diam yang konsisten dan operasi PIN yang murah.

## Consequences
- Mudah: ganti/matikan PIN hanya membungkus ulang satu kunci kecil.
- Sulit: database tidak bisa dibuka sebelum kunci tersedia → perlu `UnlockedScope` (ADR-005); berkas DB tak bisa dipindah ke perangkat lain → perlu Backup (ADR-007).
- Ditinjau ulang bila: SQLCipher tidak kompatibel dengan toolchain; muncul alternatif yang didukung resmi AndroidX.

## Action Items
1. [ ] Spike M0: Room + KSP + SQLCipher membangun dan membuka DB (AGP 9.1.1, Kotlin 2.2.10).
2. [ ] Spike M0: kunci mentah `x'<64 hex>'` diterima tanpa KDF tambahan.
3. [ ] Pastikan versi SQLCipher mendukung 16 KB page.
4. [ ] Tes: berkas DB mentah tidak memuat teks polos.
5. [ ] Tampilkan atribusi lisensi di About.

## Hasil spike M0 (2026-10-14)

| Pemeriksaan | Hasil |
|-------------|-------|
| AGP 9.1.1 + Kotlin 2.2.10 bawaan + KSP 2.3.12 + Room 2.8.5 | ✅ `assembleDebug` berhasil, `kspDebugKotlin` berjalan, DAO di `androidTest` terkompilasi |
| SQLCipher 4.19.1 + `androidx.sqlite` 2.7.0 terpaket di APK | ✅ `libsqlcipher.so` ikut terpaket |
| Enkripsi di disk: berkas mentah tidak berisi teks polos dan tidak punya header SQLite | ✅ lolos di emulator (Pixel_8_2, API 35) |
| Raw key `x'<64 hex>'` terbuka tanpa PBKDF2 | ✅ lolos. Warm: ≈ 116 ms, dibanding ≈ 1.700 ms dengan passphrase biasa (PBKDF2 bawaan SQLCipher) |
| Kunci salah ditolak (`SQLiteNotADatabaseException`) | ✅ lolos |
| Factory dipakai dengan salinan kunci baru setiap buka | ✅ lolos (pola yang dipakai di tes) |
| Ukuran APK debug | 42,4 MB, belum R8 dan belum filter ABI. `libsqlcipher.so` 2,1 MB per ABI x86_64 |
| 16 KB page size | ✅ `zipalign -c -P 16` lolos untuk `libsqlcipher.so` di empat ABI |

**Temuan API yang wajib diikuti:**
- `System.loadLibrary("sqlcipher")` harus dipanggil sebelum database dibuka.
- `SupportOpenHelperFactory` dipasang lewat `openHelperFactory()` pada builder Room.
- **Jangan menolkan array kunci sebelum Room membuka database.** Room membuka database secara lazy dan menyimpan referensi ke array kunci. Urutan penutupan di `UnlockedScope` (ADR-005) sudah benar: tutup database dulu, baru nolkan kunci.
- Berikan salinan kunci baru setiap kali membuka database, karena factory bisa menghapus passphrase setelah dipakai (opsi `clearPassphrase`). Pola ini sudah dipakai di tes dan berhasil.

**Catatan lingkungan:** NDK `28.2.13676358` tidak punya `source.properties`, sehingga strip library native dilewati. Ini hanya peringatan build, tidak menghalangi.
