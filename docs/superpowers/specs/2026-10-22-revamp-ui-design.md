# Revamp UI: mosaik, minimalis, pastel terang, gelap netral

Tanggal: 2026-10-22
Status: disetujui pemilik (2026-10-22). Sudah diterapkan di kode; belum di-commit. Dokumentasi lengkap ada di `docs/design-system.md`.

## 1. Niat

Tampilan sekarang memakai navy sebagai warna utama dan sudut yang terasa terlalu bulat. Pemilik ingin tampilan yang:

- mosaik: ubin yang rapi, bukan tumpukan kartu yang seragam,
- sederhana dan minimalis: garis tipis, tanpa bayangan, ruang kosong yang cukup,
- pastel di mode terang,
- mode gelap yang netral dan tidak memakai pastel, karena pastel di gelap terlihat kacau.

Uji coba visual (mockup di `.superpowers/brainstorm/`) sudah memilih arahnya: terang memakai sage, gelap memakai netral murni varian A, dan badge identitas dibuat netral.

## 2. Tujuan dan bukan tujuan

**Tujuan**
- Warna utama terang diganti dari navy ke sage pastel.
- Mode gelap memakai abu netral tanpa pastel.
- Sudut dan lencana dibuat lebih tegas (tidak bulat penuh).
- Badge identitas (nama bank, dompet, kreditur, jenis) netral, tidak berwarna hijau, supaya tidak tertukar dengan badge pemasukan.
- Beranda memakai tata letak mosaik (lihat §6).
- `docs/design-system.md` diperbarui sesuai keputusan ini, dalam satu perubahan dengan kode.

**Bukan tujuan**
- Tidak mengubah logika, alur, navigasi, atau isi layar.
- Tidak mengubah keluarga huruf dan skala tipografi.
- Tidak mengubah warna uang di mode terang (`income` `#26805F`, `expense` `#C2475F`).
- Tidak mengubah warna kategori dan wallet yang dipilih pengguna (data pengguna).

**Anti-tujuan (kalau terjadi, dianggap gagal)**
- Pastel dipakai di mode gelap.
- Teks putih di atas warna pastel terang (kontras tidak cukup).
- Badge identitas berwarna hijau sehingga mirip badge pemasukan.
- Pil atau tombol berbentuk bulat penuh.
- Warna lepas di layar (`Color(0x...)`) atau angka `.dp` lepas untuk jarak, sesuai `docs/design-system.md`.

## 3. Warna

### 3.1 Terang

Latar dan kartu tidak berubah: `background` `#F5F7FB`, `surfaceContainerLowest` `#FFFFFF`, teks `#1B2433`.

| Peran | Nilai | Catatan |
|-------|-------|---------|
| `primaryContainer` | `#D3E8C9` | Tombol Primary, FAB, kepala kartu saldo (`ledgerHead`), chip terpilih |
| `onPrimaryContainer` | `#1E3A17` | Teks dan ikon di atas `primaryContainer` |
| `primary` | `#3F6B37` | Aksen teks dan ikon di atas latar terang (kontras cukup). Bukan latar tombol |
| `onPrimary` | `#FFFFFF` | |

Keputusan saya: `primary` dibuat lebih pekat dari pastel, karena pastel tidak terbaca sebagai teks di atas putih. Tombol utama memakai `primaryContainer`, bukan `primary`. `ledgerHead` di mode terang memakai `primaryContainer`.

### 3.2 Gelap A (netral murni)

| Peran | Nilai |
|-------|-------|
| `background` dan `surface` | `#0E0F12` |
| `surfaceContainerLowest` (kartu) | `#16181C` |
| `surfaceContainerLow` | `#1A1C20` |
| `surfaceContainer` | `#1E2024` |
| `surfaceContainerHigh` | `#262930` |
| `surfaceContainerHighest` | `#2C2F35` |
| `outlineVariant` (garis) | `#262930` |
| `onSurface` | `#E4E5E8` |
| `onSurfaceVariant` | `#8E939C` |
| `primaryContainer` (tombol Primary, FAB) | `#E4E5E8` |
| `onPrimaryContainer` | `#0E0F12` |
| `primary` (aksen teks) | `#E4E5E8` |
| `onPrimary` | `#0E0F12` |
| `ledgerHead` (kepala kartu saldo) | `#1E2024`, teks `#E4E5E8` |
| `error` | tetap `#FFB1BF` |

Warna uang di mode gelap tetap `income` `#86E0BC` dan `expense` `#FFA3B4`. Keduanya hanya untuk teks nominal, tidak untuk latar.

### 3.3 Tone (lencana, pil, dan InfoNote)

| Tone | Terang (latar / isi) | Gelap A (latar / isi) |
|------|----------------------|-----------------------|
| `Lavender` (nama lama, peran utama) | `#D3E8C9` / `#1E3A17` | `#262930` / `#E4E5E8` (netral) |
| `Mint` (masuk, aman, aktif) | `#CDEFE0` / `#17443A` | `#1D3A31` / `#86E0BC` |
| `Peach` (peringatan ringan) | `#FBDDC6` / `#5A2A14` | `#3A2C1F` / `#F5C9A4` |
| `Rose` (keluar, hapus, galat) | `#F9D3DC` / `#5B1424` | `#3D2630` / `#FFA3B4` |
| `Neutral` (netral, identitas) | `#ECEFF3` / `#4B5361` | `#262930` / `#C0C5CE` |

Keputusan saya: nama `Tone.Lavender` dipertahankan supaya tidak ada perubahan API. Warnanya sekarang sage di terang dan netral di gelap. Mengganti nama bisa dilakukan terpisah bila pemilik mau.

Aturan pemakaian badge identitas: nama bank, nama dompet, kreditur, dan jenis memakai `Tone.Neutral`. `Mint` dan `Rose` hanya untuk status masuk dan keluar.

## 4. Bentuk dan sudut

| Token | Lama | Baru | Dipakai untuk |
|-------|------|------|---------------|
| `shapes.small` | 10 dp | 8 dp | Field input, `SelectField` |
| `shapes.medium` | 12 dp | 10 dp | Ubin, `InfoNote`, `EmptyHint`, menu |
| `shapes.large` | 16 dp | 12 dp | Semua kartu (`AppCard`, `ListCard`, `SectionCard`) |
| `shapes.extraLarge` | 20 dp | 16 dp | Kartu saldo, dialog, bottom sheet |
| `ControlShape` | 12 dp | 8 dp | Tombol, chip, wadah `SegmentedChoice`, FAB |
| `BadgeSize.shape()` | 25% (bulat) | 8 dp tetap | Ikon berlatar, di semua ukuran |
| `StatusPill` | pil penuh | 6 dp | Badge keterangan |
| `Dot` | lingkaran | lingkaran | Titik status (tidak berubah) |

Keputusan saya: nilai untuk dialog dan bottom sheet (16 dp) adalah perkiraan. Bisa dikoreksi setelah dilihat di perangkat.

Tidak ada bayangan (`elevation` 0). Kartu dibedakan dari latar lewat warna saja.

## 5. Ikon dan badge

- Ikon berlatar memakai `IconBadge`, kotak 8 dp. Ukuran tetap: `XSmall` 24, `Small` 32, `Medium` 36, `Large` 48, `Hero` 88. Keputusan saya: `Medium` naik dari 44 dp ke 36 dp supaya daftar tidak terlalu padat. Nilai ini masuk ke `BadgeSize` dan dicatat di `docs/design-system.md` §2.3.
- Ikon di dalam mockup hanya gambaran. Di aplikasi tetap memakai `Icons.Rounded`.
- `StatusPill` memakai pil 6 dp, teks `labelSmall`, dan tone sesuai §3.3.

## 6. Mosaik

Keputusan saya (belum dikonfirmasi pemilik):

- **Beranda:** satu kartu saldo di atas, lalu grid dua kolom berisi ubin pemasukan dan pengeluaran, lalu ubin lebar penuh untuk grafik atau ringkasan. Jarak antar ubin `Spacing.md`. Ubin memakai `shapes.medium`.
- **Layar lain:** tetap memakai `ListCard`, `SectionCard`, dan `AppCard`. Tidak dipaksa menjadi mosaik.

Pertanyaan untuk pemilik ada di §9.

## 7. Dampak kode

Berkas yang berubah (perkiraan, belum diverifikasi builder):

- `core/ui/theme/Theme.kt`: skema terang dan gelap, `MoneyColors` (tidak berubah), `LightScheme` dan `DarkScheme`.
- `core/ui/theme/Type.kt`: `SmartMoneyShapes`, `ControlShape`.
- `core/ui/theme/Dimens.kt`: `BadgeSize`, `BadgeSize.shape()`, `ledgerHead` dan `onLedgerHead` (light memakai `primaryContainer`).
- `core/ui/components/Buttons.kt`, `Badges.kt`, `Surfaces.kt`, `BalanceCards.kt`: pemakaian `primary` untuk latar tombol diganti `primaryContainer`.
- `core/ui/components/Components.kt`: definisi `Tone` (nilai warna tiap tone).
- Layar yang memakai `Tone.Lavender` untuk badge identitas: pindah ke `Tone.Neutral`. Cari dengan `grep` sebelum mengubah.
- `docs/design-system.md`: §2.3 (ukuran lencana), §2.4 (sudut), §3 (warna), §6.9 (aturan badge).

Tidak ada perubahan pada database, domain, atau ViewModel.

## 8. Verifikasi

- `.\gradlew.bat :app:assembleDebug` dan `.\gradlew.bat :app:lintDebug` berhasil.
- Tangkapan layar terang dan gelap untuk: Beranda, Wallets, Transaksi, Setting, form transaksi, dan satu dialog konfirmasi.
- Kontras teks di atas `primaryContainer` terang dan gelap minimal 4.5:1.
- Tidak ada pastel di layar mode gelap (cek manual).
- Tes otomatis yang ada tetap lolos (`.\scripts\test-avd.ps1 -UnitOnly`).

## 9. Pertanyaan untuk pemilik

Hanya ini yang tidak bisa saya putuskan sendiri:

1. Mosaik berlaku hanya di Beranda, atau juga di layar lain (Wallets, Transaksi)?

## 10. Pemeriksaan sebagai pembangun

Saya membaca dokumen ini sebagai pembangun yang belum pernah melihat percakapan. Pertanyaan yang muncul dan cara menanganinya:

- **Dijawab di dokumen:** nilai warna, sudut, tone, dan ledgerHead.
- **Keputusan kecil saya (ditandai di atas):** `primary` terang dibuat lebih pekat; `Tone.Lavender` dipertahankan namanya; `Medium` `BadgeSize` menjadi 36 dp; dialog 16 dp.
- **Pertanyaan pemilik:** lingkup mosaik (§9).

Tidak ada pertanyaan lain yang mengubah apa yang dibangun.
