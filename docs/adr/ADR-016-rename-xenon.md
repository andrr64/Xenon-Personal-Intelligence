# ADR-016: Identitas proyek — Rename ke Xenon, `com.andreas.xenon`

**Status:** Accepted
**Tanggal:** 2026-10-29
**Pemutus:** Derza Andreas

## Context
Aplikasi semula bernama **Smart Money** dengan paket `com.andreas.smartmoney` dan telah berjalan hingga versi `1.6.2` (versionCode 30). Pemilik memutuskan melakukan revamp total identitas aplikasi menjadi **Xenon**.

## Decision
| Item | Nilai Lama | Nilai Baru |
|---|---|---|
| Nama tampilan (`app_name`) | Smart Money | **Xenon** |
| `rootProject.name` | SmartMoney | **Xenon** |
| `namespace` | `com.andreas.smartmoney` | **`com.andreas.xenon`** |
| `applicationId` | `com.andreas.smartmoney` | **`com.andreas.xenon`** |
| Direktori paket Kotlin | `app/src/*/java/com/andreas/smartmoney/` | **`app/src/*/java/com/andreas/xenon/`** |
| Kelas aplikasi | `SmartMoneyApp` | **`XenonApp`** |
| Tema Compose | `SmartMoneyTheme`, `SmartMoneyTypography`, `SmartMoneyShapes` | **`XenonTheme`, `XenonTypography`, `XenonShapes`** |
| Tema XML | `Theme.SmartMoney` / `.Main` | **`Theme.Xenon` / `.Main`** |
| Repo rilis publik | `andrr64/smart-money-releases` | **`andrr64/xenon-releases`** |
| Format APK | `smart-money-X.Y.Z.apk` | **`xenon-X.Y.Z.apk`** |

### Yang Sengaja Dipertahankan (Legacy Compatibility)
Agar data persisten dan berkas cadangan dari Smart Money tetap bisa dibuka dan di-restore pada Xenon:
1. Format cadangan: `FORMAT = "smartmoney-backup"`.
2. Ekstensi cadangan: `.smbk`.
3. Salt & info derivasi kunci kripto: `"smartmoney/kek/v1/$kdfId"` dan `"smartmoney/pepper/v1"`, alias `sm_pepper_v1`.
4. Nama database Room: `smartmoney.db`.
5. DataStore Preferences: `smartmoney_prefs`.

## Consequences
- Perubahan `applicationId` berarti OS Android menganggap Xenon sebagai aplikasi yang berbeda dari Smart Money. Pembaruan in-place (in-app update langsung menimpa data aplikasi lama) tidak terjadi otomatis.
- Migrasi data pengguna lama dilakukan melalui ekspor berkas cadangan terenkripsi (`.smbk`) dari Smart Money, kemudian di-restore ke dalam Xenon.
- Repositori rilis APK publik diarahkan ke `andrr64/xenon-releases`.
