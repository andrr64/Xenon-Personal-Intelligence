# ADR-010: Kategori dinamis dengan `IconCatalog`

**Status:** Accepted
**Tanggal:** 2026-10-14
**Pemutus:** Derza Andreas

## Context
Pemilik memutuskan kategori harus **dinamis**: ada bawaan, pengguna bisa menambah kustom, masing-masing punya ikon (dari ikon bawaan aplikasi, bukan unggahan) yang bisa diganti.

## Decision
1. Tabel `categories` dengan `kind` (INCOME/EXPENSE), `iconKey` (string), `colorHex?`, `systemKey?` (unik; tanda kategori bawaan), `isArchived`, `sortOrder`.
2. `iconKey` adalah **kunci string stabil** ke `IconCatalog` (± 40 ikon vektor bawaan); bukan resource ID. Kunci tak dikenal → ikon generik.
3. **Kunci katalog hanya boleh ditambah, tidak diubah atau dihapus.**
4. Kategori bawaan (di-seed idempoten lewat `systemKey`) boleh diubah nama/ikon/warna dan diarsipkan, tidak dihapus.
5. Kategori kustom terpakai: pindahkan transaksi ke kategori lain (satu `kind`) atau arsipkan. Nama unik per `kind` tanpa membedakan huruf besar-kecil. `kind` tidak bisa diubah setelah dipakai.
6. Pemilih kategori di form punya "+ Kategori baru" inline; kelola penuh di Setting › Kategori.

## Options Considered

### Opsi A: Tabel dinamis + katalog ikon berkunci string (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Fleksibilitas | Tinggi |
| Kompatibilitas | Tahan refactor dan backup lintas versi |
| Kompleksitas | Sedang |

### Opsi B: Enum kategori tetap
**Kontra:** tidak memenuhi permintaan "kustom".

### Opsi C: Unggah gambar sebagai ikon
**Kontra:** penyimpanan berkas, izin, ukuran backup, dan validasi gambar — berlebihan untuk v1.

### Opsi D: Simpan resource ID ikon langsung
**Kontra:** ID berubah saat build; merusak data lama dan backup.

## Trade-off Analysis
Kunci string menambah satu peta kecil, tetapi menjaga data lama tetap benar ketika ikon ditambah atau aplikasi di-refactor.

## Consequences
- Mudah: kustomisasi tanpa migrasi skema; backup membawa ikon dan warna.
- Sulit: disiplin menjaga katalog (hanya tambah); aturan hapus/arsip lebih banyak untuk diuji.
- Ditinjau ulang bila: pengguna meminta ikon sendiri atau emoji.

## Action Items
1. [ ] Seed 12 kategori bawaan (dokumen 02 §6.1).
2. [ ] `IconCatalog` + vektor `ic_cat_*` (M3).
3. [ ] `ManageCategory` + tes aturan hapus/arsip (M6).
