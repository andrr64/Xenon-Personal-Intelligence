# ADR-004: Uang sebagai `Long`, saldo dihitung, transfer satu baris

**Status:** Accepted
**Tanggal:** 2026-10-14
**Pemutus:** Derza Andreas

## Context
Aplikasi keuangan tidak boleh salah hitung. Wallet punya saldo; ada transfer antar-wallet (dikonfirmasi masuk v1); Dashboard menjumlah per kuartal.

## Decision
1. **Uang** = `Long` dalam satuan terkecil (`Money(minor: Long)`); IDR berarti rupiah utuh. Operasi memakai `addExact`/`subtractExact`. Batas per transaksi Rp 1 triliun.
2. **Saldo wallet tidak disimpan**; dihitung: `initialBalance + Σ kaki transaksi` (INCOME +, EXPENSE −, TRANSFER −sumber +tujuan).
3. **Transfer = satu baris** dengan `walletId` (sumber) dan `toWalletId` (tujuan), `categoryId = null`. Tidak dihitung sebagai pemasukan/pengeluaran.
4. **Wallet hanya boleh diarsipkan bila saldo 0**; wallet bertransaksi tidak dihapus permanen.
5. Waktu disimpan sebagai epoch ms UTC; pengelompokan kuartal dihitung di Kotlin dengan zona waktu perangkat.

## Options Considered

### Opsi A: Long + saldo turunan + transfer satu baris (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Kompleksitas | Rendah–sedang |
| Konsistensi | Terbaik: tidak ada saldo yang bisa tidak sinkron |
| Kinerja | Baik dengan indeks; query saldo memakai `UNION ALL` kaki |

### Opsi B: `Double`/`Float`
**Kontra:** galat pembulatan — ditolak.

### Opsi C: Kolom `balance` tersimpan di wallet
**Pro:** baca cepat. **Kontra:** bisa tidak sinkron bila ada bug; perlu pembaruan di setiap penulisan.

### Opsi D: Transfer sebagai dua baris (debit + kredit)
**Pro:** laporan per wallet sederhana. **Kontra:** bisa terjadi setengah-transfer; lebih sulit membuat atomik.

## Trade-off Analysis
Konsistensi dan kesederhanaan lebih berharga daripada kecepatan baca; dengan puluhan ribu baris, query saldo tetap cepat.

## Consequences
- Mudah: tidak ada kelas bug "saldo tidak cocok"; Backup/Restore cukup menyimpan transaksi.
- Sulit: query saldo sedikit lebih rumit; aturan keadaan sah transaksi dijaga di Kotlin (Room tidak mendukung `CHECK` lewat anotasi).
- Ditinjau ulang bila: satu wallet punya >100 ribu transaksi (pertimbangkan cache terverifikasi); multi-currency masuk.

## Action Items
1. [ ] `Money` + tes overflow.
2. [ ] Query saldo kanonik (dokumen 02 §4) + tes contoh Tunai/BCA.
3. [ ] `SaveTransaction` menjaga tabel keadaan sah.
4. [ ] Tes batas kuartal (31 Des 23:59:59.999, 1 Jan, tahun kabisat, dua zona waktu).
