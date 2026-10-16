# Smart Money — Baca Ini Dulu

> Mulai dari sini. Dokumen ini adalah **pintu masuk** ke seluruh dokumentasi arsitektur.
> Ditulis supaya mudah dipahami pemula, dan cukup tepat agar bisa diikuti asisten kode (AI) tanpa menebak-nebak.

## 1. Apa itu Smart Money? (3 kalimat)

Smart Money adalah aplikasi Android untuk mencatat uang masuk dan uang keluar, dan melihat berapa total kekayaan kita.
Semua data disimpan **di ponsel sendiri** dalam brankas terenkripsi, tidak ada server.
Pengguna juga bisa menyimpan API key AI (Gemini, OpenAI, Claude, OpenRouter), menguji koneksinya, dan memakai tab Chat untuk mencatat transaksi atau melihat ringkasan dengan bahasa sehari-hari ([08](08-asisten-ai.md)).

## 2. Peta dokumen

| Kamu ingin tahu... | Baca | Waktu baca |
|--------------------|------|-----------|
| Gambaran umum, lapisan kode, alur data | [01-gambaran-besar.md](01-gambaran-besar.md) | 15 menit |
| Tabel database, rumus saldo, query | [02-data-dan-database.md](02-data-dan-database.md) | 20 menit |
| PIN, enkripsi, kunci, kunci otomatis | [03-keamanan-dan-enkripsi.md](03-keamanan-dan-enkripsi.md) | 25 menit |
| Backup dan restore | [04-backup-restore.md](04-backup-restore.md) | 15 menit |
| API key AI, tombol Tes, pindah key otomatis | [05-ai-dan-failover.md](05-ai-dan-failover.md) | 20 menit |
| Layar, navigasi, state, grafik, tema | [06-ui-navigasi-state.md](06-ui-navigasi-state.md) | 20 menit |
| Asisten AI: perintah suara, registry fungsi, konfirmasi, privasi | [08-asisten-ai.md](08-asisten-ai.md) | 15 menit |
| Urutan mengerjakan, checklist, jebakan | [07-panduan-implementasi.md](07-panduan-implementasi.md) | 15 menit |
| **Kenapa** sebuah keputusan diambil | [../adr/](../adr/) (ADR-001 s.d. ADR-011) | 3 menit per ADR |
| Rencana awal dan daftar pertanyaan | [../smart-money-system-design.md](../smart-money-system-design.md) | 30 menit |

**Jalur cepat:** baru pertama kali? Baca bagian 1–4 di file ini, lalu `01`, lalu `07`. Sisanya dibuka saat dibutuhkan.

## 3. Gambaran satu halaman

```
┌────────────────────────────── PONSEL PENGGUNA ──────────────────────────────┐
│                                                                              │
│   LAYAR (Compose)  ──►  VIEWMODEL  ──►  REPOSITORY  ──►  DATABASE terenkripsi │
│   yang dilihat          otak layar      pintu ke data     (SQLite + SQLCipher)│
│   pengguna                                                      ▲            │
│        ▲                                                        │ dibuka oleh │
│        │                                              KUNCI (DEK) di memori  │
│        │                                                        ▲            │
│   LAYAR KUNCI  ──► PIN ──► Argon2id ─┐                          │            │
│                                       ├─► KEK ──► buka W ───────┘            │
│                  Keystore (chip) ─────┘      (kunci DEK yang dibungkus)       │
│                                                                              │
│   AI (opsional) ──► kartu API key ──► internet ──► Gemini/OpenAI/Claude/OR   │
└──────────────────────────────────────────────────────────────────────────────┘
          Tidak ada server milik kita. Data tidak keluar kecuali kamu menekan Backup atau Tes AI, atau menyalakan izin AI di Chat (ADR-014).
```

Analogi rumah:
- **Database** = brankas berisi buku catatan keuangan.
- **DEK** = kunci brankas. Kunci ini tidak pernah disimpan telanjang; ia disimpan di dalam kotak kecil (`W`).
- **Kotak `W`** hanya terbuka dengan **dua kunci sekaligus**: PIN di kepala kita, dan kunci chip (Keystore) di dalam ponsel.
- **Kunci otomatis**: kalau aplikasi ditinggal, brankas ditutup dan kunci DEK dihapus dari memori.

## 4. Tujuh aturan emas

1. **Uang adalah bilangan bulat.** Selalu `Long` dalam satuan terkecil (rupiah). Tidak pernah `Double` atau `Float`.
2. **Saldo tidak disimpan, saldo dihitung.** Saldo = saldo awal + semua transaksi. Tidak ada kolom `balance`.
3. **Lapisan hanya boleh menunjuk ke bawah.** UI → Domain ← Data. Domain tidak tahu Android, Room, atau internet.
4. **Rahasia tidak boleh bocor.** PIN, DEK, dan API key tidak boleh masuk log, URL, pesan error, atau `toString()`.
5. **Database tidak boleh disentuh saat terkunci.** Layar utama hanya ada di layar kalau aplikasi sedang terbuka kuncinya.
6. **Tidak ada `fallbackToDestructiveMigration()`.** Data keuangan tidak boleh hilang diam-diam.
7. **Jangan menebak API pustaka.** Bagian yang bertanda 🔎 **VERIFIKASI** wajib dicek ke dokumentasi resmi sebelum dikode.

## 5. Kalau kamu AI / asisten kode: cara memakai dokumen ini

1. **Nama di dokumen = nama di kode.** Gunakan persis nama kelas, file, tabel, dan kolom yang tertulis. Jangan mengganti nama.
2. **Kalau dua dokumen berbeda**, yang menang berurutan: ADR → dokumen `00`–`07` → `smart-money-system-design.md`.
3. **Kerjakan menurut urutan milestone** di `07`. Jangan loncat ke fitur AI sebelum database dan enkripsi jadi.
4. **Area keamanan dan uang: jangan berimprovisasi.** Kalau langkah tidak jelas, berhenti dan tanyakan.
5. **Tanda 🔎 VERIFIKASI** artinya: detail API bisa berubah; baca dokumentasi resmi versi terbaru, jangan mengandalkan ingatan.
6. **Setiap fungsi yang menyentuh uang atau kunci wajib punya unit test** sebelum dianggap selesai.
7. Paket dasar: `com.andreas.smartmoney`. Lokasi kode: `app/src/main/java/com/andreas/smartmoney/`.

## 6. Glosarium (kamus kecil)

| Istilah | Arti paling sederhana |
|---------|-----------------------|
| **Android Keystore** | Chip/area aman di ponsel yang menyimpan kunci dan **tidak mau menyerahkan kuncinya**, hanya mau melakukan perhitungan |
| **ADR** | *Architecture Decision Record*: catatan satu keputusan penting, kenapa dipilih, dan apa gantinya |
| **AEAD** | Enkripsi yang sekaligus menjamin data **tidak diubah** orang lain (contoh: AES-GCM) |
| **AES-256** | Algoritma enkripsi standar dengan kunci 256-bit |
| **Argon2id** | "Penggiling" PIN menjadi kunci. Sengaja lambat dan butuh banyak memori supaya sulit ditebak massal |
| **Base URL** | Alamat dasar server AI. Kosong = pakai alamat resmi provider |
| **Composable** | Fungsi Kotlin yang menggambar sebagian layar (Jetpack Compose) |
| **Cooldown** | Masa "istirahat" sebuah API key setelah kena limit, sebelum dipakai lagi |
| **DAO** | Kelas Room berisi daftar perintah SQL |
| **DEK** | *Data Encryption Key*: kunci acak 256-bit yang membuka database |
| **Failover** | Otomatis pindah ke cadangan (API key berikutnya) ketika yang utama gagal |
| **Flow** | Aliran data Kotlin yang mengirim nilai baru setiap data berubah |
| **GCM** | Mode AES yang menghasilkan "segel" (tag). Segel rusak = data salah atau diubah |
| **HKDF** | Alat untuk mencampur beberapa rahasia menjadi satu kunci rapi |
| **KDF** | *Key Derivation Function*: mengubah PIN menjadi kunci |
| **KEK** | *Key Encryption Key*: kunci yang dipakai untuk membungkus DEK |
| **Minor unit** | Satuan terkecil uang. Rupiah tidak memakai sen, jadi Rp 1 = 1 |
| **Pepper** | Rahasia tambahan yang hanya ada di perangkat (dihitung oleh Keystore), dicampur ke KEK |
| **PIN** | Angka rahasia buatan pengguna untuk membuka aplikasi |
| **Repository** | Kelas "pintu" untuk membaca/menulis data; menyembunyikan asal data |
| **Room** | Pustaka resmi Android untuk memakai SQLite dengan mudah |
| **SQLCipher** | SQLite yang mengenkripsi seluruh berkas database |
| **StateFlow** | Flow yang selalu menyimpan nilai terakhir; dipakai ViewModel untuk memberi state ke layar |
| **Throttling** | Hukuman waktu tunggu setelah PIN salah berulang |
| **UDF** | *Unidirectional Data Flow*: data turun ke layar, aksi naik ke ViewModel, tidak ada jalur lain |
| **UiState** | Satu objek yang berisi semua yang dibutuhkan sebuah layar untuk tampil |
| **Use case** | Satu aksi bisnis yang punya aturan (mis. simpan transaksi dengan validasi) |
| **ViewModel** | Penyimpan state layar; tetap hidup saat layar diputar |
| **W** | Kotak kecil berisi DEK yang sudah dibungkus (disimpan di ponsel) |

## 7. Status dokumen

| Item | Nilai |
|------|-------|
| Versi aplikasi saat ini | 0.2.0 (skema database versi 2) |
| Tanggal | 2026-10-14 |
| Pemilik | Derza Andreas |
| Status | **Diusulkan**. Beberapa keputusan menunggu hasil *spike* M0 (lihat ADR-002, ADR-003) |
