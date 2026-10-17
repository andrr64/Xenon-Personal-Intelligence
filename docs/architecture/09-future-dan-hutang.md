# 09 — Future dan Hutang

> **Intinya:** *Future* memperkirakan saldo beberapa bulan ke depan dari saldo sekarang, rencana gaji, pengeluaran historis (dihitung dengan statistik yang tahan nilai ekstrem), dan kewajiban hutang. *Hutang* mencatat pinjaman sekali bayar atau cicilan; melunasi hutang otomatis membuat transaksi pengeluaran di dompet yang dipilih.
> Dokumen ini adalah sumber kebenaran untuk perilaku kedua fitur. Angka dan rumus di sini harus sama dengan kode dan tes.

Status: **Diusulkan** (disetujui pemilik untuk dikerjakan; belum disimpan ke git).

---

## 1. Hutang

### 1.1 Dua jenis

| Jenis | Isi | Catatan |
|-------|-----|---------|
| **Sekali** (*classic*) | 1 hutang: judul, deskripsi (opsional), kreditur, jumlah, urgensi, jatuh tempo (tanggal) | Satu baris di tabel `debts`, `planId` kosong |
| **Cicilan** | Seperti sekali, ditambah: kategori cicilan, pokok (harga pokok sebelum bunga), persentase bunga, jangka waktu, tanggal jatuh tempo cicilan pertama | Satu baris `debt_plans` + `tenor` baris `debts` (satu per cicilan) |

- **Cicilan adalah kumpulan hutang sekali.** Setiap cicilan adalah baris `debts` biasa dengan `planId` dan `installmentNo`. Dengan begitu pelunasan, sisa, dan jatuh tempo hanya diurus satu jalur.
- **Urgensi** (enum `DebtUrgency`): `PRIMER`, `TERSIER`, `SEKUNDER`.
- **Kategori cicilan** (enum `InstallmentCategory`): `BNPL`, `KREDIT`, `PINJOL`, `KARTU_KREDIT`, `LAINNYA`.

### 1.2 Rumus cicilan (bunga flat per bulan)

Bunga adalah **persen per bulan** dari pokok awal, bukan dari sisa pinjaman. Bunga itu dikenakan flat selama jangka waktu. Ada dua cara mengisinya:

- **Persen:** pengguna mengisi persen per bulan langsung (mis. 2,5).
- **Dari cicilan:** pengguna mengisi cicilan per bulan. Persen dihitung dengan rumus kebalikan di bawah.

```
totalBunga     = round( pokok × persenPerBulanBps × n / 10_000 )   // pembulatan setengah ke atas, Long
totalBayar     = pokok + totalBunga
cicilanDasar   = totalBayar / n                                   // pembagian bulat
cicilan ke-1..(n-1) = cicilanDasar
cicilan ke-n        = totalBayar − cicilanDasar × (n − 1)     // menyerap selisih pembulatan
sisaHarusDibayar = Σ jumlah cicilan yang belum lunas
cicilanTersisa        = jumlah cicilan yang belum lunas

// Mode "dari cicilan", C = cicilan per bulan yang dimasukkan pengguna:
persenPerBulanBps = round( (C × n − pokok) × 10_000 / (pokok × n) )   // bila C × n < pokok, ditolak
```

- `persenPerBulanBps` disimpan sebagai bilangan bulat **basis poin** (2,5% per bulan = 250). Tidak pernah `Double`.
- Contoh: pokok 1.000.000, n = 3, bunga 2,5% per bulan. Total bunga 75.000, total bayar 1.075.000, dan cicilan 358.333, 358.333, 358.334. Mode "dari cicilan" dengan C = 358.333 menghasilkan 250 basis poin.
- Jatuh tempo cicilan ke-i = tanggal pertama + (i − 1) bulan, dengan hari yang sama. Bila hari tidak ada di bulan itu, dipakai akhir bulan (31 Jan → 28/29 Feb). `LocalDate.plusMonths` sudah melakukannya.
- **Batasan:** bunga efektif (anuitas, sisa pokok berkurang tiap bulan) tidak dihitung. Jika angka bank berbeda, pengguna bisa memakai mode "dari cicilan" atau menyesuaikan persen; keputusan ini perlu ditinjau bila ada kebutuhan anuitas.

### 1.3 Aturan validasi

| Field | Aturan |
|-------|--------|
| Judul | 1–60 karakter setelah di-trim |
| Deskripsi | 0–200 karakter |
| Kreditur | 1–40 karakter |
| Jumlah (sekali) / pokok (cicilan) | > 0 dan ≤ `Money.MAX_PER_TRANSACTION` |
| Persentase bunga | 0 sampai 100, paling banyak dua angka di belakang koma |
| Jangka waktu | 1 sampai 120 |
| Cicilan yang sudah lunas | 0 sampai jangka waktu (hanya saat membuat) |
| Cicilan per bulan (mode "dari cicilan") | Lebih besar dari pokok ÷ jangka waktu, dan bunga tidak lebih dari 100% per bulan |
| Jatuh tempo | Tanggal apa saja (boleh lewat, karena hutang lama bisa dicatat ulang) |

### 1.4 Melunasi

- **Tandai lunas** membuat satu transaksi `EXPENSE` dengan:
  - `amount` = jumlah hutang/cicilan,
  - `walletId` = dompet yang dipilih pengguna. Bila hanya ada **satu** dompet aktif, dompet itu dipakai otomatis; bila lebih dari satu, pengguna **wajib** memilih,
  - `categoryId` = kategori bawaan **Tagihan** (`expense_bills`). Bila kategori itu terarsip, dipakai kategori pengeluaran aktif pertama,
  - `note` = judul hutang (untuk cicilan ditambah ` · cicilan <nomor>`),
  - `occurredAt` = waktu sekarang.
- Baris hutang menyimpan `paidAt` dan `paymentTransactionId`. Hutang dianggap lunas bila `paidAt` terisi. `paymentTransactionId` terisi hanya bila pelunasan dibuat lewat transaksi.
- **Batalkan pelunasan** menghapus transaksi pelunasan dan mengosongkan tautan. Bila hutang lunas tanpa transaksi (dicatat saat input), yang dihapus hanya tanda lunasnya.
- Transaksi pelunasan **tidak bisa** diubah atau dihapus dari layar transaksi. Pesan menyuruh pengguna membatalkan pelunasan di Hutang lebih dulu. (Ini menjaga `FOREIGN KEY ... RESTRICT`, sesuai dokumen 02 §7.)
- **Lunas saat input:** hutang sekali bayar dapat dicatat lunas saat dibuat, dan cicilan ke 1 sampai X dapat dicatat lunas saat rencana cicilan dibuat. Pencatatan ini tidak membuat transaksi dan tidak mengubah saldo dompet, karena pembayaran terjadi sebelum data dimasukkan. Baris diberi `paidAt`, sedangkan `paymentTransactionId` tetap kosong.
- Hutang yang sudah lunas hanya bisa diubah judul, deskripsi, dan krediturnya (lihat 1.5). Untuk menghapusnya, pelunasan harus dibatalkan dulu.
- Dompet yang diarsipkan tidak bisa dipakai untuk melunasi.
- Saldo dompet boleh minus setelah pelunasan (sama seperti pengeluaran biasa).

### 1.5 Ubah dan hapus

Ubah memakai form yang sama dengan buat baru. Keputusan pemilik: **judul, deskripsi, dan kreditur bisa diubah** untuk hutang sekali maupun cicilan, dengan atau tanpa pembayaran. Untuk cicilan, **jenis cicilan** juga bisa diubah (`DebtRules.editableFields`).

| Isian | Hutang sekali, dengan atau tanpa pembayaran | Cicilan, dengan atau tanpa pembayaran |
|-------|---------------------------------------------|---------------------------------------|
| Judul, deskripsi, kreditur | Boleh | Boleh |
| Jenis cicilan | Tidak ada | Boleh |
| Jumlah (pokok) | **Dikunci** | **Dikunci** |
| Jatuh tempo | **Dikunci** | **Dikunci** |
| Urgensi | **Dikunci** | **Dikunci** |
| Bunga, jangka waktu, jadwal | Tidak ada | **Dikunci** |

- **Jumlah, jatuh tempo, dan urgensi dikunci**, karena jumlah dan jatuh tempo menjadi dasar transaksi pelunasan, dan urgensi menentukan urutan pelunasan. Mengubahnya setelah dibuat bisa membuat riwayat dan sisa tidak cocok.
- **Sisa tidak bisa diubah langsung.** Sisa adalah jumlah hutang yang belum lunas (lihat 1.4), jadi ikut berubah bila pelunasan dibatalkan.
- **Cicilan juga mengunci bunga, jangka waktu, dan jadwal**, karena jadwal dihitung dari pokok awal. Untuk mengubah jumlah atau jadwal, pengguna menghapus lalu membuat ulang (lihat 4). Hutang sekali yang sudah lunas harus dibatalkan pelunasannya dulu sebelum bisa dihapus.
- Judul, deskripsi, dan kreditur cicilan berlaku pada induk dan semua cicilan, supaya tidak ada cicilan yang namanya berbeda.
- Mengubah judul atau kreditur tidak mengubah transaksi pelunasan yang sudah tercatat. Catatannya tetap judul saat dibayar.
- Repositori hanya menulis judul, deskripsi, kreditur, dan (untuk cicilan) jenis cicilan. Nilai lain tetap seperti data tersimpan meskipun pemanggil mengirim nilai berbeda.
- Hapus: hutang sekali yang belum lunas. Kredit cicilan bisa dihapus kapan saja, termasuk bila ada cicilan yang sudah lunas. Penghapusan menghapus semua baris cicilan dan induknya. Pelunasan yang dibayar dari dompet dibatalkan (tautannya dilepas, lalu transaksinya dihapus), sehingga saldo dompet kembali. Cicilan yang lunas tanpa transaksi (dicatat saat input) tidak mengubah saldo apa pun.
- Kreditur yang dimasukkan di form menampilkan saran dari kreditur yang sudah pernah dipakai (hutang sekali dan induk cicilan), diurutkan dari yang paling sering. Pengguna tetap bisa mengetik kreditur baru.

---

## 2. Future

### 2.1 Tujuan

Menjawab: *"Dengan kondisi sekarang, saldoku sebulan dan beberapa bulan lagi kira-kira berapa, dan apa yang perlu kuperhatikan?"*

Proyeksi dimulai dari **bulan ini** dan berakhir di **bulan B**, yaitu bulan akhir dari rencana gaji. Bulan ini adalah bulan ke-0, jadi bulan proyeksi berjumlah `n + 1` dengan `n` = jarak dari bulan ini ke bulan B.

### 2.2 Masukan

| Masukan | Sumber | Catatan |
|---------|--------|---------|
| Saldo awal `S0` | Total Kekayaan saat ini (saldo semua dompet tidak diarsipkan) | |
| Rencana pemasukan | Tabel `income_plans`: label, jumlah per bulan, bulan mulai, bulan akhir | Wajib (lihat 2.3) |
| Riwayat pengeluaran | Transaksi `EXPENSE` per bulan, **tidak termasuk** transaksi pelunasan hutang | Maksimal 12 bulan penuh sebelum bulan ini |
| Pengeluaran dan pemasukan bulan ini | Transaksi bulan ini yang sudah tercatat (`EXPENSE` dan `INCOME`) | Sudah ada di saldo sekarang; hanya dipakai untuk menghitung sisa bulan ini |
| Kewajiban hutang | Hutang belum lunas (sekali dan cicilan) | Dimasukkan ke bulan jatuh tempo |
| Transaksi berulang | Aturan pemasukan dan pengeluaran tetap (lihat 4) | Pemasukan ikut sebagai rencana pemasukan, pengeluaran sebagai arus keluar tetap |

### 2.3 Rencana pemasukan wajib (gerbang Future)

- Setiap bulan dari **bulan ini sampai bulan B** harus tercakup oleh minimal satu rencana pemasukan. Bila ada bulan yang tidak tercakup, Future berstatus `NEEDS_PLAN` dan menampilkan bulan pertama yang kosong.
- Bila B < bulan ini, status `EXPIRED`: pengguna harus memperbarui rencana gaji. Future tidak bisa dipakai tanpa pembaruan. Rencana yang berakhir bulan ini masih berlaku (proyeksinya hanya bulan ini).
- Rencana pemasukan boleh tumpang-tindih (mis. gaji plus pendapatan lain) dan jumlahnya dijumlahkan per bulan.
- Validasi rencana: jumlah > 0; bulan mulai ≤ bulan akhir; label 1–40 karakter (default "Gaji").

### 2.4 Statistik pengeluaran (bukan rata-rata biasa)

Diambil dari riwayat `EXPENSE` bulanan (bulan penuh, tanpa pelunasan hutang). Jendela: maksimal 12 bulan terakhir sebelum bulan ini; bulan sebelum transaksi pertama **tidak** dihitung sebagai nol.

| Langkah | Rumus | Alasan |
|---------|-------|--------|
| Level | **Median** dari deret bulanan | Tahan terhadap satu bulan yang sangat besar atau sangat kecil |
| Tren | **Theil–Sen**: median dari semua kemiringan berpasangan `(y_j − y_i)/(j − i)` | Tahan terhadap nilai ekstrem. Hanya dipakai bila ada ≥ 6 bulan; selain itu tren = 0 |
| Garis dasar | Deret `y_0..y_{n−1}` diindeks `i = 0` untuk bulan terlama; bulan ini ada di indeks `n`, bulan ke-k ke depan di indeks `n + k`. Garis dasar `max(0, a + b·x)` dengan `a = median(y_i − b·i)` dan `x = n + min(k, 12)` | Tren tidak diekstrapolasi lebih dari 12 bulan |
| Sebaran | `σ = 1,4826 × MAD` dari residu. Skenario pengeluaran *rendah* = persentil ke-10 (`−1,2816σ`), *tinggi* = persentil ke-90 (`+1,2816σ`), dibatasi ≥ 0 | Simpangan median absolut (MAD) tahan terhadap nilai ekstrem |

- Jumlah bulan < 3: estimasi ditandai **data terbatas**, dan saran menyebutkannya. Bila 0 bulan, garis dasar = 0 dan diberi peringatan.
- Bulan ini (bulan ke-0) hanya memproyeksikan **sisanya**, karena saldo sekarang sudah mencerminkan yang sudah tercatat:
  - Pengeluaran dasar bulan ini = `max(0, garis dasar − pengeluaran bulan ini yang sudah tercatat)`, dengan skenario tinggi memakai cara yang sama.
  - Pemasukan bulan ini = `max(0, rencana bulan ini − pemasukan bulan ini yang sudah tercatat)`, agar gaji yang sudah masuk tidak dihitung dua kali.
- Bulan berikutnya memakai garis dasar dan rencana penuh.
- Dana darurat dibandingkan dengan garis dasar bulan depan penuh (bukan sisa bulan ini).

### 2.5 Hutang dalam proyeksi

- Setiap hutang belum lunas dengan jatuh tempo di bulan m ditambahkan sebagai pengeluaran bulan m.
- Hutang yang sudah lewat jatuh tempo, atau jatuh tempo bulan ini dan belum lunas, dimasukkan ke **bulan 0** (bulan ini), karena saldo sekarang belum dikurangi.
- Pengeluaran transaksi berulang dimasukkan sebagai arus keluar tetap per bulan, terpisah dari garis dasar. Lihat 4.3.

### 2.6 Proyeksi saldo

```
S_{−1} = saldo sekarang
for m in 0..n:                      (m = 0 adalah bulan ini)
    pemasukan_m   = Σ rencana yang mencakup bulan m (m = 0: dikurangi yang sudah tercatat)
    dasar_m       = garis dasar (skenario dipilih: normal / pengeluaran tinggi; m = 0: dikurangi yang sudah tercatat)
    hutang_m      = Σ kewajiban hutang di bulan m (termasuk tunggakan di bulan 0)
    pengeluaran_m = dasar_m + hutang_m
    selisih_m     = pemasukan_m − pengeluaran_m
    S_m           = S_{m−1} + selisih_m
```

Keluaran per bulan: pemasukan, pengeluaran dasar, pengeluaran hutang, selisih, saldo akhir, rasio cicilan (`hutang_m ÷ pemasukan_m`), dan rasio tabungan (`selisih_m ÷ pemasukan_m`).

Keluaran ringkas: saldo akhir pada bulan B (skenario normal dan pengeluaran tinggi), saldo terendah beserta bulannya, dan bulan pertama yang saldonya negatif.

### 2.7 Saran dan peringatan

Setiap saran punya tingkat: `INFO`, `WARNING`, atau `CRITICAL`. Saran diurutkan dari yang paling berat.

| Kode | Kondisi | Tingkat | Dasar |
|------|---------|---------|-------|
| `NEGATIVE_BALANCE` | Saldo proyeksi (skenario pengeluaran tinggi) < 0 pada suatu bulan | CRITICAL | Logika kas: saldo minus berarti kewajiban tidak tertutup |
| `DEBT_RATIO_HIGH` | Rasio cicilan > 30% pada suatu bulan | WARNING | Patokan 30% sebagai batas waspada ([OCBC, Jan 2026](https://www.ocbc.id/id/article/2026/01/06/cicilan-yang-sehat-berapa-persen-dari-gaji-ini-cara-menghitungnya); [Detik](https://www.detik.com/properti/kepemilikan-rumah/d-8297228/berapa-cicilan-kpr-yang-masih-aman-ini-batas-idealnya/amp)) |
| `DEBT_RATIO_CRITICAL` | Rasio cicilan > 40% | CRITICAL | Zona risiko di sumber yang sama; dianjurkan melunasi sebelum mengambil cicilan baru |
| `EMERGENCY_FUND_LOW` | Saldo sekarang ÷ (dasar bulan 1 + hutang bulan 1) < 3 | WARNING | Dana darurat 3–6 kali pengeluaran bulanan ([Bisnis, One Shield Consulting](https://finansial.bisnis.com/read/20200512/55/1239506/berapa-jumlah-dana-darurat-yang-harus-disiapkan-di-masa-pandemi-covid-19/1); [Bisnis 2018](https://finansial.bisnis.com/read/20181211/55/868402/bagaimana-menghitung-dana-darurat)) |
| `SAVINGS_LOW` | Rata-rata rasio tabungan bulan proyeksi < 20% | WARNING | Porsi 20% untuk tabungan dan pelunasan utang dalam metode 50/30/20 ([Bareksa](https://www.bareksa.com/berita/belajar-investasi/2022-06-17/agar-tak-boros-ini-cara-atur-keuangan-dengan-metode-50-30-20/amp), sumber aslinya Elizabeth Warren, *All Your Worth*, 2005) |
| `SAVINGS_NEGATIVE` | Rata-rata selisih bulan proyeksi < 0 | CRITICAL | Pengeluaran melebihi pemasukan terus-menerus |
| `TOP_CATEGORY` | Satu kategori > 30% total pengeluaran riwayat (minimal 3 bulan) | INFO | Aturan praktis: kategori dominan layak ditinjau ("apakah sepenting itu?") |
| `DEBT_OVERDUE` | Ada hutang lewat jatuh tempo | CRITICAL | Jatuh tempo terlewat |
| `DEBT_ORDER` | Ada hutang belum lunas | INFO | Urutan pelunasan: urgensi `PRIMER` dulu, lalu bunga tertinggi (metode bunga tertinggi dulu, aturan praktis umum) |
| `DATA_LIMITED` | Riwayat < 3 bulan | INFO | Pengguna tahu estimasi belum kuat |

Catatan: ambang 30%, 40%, 3 kali pengeluaran, dan 20% berasal dari sumber di atas. Ambang 30% untuk kategori dominan dan metode urutan pelunasan adalah aturan praktis buatan aplikasi. Ambang kategori dominan dibuat sama dengan batas cicilan agar mudah diingat, bukan karena sumber mengatakannya.

### 2.8 Visual

- Batang saldo akhir per bulan (skenario normal) dengan garis nol. Batang negatif diberi warna dan tanda minus.
- Rincian per bulan dalam daftar: pemasukan, pengeluaran, selisih, dan saldo akhir.
- Rentang saldo (persentil ke-10 sampai ke-90) ditampilkan sebagai teks, bukan grafik kedua, agar layar tidak padat.

---

## 3. Data (skema versi 3)

Tiga tabel baru (`income_plans`, `debt_plans`, `debts`). `AppDatabase.version` naik ke **2**. Migrasi `MIGRATION_1_2` hanya membuat tabel dan indeks baru, tanpa menyentuh data lama. Lihat `app/schemas/.../2.json`.

| Tabel | Kolom penting |
|-------|---------------|
| `income_plans` | `id`, `label`, `amount` (Long), `startMonth` (Int `yyyyMM`), `endMonth` (Int `yyyyMM`), `createdAt` |
| `debt_plans` | `id`, `title`, `description`, `creditor`, `category`, `urgency`, `principal` (Long), `interestBps` (Int), `tenor` (Int), `firstDueEpochDay` (Long), `createdAt` |
| `debts` | `id`, `planId` (→ `debt_plans`, RESTRICT), `installmentNo` (Int?), `title`, `description`, `creditor`, `urgency`, `amount` (Long), `dueEpochDay` (Long), `paidAt` (Long?), `paymentTransactionId` (→ `transactions`, RESTRICT), `createdAt` |

- Tanggal disimpan sebagai angka hari sejak 1 Januari 1970 (`epochDay`, Long) agar tidak bergantung zona waktu.
- `debts` diberi indeks pada `planId`, `dueEpochDay`, dan `paymentTransactionId`.
- Tidak ada `DEFAULT` di SQL (Room tidak memakai nilai default Kotlin di skema).
- Lunas ditandai oleh `paidAt`. `paymentTransactionId` hanya terisi bila pelunasan lewat transaksi. Skema tidak berubah untuk fitur ini karena kedua kolom sudah nullable.
- `TransactionRepository.delete/save` menolak transaksi yang tertaut ke hutang (lihat 1.4).

Versi **3** menambah `recurring_rules` (aturan transaksi berulang, lihat 4) dan `recurring_postings` (kejadian yang sudah dicatat, unik per aturan dan bulan). `recurring_postings.ruleId` mengacu ke `recurring_rules` dengan CASCADE. Migrasi `MIGRATION_2_3` hanya membuat kedua tabel itu.

## 4. Transaksi berulang

Pemasukan atau pengeluaran tetap yang dicatat otomatis setiap bulan. Setiap kejadian dicatat sebagai transaksi sungguhan, sehingga saldo ikut berubah.

### 4.1 Aturan

- Jenis: pemasukan atau pengeluaran. Kategori wajib dan harus sejenis dengan jenisnya, sama seperti transaksi biasa.
- Rentang: bulan mulai dan bulan akhir, keduanya termasuk. Bulan mulai tidak boleh setelah bulan akhir.
- Tanggal: 1 sampai 31, sama setiap bulan.
- Fallback: bila bulan tidak punya tanggal itu, dipakai tanggal terakhir bulan itu. Contoh: tanggal 31 di Februari dicatat tanggal 28 atau 29.
- Nominal lebih dari nol dan tidak melebihi batas transaksi. Nama 1 sampai 40 karakter.

### 4.2 Pencatatan

- Kejadian sebuah bulan dicatat pada tanggal efektifnya, setelah tanggal itu tiba. Pencatatan dilakukan saat aturan disimpan dan saat kunci dibuka.
- Setiap pasangan (aturan, bulan) dicatat tepat sekali, dijaga indeks unik di `recurring_postings`.
- Kejadian bulan dalam rentang yang tanggalnya sudah lewat langsung dicatat saat aturan dibuat.
- Bila dompet diarsipkan atau kategori tidak cocok, kejadian itu dilewati dan dicoba lagi saat app dibuka berikutnya.
- Mengubah aturan hanya berlaku untuk kejadian yang belum tercatat. Menghapus aturan tidak menghapus transaksi yang sudah tercatat.
- Transaksi hasil posting tidak dikaitkan dengan kunci asing, sehingga menghapus transaksi tidak mengubah catatan kejadian.

### 4.3 Di Future

- Pemasukan berulang ikut sebagai rencana pemasukan. Dengan demikian ikut memenuhi gerbang dan horizon.
- Pengeluaran berulang menjadi arus keluar tetap per bulan. Garis dasar dan statistik pengeluaran tidak memuat kejadian berulang, supaya tidak terhitung dua kali.
- Untuk bulan ini, hanya kejadian yang tanggalnya setelah hari ini yang dihitung sebagai arus keluar. Yang sudah tercatat sudah ada di saldo sekarang.

### 4.4 Cadangan

- Aturan dan kejadiannya ikut cadangan mulai format v3 (dokumen 04 §5.1). Berkas v3 yang kehilangan salah satu daftarnya ditolak.
- Berkas v1 atau v2 dipulihkan dengan kedua daftar kosong, sesuai peringatan *Ganti semua data*.

## 5. Di luar cakupan versi ini

- **Cadangan dan pemulihan mencakup** `income_plans`, `debt_plans`, dan `debts` mulai format cadangan v2 (dokumen 04 §5.1). Cadangan v1 tidak memuat tabel ini. Memulihkannya mengosongkan rencana pemasukan dan hutang, sesuai peringatan *Ganti semua data*.
- Ubah cicilan (mengubah pokok, bunga, jangka waktu, atau jadwal setelah dibuat). Keputusan pemilik: tidak didukung, termasuk untuk cicilan yang belum ada pembayarannya. Pengguna menghapus lalu membuat ulang.
- Pengingat notifikasi jatuh tempo.
- Musim (pola musiman) dalam statistik pengeluaran.
- Migrasi tercatat di perangkat nyata; tes migrasi di perangkat (instrumented) belum dijalankan di sesi ini.
