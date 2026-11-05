# Cek pembaruan

> Dokumen ini menjelaskan fitur cek pembaruan dan cara rilisnya. Baca ini sebelum mengubah `GitHubReleaseClient`, alur rilis, atau repositori rilis. Cara versi dan langkah rilis umum ada di [versioning.md](versioning.md).

## 1. Ringkasan

Layar **Pengaturan › Tentang** punya bagian **Pembaruan**. Pengecekan hanya terjadi saat pengguna menekan **Cek pembaruan**. Tidak ada pengecekan otomatis saat aplikasi dibuka.

- Kalau versinya sama atau lebih lama: "Aplikasi sudah versi terbaru."
- Kalau ada versi lebih baru: nomor versi tersedia, catatan rilis, dan tombol **Unduh**.
- Kalau gagal (jaringan, status non-2xx termasuk 404, atau balasan tidak bisa dibaca): "Gagal memeriksa pembaruan" dengan tombol coba lagi.

## 2. Dua repositori (penting)

| Repositori | Visibilitas | Isi | Dipakai untuk |
|------------|-------------|-----|----------------|
| `andrr64/xenon` | **private** | Source code, dokumen, tag `vX.Y.Z`, branch `release/X.Y.Z` | Kode dan pengembangan |
| `andrr64/Xenon-Personal-Intelligence` | **publik** | Hanya rilis: APK `xenon-X.Y.Z.apk` dan catatan rilis | Sumber pembaruan aplikasi |

Aplikasi membaca **hanya** `andrr64/Xenon-Personal-Intelligence`. Endpoint-nya bisa diakses tanpa login. Repositori privat tidak bisa dibaca oleh aplikasi di HP, karena aplikasi tidak punya token GitHub dan tidak boleh punya.

Akibatnya: kalau repositori rilis diprivatkan atau rilisnya tidak dipublikasikan, aplikasi akan menampilkan "Gagal memeriksa pembaruan", bukan "sudah terbaru".

## 3. Cara kerja teknis

Lokasi kode:

| Lapisan | Berkas | Isi |
|---------|--------|-----|
| domain/model | `UpdateModels.kt` | `ReleaseInfo` (versi, catatan, `pageUrl`, `apkUrl`, `downloadUrl`) |
| domain/repository | `UpdateRepository.kt` | Kontrak `latestRelease(): ReleaseInfo`, melempar `IOException` bila gagal |
| domain/usecase | `UpdateRules.kt` | `versionOf` (membuang `v`), `isNewer` (per angka) |
| data/update | `GitHubReleaseClient.kt` | GET `releases/latest`, memilih APK pertama, membaca `tag_name`, `body`, `html_url`, `assets` |
| di | `AppContainer.kt` | Properti `updates` di tingkat aplikasi (tidak perlu data terbuka) |
| feature/about | `UpdateViewModel.kt` | Keadaan `UpdateUi` (Idle, Checking, UpToDate, Failed, Available) |
| feature/about | `UpdateSection.kt` | Tampilan bagian Pembaruan dan tombol Unduh |
| feature/about | `ReleaseNotes.kt` | `releaseNotesText`: renderer Markdown sederhana |
| feature/about | `AboutScreen.kt` | Menampilkan `UpdateSection`, dipasang di `navigation/HomeRoutes.kt` |

Aturan perbandingan:
- Yang dibandingkan adalah **`versionName`** (mis. `1.4.0`), per angka. `1.10.0` lebih baru dari `1.9.0`.
- `versionCode` **tidak** dibandingkan.
- Versi yang tidak bisa dibaca (mis. `1.4.0-beta`) dianggap **tidak lebih baru**.
- Tag `v1.4.0` diubah jadi `1.4.0` sebelum dibandingkan.

Aset dan unduhan:
- Aset pertama yang namanya berakhiran `.apk` (tanpa memandang huruf besar) dipakai sebagai `apkUrl`.
- Kalau tidak ada APK, tombol Unduh membuka `html_url` (halaman rilis).
- Unduhan dibuka di **browser** lewat `LocalUriHandler`. Aplikasi **tidak** mengunduh atau memasang APK sendiri. Tidak ada izin `REQUEST_INSTALL_PACKAGES` dan tidak ada FileProvider untuk APK. Pemasangan dilakukan pengguna lewat berkas unduhan dan konfirmasi Android.

Catatan rilis:
- `releaseNotesText` merender: judul `#`, tebal `**...**`, kode `` `...` ``, tautan `[teks](url)` (yang tampil hanya teksnya), dan daftar `-` atau `*` (ditampilkan sebagai `•`).
- Tidak didukung: gambar, tabel, daftar bertingkat, dan huruf miring. Bentuk ini tidak akan tampil dengan benar, jadi hindari di catatan rilis.
- Pustaka Markdown sengaja tidak ditambahkan, supaya tidak menambah dependensi.

## 4. Prosedur rilis (wajib dua langkah)

Rilis aplikasi **harus** dipublikasikan ke **dua** tempat:

1. Di repositori privat: langkah biasa di [versioning.md](versioning.md) (branch `release/X.Y.Z`, tag `vX.Y.Z`, build APK, cek sertifikat, PR ke master).
2. Di repositori publik `andrr64/Xenon-Personal-Intelligence`, sebagai rilis **biasa** (bukan pra-rilis):

   ```bash
   gh release create vX.Y.Z xenon-X.Y.Z.apk --repo andrr64/Xenon-Personal-Intelligence --title "Xenon X.Y.Z" --notes-file catatan-X.Y.Z.md
   ```

   Jangan pakai `--target release/X.Y.Z`. Branch itu ada di repositori privat, bukan di repositori publik. Cukup biarkan default branch repositori publik.

Setelah rilis publik dibuat, verifikasi tanpa login:

```bash
curl -s https://api.github.com/repos/andrr64/Xenon-Personal-Intelligence/releases/latest
```

Balasannya harus berstatus 200 dengan `tag_name` yang benar dan aset `.apk`.

Catatan:
- Pra-rilis tidak dibaca endpoint `latest`. Jangan tandai rilis publik sebagai pra-rilis, kecuali memang tidak ingin pengguna melihatnya.
- Catatan rilis di repositori publik boleh memakai Markdown GitHub biasa. Aplikasi merendernya dengan batasan di atas.
- Rilis lama (v0.x sampai v1.3.1) masih hanya ada di repositori privat. Pengecekan pembaruan hanya melihat rilis terbaru.

## 5. Batasan yang sudah diketahui

- **Batas laju GitHub tanpa login**: sekitar 60 permintaan per jam per IP. Biasanya cukup untuk pengecekan manual, tetapi kalau pengecekan dibuat otomatis, pertimbangkan ulang.
- **Pengecekan manual saja**: tidak ada pemberitahuan di latar belakang.
- **Tidak ada verifikasi tanda tangan di aplikasi**: Android sendiri menolak pemasangan APK dengan sertifikat berbeda. Sertifikat rilis saat ini `CN=Smart Money Release, O=andrr64, C=ID`, SHA-256 `b6ff2f7a056363c945020810ceaf09276fa8e571eb94e03bcb95ca806c4f08bd`.
- **Unduhan dan pemasangan** belum diuji sampai selesai di emulator. Yang sudah diuji: layar, status, dan tautan Unduh membuka Chrome.

## 6. Cara menguji

Tes otomatis:
- `UpdateRulesTest`: perbandingan versi dan tag.
- `GitHubReleaseClientTest`: parsing rilis, APK, halaman rilis, 404, status 500, dan JSON rusak (MockWebServer).
- `ReleaseNotesTest`: renderer catatan.

Uji manual di emulator untuk jalur "versi baru tersedia":
1. Ubah sementara `versionName` di `app/build.gradle.kts` menjadi `1.3.0`. **Jangan di-commit.**
2. `.\gradlew.bat :app:assembleDebug`, lalu pasang dengan `adb install -r`.
3. Buka Pengaturan › Tentang › Cek pembaruan. Harus tampil "Versi 1.4.0 tersedia" dengan catatan yang dirender.
4. Kembalikan `versionName` ke versi yang benar dan pastikan `git diff` untuk berkas itu kosong sebelum commit.

## 7. Keputusan yang sudah diambil

| Tanggal | Keputusan | Alasan |
|---------|-----------|--------|
| 2026-10-25 | Pengecekan hanya lewat tombol, tidak otomatis | Pilihan pemilik |
| 2026-10-25 | Unduhan dibuka di browser, tanpa pemasangan di dalam aplikasi | Pilihan pemilik; menghindari izin pemasangan dan FileProvider baru |
| 2026-10-25 | Rilis dipisah ke repositori publik, source tetap private | Pilihan pemilik. Repositori utama private membuat endpoint tidak bisa dibaca tanpa login |
| 2026-10-25 | Catatan dirender dengan renderer sederhana, tanpa library | Pilihan pemilik untuk tampilan; menghindari dependensi baru |
| 2026-10-25 | 404 dilaporkan sebagai galat, bukan "sudah terbaru" | Hasil temuan saat uji: repositori privat membalas 404 tanpa login |

## 8. Yang tidak boleh dilakukan

- **Jangan** mengarahkan `GitHubReleaseClient` ke `andrr64/xenon` (privat). Itu akan membuat pengecekan selalu gagal.
- **Jangan** menyimpan token GitHub di aplikasi. Token dalam APK bisa dibongkar siapa pun.
- **Jangan** mengubah 404 atau galat menjadi "sudah terbaru". Itu menyembunyikan masalah.
- **Jangan** menambahkan izin pemasangan paket atau unduhan di dalam aplikasi tanpa keputusan pemilik. Ini mengubah cara kerja dan kepercayaan pengguna.
- **Jangan** mengandalkan `versionCode` untuk perbandingan di sini. Logika yang ada hanya memakai `versionName`.
