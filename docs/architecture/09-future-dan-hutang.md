# 09 — Future dan Hutang

> **Intinya:** *Future* memperkirakan saldo beberapa bulan ke depan dari saldo sekarang, rencana pemasukan dan pengeluaran (keduanya bisa dinonaktifkan per bulan), rata-rata pengeluaran dari riwayat, transaksi berulang, dan kewajiban hutang. *Hutang* mencatat pinjaman sekali bayar atau cicilan; melunasi hutang otomatis membuat transaksi pengeluaran di dompet yang dipilih.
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

- Setiap pembayaran, penuh atau sebagian, dicatat sebagai **aksi bayar** (`debt_payment_batches`). Aksi bayar berisi satu **bagian** (`debt_payments`) per hutang, dan tiap bagian membuat satu transaksi `EXPENSE` dengan:
  - `amount` = jumlah bagian (jumlah penuh bila tandai lunas),
  - `walletId` = dompet yang dipilih pengguna. Bila hanya ada **satu** dompet aktif, dompet itu dipakai otomatis; bila lebih dari satu, pengguna **wajib** memilih,
  - `categoryId` = kategori bawaan **Tagihan** (`expense_bills`). Bila kategori itu terarsip, dipakai kategori pengeluaran aktif pertama,
  - `note` = judul hutang (untuk cicilan ditambah ` · cicilan <nomor>`),
  - `occurredAt` = waktu sekarang.
- **Pembayaran sebagian:** nominal dipotong dari sisa hutang. Sisa = jumlah hutang dikurangi total bagiannya. Untuk cicilan, kelebihan dari sisa cicilan yang dipilih turun ke cicilan berikutnya dari rencana yang sama, berurutan menurut nomor. Kelebihan yang melewati cicilan terakhir ditolak. Jadwal dan jumlah cicilan lain tidak berubah.
- **Lunasi bulan ini** dengan nominal total: nominal dibagi rata ke hutang yang dicentang. Hutang yang sisanya lebih kecil dari porsi rata dilunasi penuh, dan kelebihannya dibagi ke hutang lain. Sisa rupiah dari pembagian diberikan ke hutang pertama menurut urutan pelunasan. Tanpa nominal total, setiap hutang dilunasi penuh.
- Baris hutang menyimpan `paidAt`. Hutang dianggap lunas bila `paidAt` terisi, yaitu saat total bagiannya sama dengan jumlah hutang, atau saat dicatat lunas tanpa transaksi. Kolom `paymentTransactionId` adalah sisa skema v5 dan selalu null.
- **Batalkan pelunasan** membatalkan seluruh aksi bayar yang memuat hutang itu. Semua bagian dan transaksinya dihapus, sehingga saldo dompet kembali. Bagian untuk hutang lain di aksi yang sama ikut dibatalkan. Tanda lunas tiap hutang yang terdampak dihitung ulang dari sisa pembayarannya. Pembatalan per bagian tidak tersedia. Bila hutang dicatat lunas saat input, yang dihapus hanya tanda lunasnya.
- Transaksi pembayaran **tidak bisa** diubah atau dihapus dari layar transaksi. Pesan menyuruh pengguna membatalkan pembayaran di Hutang lebih dulu. (Ini menjaga `FOREIGN KEY ... RESTRICT`, sesuai dokumen 02 §7.)
- **Lunas saat input:** hutang sekali bayar dapat dicatat lunas saat dibuat, dan cicilan ke 1 sampai X dapat dicatat lunas saat rencana cicilan dibuat. Pencatatan ini tidak membuat transaksi dan tidak mengubah saldo dompet, karena pembayaran terjadi sebelum data dimasukkan. Baris diberi `paidAt`, dan tidak ada bagian pembayaran.
- Hutang yang sudah dibayar, lunas atau sebagian, hanya bisa diubah judul, deskripsi, dan krediturnya (lihat 1.5). Untuk menghapusnya, pembayarannya harus dibatalkan dulu.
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
- **Cicilan juga mengunci bunga, jangka waktu, dan jadwal**, karena jadwal dihitung dari pokok awal. Untuk mengubah jumlah atau jadwal, pengguna menghapus lalu membuat ulang (lihat 4). Hutang yang sudah dibayar, lunas atau sebagian, harus dibatalkan pembayarannya dulu sebelum bisa dihapus.
- Judul, deskripsi, dan kreditur cicilan berlaku pada induk dan semua cicilan, supaya tidak ada cicilan yang namanya berbeda.
- Mengubah judul atau kreditur tidak mengubah transaksi pembayaran yang sudah tercatat. Catatannya tetap judul saat dibayar.
- Repositori hanya menulis judul, deskripsi, kreditur, dan (untuk cicilan) jenis cicilan. Nilai lain tetap seperti data tersimpan meskipun pemanggil mengirim nilai berbeda.
- Hapus: hutang sekali yang belum dibayar sama sekali. Kredit cicilan bisa dihapus kapan saja, termasuk bila ada cicilan yang sudah dibayar. Penghapusan membatalkan dulu setiap aksi bayar yang memuat cicilannya, lalu menghapus semua baris cicilan dan induknya. Saldo dompet kembali. Cicilan yang lunas tanpa transaksi (dicatat saat input) tidak mengubah saldo apa pun.
- Kreditur yang dimasukkan di form menampilkan saran dari kreditur yang sudah pernah dipakai (hutang sekali dan induk cicilan), diurutkan dari yang paling sering. Pengguna tetap bisa mengetik kreditur baru.

---

## 2. Future

### 2.1 Tujuan

Menjawab: *"Dengan kondisi sekarang, saldoku sebulan dan beberapa bulan lagi kira-kira berapa, dan apa yang perlu kuperhatikan?"*

Proyeksi dimulai dari **bulan ini** dan berakhir di **bulan B**, yaitu bulan akhir dari rencana pemasukan. Bulan ini adalah bulan ke-0, jadi bulan proyeksi berjumlah `n + 1` dengan `n` = jarak dari bulan ini ke bulan B.

### 2.2 Masukan

| Masukan | Sumber | Catatan |
|---------|--------|---------|
| Saldo awal `S0` | Total Kekayaan saat ini (saldo semua dompet tidak diarsipkan) | |
| Rencana pemasukan | Tabel `income_plans`: label, jumlah per bulan, bulan mulai, bulan akhir, bulan nonaktif | Wajib (lihat 2.3). Bulan nonaktif tidak dihitung (lihat 2.3a) |
| Rencana pengeluaran | Tabel `expense_plans`: label, jumlah per bulan, bulan mulai, bulan akhir, bulan nonaktif | Opsional. Ditambahkan sebagai pengeluaran di setiap bulan aktif (lihat 2.3b) |
| Riwayat pengeluaran | Transaksi `EXPENSE` per bulan, **tidak termasuk** transaksi pelunasan hutang | Maksimal 12 bulan penuh sebelum bulan ini |
| Pengeluaran dan pemasukan bulan ini | Transaksi bulan ini yang sudah tercatat (`EXPENSE` dan `INCOME`) | Sudah ada di saldo sekarang; hanya dipakai untuk menghitung sisa bulan ini |
| Kewajiban hutang | Hutang belum lunas (sekali dan cicilan) | Dimasukkan ke bulan jatuh tempo |
| Transaksi berulang | Aturan pemasukan dan pengeluaran tetap (lihat 4) | Pemasukan ikut sebagai rencana pemasukan, pengeluaran sebagai arus keluar tetap |

### 2.3 Rencana pemasukan wajib (gerbang Future)

- Setiap bulan dari **bulan ini sampai bulan B** harus tercakup oleh minimal satu rencana pemasukan. Bila ada bulan yang tidak tercakup, Future berstatus `NEEDS_PLAN` dan menampilkan bulan pertama yang kosong.
- Gerbang memakai **rentang** rencana. Bulan yang dinonaktifkan (lihat 2.3a) tetap dianggap tercakup, sehingga status tidak berubah.
- Bila B < bulan ini, status `EXPIRED`: pengguna harus memperbarui rencana gaji. Future tidak bisa dipakai tanpa pembaruan. Rencana yang berakhir bulan ini masih berlaku (proyeksinya hanya bulan ini).
- Rencana pemasukan boleh tumpang-tindih (mis. gaji plus pendapatan lain) dan jumlahnya dijumlahkan per bulan.
- Validasi rencana pemasukan: jumlah > 0; bulan mulai ≤ bulan akhir; label 1–40 karakter (default "Gaji"); bulan nonaktif berada di dalam rentang dan tidak berulang.

### 2.3a Bulan nonaktif (pemasukan dan pengeluaran rencana)

- Setiap rencana pemasukan dan rencana pengeluaran bisa dinonaktifkan pada bulan tertentu di dalam rentangnya. Di bulan nonaktif, jumlah rencana itu dihitung nol.
- Tanpa catatan nonaktif, sebuah bulan dalam rentang berlaku. Catatan nonaktif disimpan sebagai satu baris per (jenis `INCOME` atau `EXPENSE`, id rencana, bulan) di tabel `plan_off_months`.
- Gerbang Future (2.3) tetap memakai rentang. Menonaktifkan semua pemasukan di suatu bulan membuat pemasukan bulan itu nol, tetapi status tetap `READY`.
- Di form rencana, pengguna melihat daftar bulan dalam rentang dan mengetuk satu bulan untuk mengaktifkan atau menonaktifkannya. Perubahan disimpan bersama rencana. Bulan di luar rentang dibuang saat disimpan.
- Hanya rencana Future yang bisa dinonaktifkan per bulan. Transaksi berulang (lihat 4) tetap dikelola di menu Transaksi berulang.

### 2.3b Rencana pengeluaran

- Bentuknya sama dengan rencana pemasukan: label, jumlah per bulan, bulan mulai, bulan akhir, dan bulan nonaktif. Label 1–40 karakter; jumlah > 0 dan ≤ `Money.MAX_PER_TRANSACTION`; bulan mulai ≤ bulan akhir.
- Rencana pengeluaran tidak menentukan gerbang atau bulan B. Pengeluaran yang jatuh di luar bulan B tidak dihitung.
- Di proyeksi, jumlah rencana pengeluaran yang aktif pada suatu bulan dijumlahkan dan dikurangkan dari saldo bulan itu, terpisah dari garis dasar (2.4).
- Untuk bulan ini, rencana dihitung penuh, karena rencana tidak tercatat otomatis. Bila pengeluaran itu sudah tercatat sebagai transaksi di bulan ini, nonaktifkan bulan ini supaya tidak terhitung dua kali.
- Rencana pengeluaran tidak masuk ke riwayat statistik pengeluaran (2.4).

### 2.4 Statistik pengeluaran (rata-rata)

Diambil dari riwayat `EXPENSE` bulanan (bulan penuh, tanpa pelunasan hutang). Jendela: maksimal 12 bulan terakhir sebelum bulan ini; bulan sebelum transaksi pertama **tidak** dihitung sebagai nol.

| Langkah | Rumus | Alasan |
|---------|-------|--------|
| Level | **Rata-rata** dari deret bulanan | Permintaan pemilik: pengeluaran dasar adalah rata-rata per bulan. Menggantikan median (versi sebelumnya) |
| Tren | Tidak dipakai | Versi sebelumnya memakai Theil–Sen. Dihapus agar setiap bulan proyeksi memakai nilai yang sama |
| Garis dasar | `dasar = max(0, rata-rata)`, sama untuk semua bulan proyeksi | |
| Sebaran | `σ = 1,4826 × MAD`, dengan MAD = median dari `|y_i − median(y)|`. Skenario pengeluaran *tinggi* = `max(0, rata-rata + 1,2816 × σ)` | Simpangan median absolut (MAD) tetap tahan terhadap nilai ekstrem untuk sebarannya |

- Jumlah bulan < 3: estimasi ditandai **data terbatas**, dan saran menyebutkannya. Bila 0 bulan, garis dasar = 0 dan diberi peringatan.
- Bulan ini (bulan ke-0) hanya memproyeksikan **sisanya**, karena saldo sekarang sudah mencerminkan yang sudah tercatat:
  - Pengeluaran dasar bulan ini = `max(0, rata-rata − pengeluaran bulan ini yang sudah tercatat)`, dengan skenario tinggi memakai cara yang sama.
  - Pemasukan bulan ini = `max(0, rencana bulan ini − pemasukan bulan ini yang sudah tercatat)`, agar gaji yang sudah masuk tidak dihitung dua kali.
- Bulan berikutnya memakai rata-rata dan rencana penuh.
- Dana darurat dibandingkan dengan pengeluaran bulan depan penuh (garis dasar, rencana pengeluaran, dan rutin), ditambah hutang bulan depan (lihat 2.7).

### 2.5 Hutang dalam proyeksi

- Setiap hutang belum lunas dengan jatuh tempo di bulan m ditambahkan sebagai pengeluaran bulan m.
- Hutang yang sudah lewat jatuh tempo, atau jatuh tempo bulan ini dan belum lunas, dimasukkan ke **bulan 0** (bulan ini), karena saldo sekarang belum dikurangi.
- Pengeluaran transaksi berulang dimasukkan sebagai arus keluar tetap per bulan, terpisah dari garis dasar. Lihat 4.3. Rencana pengeluaran (2.3b) juga terpisah dari garis dasar.

### 2.6 Proyeksi saldo

```
S_{-1} = saldo sekarang
for m in 0..n:                      (m = 0 adalah bulan ini)
    pemasukan_m   = Σ rencana pemasukan aktif di bulan m (m = 0: dikurangi yang sudah tercatat)
    dasar_m       = rata-rata pengeluaran (skenario dipilih: normal / tinggi; m = 0: dikurangi yang sudah tercatat)
    rencana_m     = Σ rencana pengeluaran aktif di bulan m (penuh, termasuk m = 0)
    rutin_m       = Σ transaksi berulang pengeluaran di bulan m (m = 0: hanya yang belum tercatat)
    hutang_m      = Σ kewajiban hutang di bulan m (termasuk tunggakan di bulan 0)
    pengeluaran_m = dasar_m + rencana_m + rutin_m
    selisih_m     = pemasukan_m − pengeluaran_m − hutang_m
    S_m           = S_{m−1} + selisih_m
```

Dengan kata lain, saldo bulan ini = sisa saldo keseluruhan bulan ini, dan saldo bulan berikutnya = saldo bulan lalu + pemasukan − rata-rata pengeluaran − rencana pengeluaran − rutin − hutang.

Keluaran per bulan: pemasukan, pengeluaran (tanpa hutang, yaitu dasar + rencana + rutin), hutang, selisih, saldo akhir, rasio cicilan (`hutang_m ÷ pemasukan_m`), dan rasio tabungan (`selisih_m ÷ pemasukan_m`).

Keluaran ringkas: saldo akhir pada bulan B (skenario normal dan pengeluaran tinggi), saldo terendah beserta bulannya, dan bulan pertama yang saldonya negatif.

### 2.7 Saran dan peringatan

Setiap saran punya tingkat: `INFO`, `WARNING`, atau `CRITICAL`. Saran diurutkan dari yang paling berat.

| Kode | Kondisi | Tingkat | Dasar |
|------|---------|---------|-------|
| `NEGATIVE_BALANCE` | Saldo proyeksi (skenario pengeluaran tinggi) < 0 pada suatu bulan | CRITICAL | Logika kas: saldo minus berarti kewajiban tidak tertutup |
| `DEBT_RATIO_HIGH` | Rasio cicilan > 30% pada suatu bulan | WARNING | Patokan 30% sebagai batas waspada ([OCBC, Jan 2026](https://www.ocbc.id/id/article/2026/01/06/cicilan-yang-sehat-berapa-persen-dari-gaji-ini-cara-menghitungnya); [Detik](https://www.detik.com/properti/kepemilikan-rumah/d-8297228/berapa-cicilan-kpr-yang-masih-aman-ini-batas-idealnya/amp)) |
| `DEBT_RATIO_CRITICAL` | Rasio cicilan > 40% | CRITICAL | Zona risiko di sumber yang sama; dianjurkan melunasi sebelum mengambil cicilan baru |
| `EMERGENCY_FUND_LOW` | Saldo sekarang ÷ (dasar bulan 1 + rencana dan rutin bulan 1 + hutang bulan 1) < 3 | WARNING | Dana darurat 3–6 kali pengeluaran bulanan ([Bisnis, One Shield Consulting](https://finansial.bisnis.com/read/20200512/55/1239506/berapa-jumlah-dana-darurat-yang-harus-disiapkan-di-masa-pandemi-covid-19/1); [Bisnis 2018](https://finansial.bisnis.com/read/20181211/55/868402/bagaimana-menghitung-dana-darurat)) |
| `SAVINGS_LOW` | Rata-rata rasio tabungan bulan proyeksi < 20% | WARNING | Porsi 20% untuk tabungan dan pelunasan utang dalam metode 50/30/20 ([Bareksa](https://www.bareksa.com/berita/belajar-investasi/2022-06-17/agar-tak-boros-ini-cara-atur-keuangan-dengan-metode-50-30-20/amp), sumber aslinya Elizabeth Warren, *All Your Worth*, 2005) |
| `SAVINGS_NEGATIVE` | Rata-rata selisih bulan proyeksi < 0 | CRITICAL | Pengeluaran melebihi pemasukan terus-menerus |
| `TOP_CATEGORY` | Satu kategori > 30% total pengeluaran riwayat (minimal 3 bulan) | INFO | Aturan praktis: kategori dominan layak ditinjau ("apakah sepenting itu?") |
| `DEBT_OVERDUE` | Ada hutang lewat jatuh tempo | CRITICAL | Jatuh tempo terlewat |
| `DEBT_ORDER` | Ada hutang belum lunas | INFO | Urutan pelunasan: urgensi `PRIMER` dulu, lalu bunga tertinggi (metode bunga tertinggi dulu, aturan praktis umum) |
| `DATA_LIMITED` | Riwayat < 3 bulan | INFO | Pengguna tahu estimasi belum kuat |

Catatan: ambang 30%, 40%, 3 kali pengeluaran, dan 20% berasal dari sumber di atas. Ambang 30% untuk kategori dominan dan metode urutan pelunasan adalah aturan praktis buatan aplikasi. Ambang kategori dominan dibuat sama dengan batas cicilan agar mudah diingat, bukan karena sumber mengatakannya.

### 2.8 Visual

- Batang saldo akhir per bulan (skenario normal) dengan garis nol. Batang negatif diberi warna dan tanda minus.
- Badge per bulan dalam daftar: Masuk (pemasukan), Keluar (pengeluaran tanpa hutang), dan Hutang bila ada. Saldo akhir tampil di kanan baris. Selisih dan rincian ada di layar bulan.
- Rincian per bulan dalam daftar: pemasukan, pengeluaran (dasar, rencana, rutin), hutang, selisih, dan saldo akhir.
- Rentang saldo (persentil ke-10 sampai ke-90) ditampilkan sebagai teks, bukan grafik kedua, agar layar tidak padat.

---

## 3. Data (skema versi 4)

Tiga tabel dibuat di versi 2 (`income_plans`, `debt_plans`, `debts`). `AppDatabase.version` naik ke **2**. Migrasi `MIGRATION_1_2` hanya membuat tabel dan indeks baru, tanpa menyentuh data lama. Lihat `app/schemas/.../2.json`.

| Tabel | Kolom penting |
|-------|---------------|
| `income_plans` | `id`, `label`, `amount` (Long), `startMonth` (Int `yyyyMM`), `endMonth` (Int `yyyyMM`), `createdAt` |
| `debt_plans` | `id`, `title`, `description`, `creditor`, `category`, `urgency`, `principal` (Long), `interestBps` (Int), `tenor` (Int), `firstDueEpochDay` (Long), `createdAt` |
| `debts` | `id`, `planId` (→ `debt_plans`, RESTRICT), `installmentNo` (Int?), `title`, `description`, `creditor`, `urgency`, `amount` (Long), `dueEpochDay` (Long), `paidAt` (Long?), `paymentTransactionId` (kolom lama v2 sampai v5, selalu null sejak v6), `createdAt` |

- Tanggal disimpan sebagai angka hari sejak 1 Januari 1970 (`epochDay`, Long) agar tidak bergantung zona waktu.
- `debts` diberi indeks pada `planId`, `dueEpochDay`, dan `paymentTransactionId` (indeks unik yang tersisa sejak v2).
- Tidak ada `DEFAULT` di SQL (Room tidak memakai nilai default Kotlin di skema).
- Lunas ditandai oleh `paidAt`. Pembayaran sekarang dicatat di tabel v6 (lihat di bawah), jadi tabel `debts` tidak berubah sejak v5.
- `TransactionRepository.delete/save` menolak transaksi yang tertaut ke hutang (lihat 1.4).

Versi **3** menambah `recurring_rules` (aturan transaksi berulang, lihat 4) dan `recurring_postings` (kejadian yang sudah dicatat, unik per aturan dan bulan). `recurring_postings.ruleId` mengacu ke `recurring_rules` dengan CASCADE. Migrasi `MIGRATION_2_3` hanya membuat kedua tabel itu.

Versi **6** menambah pembayaran sebagian lewat dua tabel. `debt_payment_batches` (`id`, `label`, `createdAt`) adalah aksi bayar, dan `label` berisi judul hutang yang dibayar. `debt_payments` (`id`, `batchId` → `debt_payment_batches` CASCADE, `debtId` → `debts` RESTRICT, `transactionId` → `transactions` RESTRICT dan unik, `amount`, `paidAt`) adalah bagian per hutang. Migrasi `MIGRATION_5_6` membuat kedua tabel dan menyalin setiap pelunasan lama menjadi satu aksi bayar dengan satu bagian. Id aksi bayar dan bagian memakai id hutang, karena tiap hutang lama hanya punya satu pelunasan. Setelah itu `debts.paymentTransactionId` dikosongkan. Kolom itu dibiarkan agar tabel `debts` tidak perlu dibangun ulang.

Versi **4** menambah `expense_plans` (bentuknya sama dengan `income_plans`, lihat 2.3b) dan `plan_off_months` (`kind` TEXT, `planId` INTEGER, `month` INTEGER yyyyMM, kunci gabungan ketiganya). `plan_off_months` tidak memakai kunci asing karena induknya dua tabel; penghapusan rencana membersihkan barisnya di repositori. Migrasi `MIGRATION_3_4` hanya membuat kedua tabel itu.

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
- Bulan nonaktif (2.3a) tidak berlaku untuk transaksi berulang.

### 4.4 Cadangan

- Aturan dan kejadiannya ikut cadangan mulai format v3 (dokumen 04 §5.1). Berkas v3 yang kehilangan salah satu daftarnya ditolak.
- Berkas v1 atau v2 dipulihkan dengan kedua daftar kosong, sesuai peringatan *Ganti semua data*.

## 5. Di luar cakupan versi ini

- **Cadangan dan pemulihan mencakup** `income_plans`, `debt_plans`, dan `debts` mulai format cadangan v2 (dokumen 04 §5.1). Cadangan v1 tidak memuat tabel ini. Memulihkannya mengosongkan rencana pemasukan dan hutang, sesuai peringatan *Ganti semua data*.
- **Cadangan format v4** memuat `expense_plans` dan bulan nonaktif rencana pemasukan (`inactiveMonths`). Berkas v3 atau lebih lama dipulihkan dengan rencana pengeluaran kosong.
- Ubah cicilan (mengubah pokok, bunga, jangka waktu, atau jadwal setelah dibuat). Keputusan pemilik: tidak didukung, termasuk untuk cicilan yang belum ada pembayarannya. Pengguna menghapus lalu membuat ulang.
- Pengingat notifikasi jatuh tempo.
- Musim (pola musiman) dalam statistik pengeluaran.
- Migrasi tercatat di perangkat nyata; tes migrasi di perangkat (instrumented) belum dijalankan. Berkas `app/schemas/.../4.json` dihasilkan oleh build Android (`:app:assembleDebug`) dan wajib di-commit bersama migrasi.
