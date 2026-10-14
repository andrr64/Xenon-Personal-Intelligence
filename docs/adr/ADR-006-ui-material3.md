# ADR-006: UI Material 3, grafik Canvas, navigasi type-safe

**Status:** Accepted (arah UI dari pemilik: "gunakan Material Design dari Google")
**Tanggal:** 2026-10-14
**Pemutus:** Derza Andreas

## Context
Proyek sudah memakai Jetpack Compose dengan `androidx.compose.material3`. Dibutuhkan 5 tab, form, daftar, dan dua jenis grafik sederhana (batang per kuartal, donat per kategori).

## Decision
1. **Material Design 3** lewat `androidx.compose.material3`, dengan **dynamic color** di Android 12+ dan skema cadangan untuk Android 10–11.
2. Satu `SmartMoneyTheme`; tidak ada warna hard-coded; warna uang lewat `MoneyColors` selalu disertai tanda/ikon.
3. Grafik **digambar sendiri dengan Compose Canvas** (batang dan donat), lengkap dengan deskripsi aksesibilitas.
4. Navigasi: Navigation Compose dengan **rute type-safe** (`@Serializable`), dua tingkat (gerbang + utama).
5. Ikon kategori: katalog vektor bawaan (ADR-010), bukan `material-icons-extended` penuh.

## Options Considered

### Opsi A: Material 3 + Canvas sendiri (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Kompleksitas | Rendah–sedang |
| Dependensi | Paling sedikit |
| Kontrol | Penuh atas tampilan dan aksesibilitas |

### Opsi B: Pustaka grafik (Vico, MPAndroidChart)
**Pro:** fitur interaksi (zoom, tooltip). **Kontra:** dependensi, risiko kompatibilitas, berlebihan untuk 2 grafik.

### Opsi C: Material 2 / View klasik
**Kontra:** usang dan tidak sesuai proyek.

## Trade-off Analysis
Dua grafik sederhana lebih murah digambar sendiri daripada merawat pustaka. Bila kebutuhan interaksi grafik bertambah, ADR baru boleh menggantikan keputusan ini.

## Consequences
- Mudah: tema konsisten, dynamic color, aksesibilitas terkendali.
- Sulit: kita yang bertanggung jawab atas detail gambar (skala, label, kontras).
- Ditinjau ulang bila: butuh zoom/tooltip/animasi kompleks pada grafik; layar besar (tambah `NavigationRail`).

## Action Items
1. [ ] `SmartMoneyTheme`, `MoneyColors` (M0).
2. [ ] `QuarterBarChart`, `DonutChart` + `@Preview` + deskripsi aksesibilitas (M5).
3. [ ] Tema XML tetap hanya tema window tanpa action bar (sesuai `CLAUDE.md`).
