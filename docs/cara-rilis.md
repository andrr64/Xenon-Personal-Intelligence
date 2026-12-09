# Cara rilis Xenon

> Panduan langkah demi langkah untuk membuat rilis. Aturan versinya ada di [versioning.md](versioning.md). Cara kerja cek pembaruan di aplikasi ada di [update-check.md](update-check.md). Ikuti urutannya; jangan lewati langkah.

Setiap rilis dibuat di **dua repositori**:

| Repositori | Visibilitas | Untuk apa |
|------------|-------------|-----------|
| `andrr64/xenon` | privat | Source code, branch `release/X.Y.Z`, tag `vX.Y.Z` |
| `andrr64/Xenon-Personal-Intelligence` | **publik** | APK dan catatan rilis. Aplikasi membaca dari sini untuk cek pembaruan |

Repositori publik harus tetap publik. Kalau diprivatkan, cek pembaruan di aplikasi berhenti bekerja dan menampilkan "Gagal memeriksa pembaruan".

## 0. Sebelum mulai

- `master` sudah sinkron dengan `origin/master`, dan tidak ada PR fitur yang masih terbuka dan belum di-merge.
- Tentukan versi dengan aturan di [versioning.md](versioning.md) bagian 2:
  - **MINOR** (1.5.0 ke 1.6.0): ada fitur baru yang tidak memutus data atau cadangan.
  - **PATCH** (1.6.0 ke 1.6.1): hanya perbaikan bug atau penyempurnaan kecil.
  - Naik `versionCode` selalu +1 dari rilis sebelumnya.
- Cek versi terakhir yang sudah dirilis: `git tag --list "v*" --sort=-v:refname | head -3`.

## 1. Branch dan versi

```bash
git checkout master
git pull origin master
git checkout -b release/X.Y.Z
```

Ubah `versionCode` dan `versionName` di `app/build.gradle.kts`. Lalu perbarui:
- Status proyek di `CLAUDE.md` (versi, `versionCode`, dan tag terakhir).
- Tabel versi di `docs/versioning.md` (bagian 1).

## 2. Tes dan build

Jalankan semua ini. Semuanya harus lulus sebelum lanjut.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Tes instrumented di emulator:

```powershell
.\scripts\test-avd.ps1
```

Catatan: tes instrumented menghapus data aplikasi di emulator. Itu wajar, tetapi uji manual setelahnya perlu setup ulang.

Periksa hasilnya dari XML, bukan dari teks "BUILD SUCCESSFUL" saja. Output yang tampak sukses bisa berasal dari run sebelumnya jika task tes tidak jalan.

## 3. Commit dan tag

```bash
git add app/build.gradle.kts CLAUDE.md docs/
git commit -m "Naikkan versi ke X.Y.Z (versionCode N)"
git tag vX.Y.Z
```

Pastikan `git status` bersih, dan tidak ada berkas hasil build atau `.superpowers/` yang ikut ter-commit.

## 4. APK dan cek sertifikat

APK rilis ada di `app/build/outputs/apk/release/app-release.apk`. Beri nama `xenon-X.Y.Z.apk`.

Cek sertifikatnya:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\37.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-release.apk
```

Harus muncul `CN=Smart Money Release, O=andrr64, C=ID` dengan SHA-256 `b6ff2f7a056363c945020810ceaf09276fa8e571eb94e03bcb95ca806c4f08bd`. Kalau tidak sama, berhenti. Pengguna tidak bisa menimpa aplikasi dengan sertifikat berbeda.

## 5. Push branch dan tag

```bash
git push -u origin release/X.Y.Z
git push origin vX.Y.Z
```

## 6. Catatan rilis

Tulis `catatan-X.Y.Z.md` (di luar repo, misalnya di scratchpad). Format:

```
Rilis (versionCode N, skema database versi M). Unduh APK `xenon-X.Y.Z.apk` di bawah, lalu pasang.

**Catatan instalasi**
- Sertifikat sama dengan rilis sebelumnya (SHA-256 `b6ff2f7a…`), jadi pembaruan bisa langsung menimpa versi sebelumnya.
- Skema database versi M (berubah atau tidak). Format cadangan vN (berubah atau tidak).

**Perubahan**
- Daftar dalam bahasa Indonesia, satu baris per perubahan.
```

Catatan ditampilkan aplikasi dengan renderer sederhana. Yang didukung: judul `#`, tebal `**`, kode `` ` ``, tautan `[teks](url)`, dan daftar `-`. Tabel dan gambar tidak didukung.

## 7. Rilis di repositori privat

Rilis biasa, **bukan pra-rilis**:

```bash
gh release create vX.Y.Z xenon-X.Y.Z.apk --repo andrr64/xenon --target release/X.Y.Z --title "Xenon X.Y.Z" --notes-file catatan-X.Y.Z.md
```

## 8. Rilis di repositori publik

Rilis biasa, **bukan pra-rilis**. **Jangan** pakai `--target`. Branch `release/X.Y.Z` tidak ada di repositori publik.

```bash
gh release create vX.Y.Z xenon-X.Y.Z.apk --repo andrr64/Xenon-Personal-Intelligence --title "Xenon X.Y.Z" --notes-file catatan-X.Y.Z.md
```

## 9. Verifikasi endpoint publik

Ini harus lulus, tanpa login. Aplikasi memakai endpoint yang sama.

```bash
curl -s https://api.github.com/repos/andrr64/Xenon-Personal-Intelligence/releases/latest
```

Balasan harus HTTP 200 dengan `tag_name` yang baru dan aset `xenon-X.Y.Z.apk`. Kalau yang muncul masih versi lama, atau 404, jangan lanjut. Cek dulu apakah repositori publik masih publik.

## 10. PR rilis dan merge

```bash
gh pr create --base master --head release/X.Y.Z --title "Rilis X.Y.Z (versionCode N)" --body "..."
gh pr merge <nomor> --merge
```

Setelah merge, sinkronkan master lokal (`git checkout master && git pull origin master`).

## 11. Setelah rilis

- Pasang APK di HP atau emulator (`Pixel_10_Pro` — lihat langkah generate dan `adb install` rilis di [debug-avd.md](debug-avd.md)), lalu buka Pengaturan › Tentang › Cek pembaruan. Versi yang baru harus tampil sebagai "tersedia" dari versi sebelumnya, dan "sudah versi terbaru" dari versi yang sama.
- Di emulator, cara uji jalur "tersedia" ada di [update-check.md](update-check.md) bagian 6.

## Hal yang pernah salah (jangan diulang)

- `--target release/X.Y.Z` dipakai di repositori publik. Hasilnya gagal, karena branch-nya tidak ada di sana.
- Rilis dibuat sebagai pra-rilis. Endpoint `latest` tidak membacanya, jadi pengguna tidak melihat pembaruan.
- Repositori publik lupa diperbarui. Aplikasi membaca dari repositori publik saja.
- `app/build.gradle.kts` masih berisi versi uji (misalnya 1.3.0 untuk menguji jalur pembaruan) saat commit. Selalu cek `git diff` untuk berkas itu sebelum commit.
- Berkas skema `app/schemas/...` yang di-generate build tidak ter-commit. Cek `git status` sebelum commit.
- Versi dinaikkan tanpa mengikuti aturan. Fitur baru tidak boleh diberi PATCH.
