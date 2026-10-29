# ADR-011: Identitas proyek — Smart Money, `com.andreas.smartmoney`

**Status:** Superseded by [ADR-016](ADR-016-rename-xenon.md)
**Tanggal:** 2026-10-14
**Pemutus:** Derza Andreas

## Context
Proyek hasil template memiliki nama tidak konsisten: folder `my-money`, `rootProject.name = "Dumfuck"`, namespace/applicationId `com.andreas.experimental.dumfuck`, tema `Theme.Dumfuck`. `applicationId` tidak bisa diubah setelah aplikasi terbit di Play Store. Pemilik memilih paket `com.andreas.smartmoney`.

## Decision
| Item | Nilai |
|------|-------|
| Nama tampilan | **Smart Money** (`app_name`) |
| `rootProject.name` | `SmartMoney` |
| `namespace` dan `applicationId` | `com.andreas.smartmoney` |
| Direktori paket | `app/src/main/java/com/andreas/smartmoney/` |
| Tema XML | `Theme.SmartMoney` (hanya tema window tanpa action bar) |
| Versi | `versionName = "0.1.2"`, `versionCode = 3` (dibaca lewat `BuildConfig.VERSION_NAME`) |
| Skema database | Room `version = 1` (`app/schemas/.../1.json`) |
| Pembuat (About) | Derza Andreas |

Perubahan ini dikerjakan di **M0**, sebelum ada kode fitur dan sebelum rilis.

## Options Considered

### Opsi A: Ganti sekarang (dipilih)
**Pro:** murah saat kode masih berupa template; mencegah identitas "Dumfuck" terbawa ke rilis. **Kontra:** harus memindah direktori dan memperbarui `AndroidManifest`, tes template, dan `CLAUDE.md`.

### Opsi B: Tunda sampai menjelang rilis
**Kontra:** lebih mahal (banyak berkas), berisiko terlupa; applicationId tak bisa diubah setelah terbit.

## Trade-off Analysis
Biaya hari ini hampir nol; biaya nanti tinggi atau mustahil.

## Consequences
- Mudah: nama konsisten di seluruh proyek dan dokumentasi.
- Sulit: Android Studio mungkin menyimpan jejak nama lama (jalankan *Clean* dan sinkron Gradle).
- Catatan: bila ada instalasi lama `com.andreas.experimental.dumfuck` di perangkat uji, itu aplikasi berbeda; hapus manual.

## Action Items
1. [ ] Ubah `settings.gradle.kts`, `app/build.gradle.kts`, `AndroidManifest.xml`, `strings.xml`, `themes.xml`.
2. [ ] Pindahkan paket Kotlin (main, test, androidTest) ke `com/andreas/smartmoney`.
3. [ ] Perbarui `CLAUDE.md` (bagian "Status proyek" dan contoh perintah test).
4. [ ] `.\gradlew.bat clean :app:assembleDebug` hijau.
