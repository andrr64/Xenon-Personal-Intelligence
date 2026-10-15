# Migrasi string ke strings.xml dan perubahan copy

> Tanggal: 2026-10-15. Berlaku untuk seluruh teks yang dilihat pengguna dan pesan dari domain/data.

## 1. Cara kerja

- **Teks UI** (Composable) memakai `stringResource(R.string.<kunci>)`. Kuncinya ada di `app/src/main/res/values/strings.xml`.
- **Teks di ViewModel** disimpan sebagai `UiText` (`uiText(R.string.<kunci>, args...)`). Di Composable diterjemahkan dengan `asString()`, dan di luar Composable (mis. snackbar dari coroutine) dengan `resolve(context)`.
- **Pesan dari domain dan data** (galat bisnis, hasil tes AI, pesan validasi PIN dan cadangan) berupa `UserMsg(key: MsgKey, args)`. Domain dan data tidak memuat kalimat. Pemetaan `MsgKey` ke resource ada di `core/ui/text/MsgKeyRes.kt`. `UserMessageException(msg)` diterjemahkan dengan `e.toUiText()`.
- **Label enum** (`WalletType`, `TxType`, `AiProviderId`, `CredentialStatus`) diakses lewat `labelRes()` di `core/ui/labels/EnumLabels.kt`.
- **Yang tetap di kode** (bukan teks UI): nama tabel dan kolom, kunci preferensi, kunci ikon, pola tanggal dan angka, simbol mata uang (`Rp`), satuan ringkas (`rb`, `jt`, `M`, `T`), tanda pemisah (`·`, `→`, `›`), nilai enum yang tersimpan di database (`ACTIVE`, `EXPENSE`), nama header HTTP, dan pesan log.

## 2. Cara menambah teks

1. **Teks Composable:** tambahkan `<string name="...">` di `strings.xml`, lalu pakai `stringResource(R.string.<nama>)`. Argumen memakai `%1$s` (teks) atau `%1$d` (angka).
2. **Pesan domain atau data:** tambahkan nilai baru di enum `MsgKey` (`core/result/MsgKey.kt`), tambahkan `MsgKey.X -> R.string.msg_x` di `core/ui/text/MsgKeyRes.kt`, lalu tambahkan `<string name="msg_x">` di `strings.xml`. Ketiganya harus sinkron. Kompilator memastikan `when` pada `resId()` lengkap.
3. Jangan menulis teks Indonesia di domain atau data. Gunakan `userMsg(MsgKey.X, args...)`.

## 3. Perubahan copy

Daftar di bawah dibuat dari catatan tiap batch. Setiap baris bisa ditinjau dan dikembalikan bila kurang tepat.

Istilah utama:
- **Kekayaan → Saldo** (mis. Total kekayaan → Total saldo)
- **Wallet → Dompet**
- **Setting → Pengaturan**
- **Tes → Uji**
- **Cooldown → Jeda**
- **Backup → Cadangan**, **Restore → Pulihkan**
- **Hola, amigo → Selamat datang**
- **Still under development → Segera hadir**

| Batch | Sebelum | Sesudah |
|---|---|---|
| B1 | Total kekayaan | Total saldo |
| B1 | Kuartal 1 2026 | Kuartal 1 tahun 2026 |
| B1 | Pilih wallet dulu | Pilih dompet dulu. |
| B1 | Wallet | Dompet (common_wallet) |
| B1 | Dari wallet | Dari dompet |
| B1 | Ke wallet | Ke dompet |
| B1 | Tambah wallet | Tambah dompet |
| B1 | Tidak ada wallet tujuan | Tidak ada dompet tujuan |
| B1 | Transfer butuh minimal dua wallet aktif. | Transfer butuh minimal dua dompet aktif. |
| B1 | Transfer butuh minimal dua wallet aktif, sedangkan saat ini hanya ada "<nama>". | Transfer butuh minimal dua dompet aktif, sedangkan saat ini hanya ada "%1$s". |
| B1 | Pilih wallet dulu (VM, pesan validasi) | Pilih dompet dulu. |
| B2 | Wallets | Dompet |
| B2 | Total kekayaan | Total saldo |
| B2 | {n} wallet aktif | {n} dompet aktif |
| B2 | Wallet baru | Dompet baru |
| B2 | Wallet aktif | Dompet aktif |
| B2 | Belum ada wallet aktif | Belum ada dompet aktif |
| B2 | Tambahkan tunai, rekening, atau e-wallet untuk mulai mencatat. | Tambahkan dompet tunai, rekening, atau e-wallet untuk mulai mencatat. |
| B2 | Tambah wallet | Tambah dompet |
| B2 | Wallet diarsipkan | Dompet diarsipkan |
| B2 | Wallet tidak ditemukan | Dompet tidak ditemukan |
| B2 | Wallet ini mungkin sudah dihapus. | Dompet ini mungkin sudah dihapus. |
| B2 | Ubah wallet | Ubah dompet |
| B2 | Transaksi dan transfer yang memakai wallet ini akan muncul di sini. | Transaksi dan transfer yang memakai dompet ini akan muncul di sini. |
| B2 | Wallet hanya bisa diarsipkan saat saldonya Rp 0. Pindahkan sisa saldo lewat transfer dulu. | Dompet hanya bisa diarsipkan saat saldonya Rp 0. Pindahkan dulu sisa saldonya lewat transfer. |
| B2 | Arsipkan wallet | Arsipkan dompet |
| B2 | Arsipkan wallet? | Arsipkan dompet? |
| B2 | Wallet tidak akan muncul di pilihan transaksi, tetapi riwayat transaksinya tetap tersimpan. | Dompet tidak akan muncul di pilihan transaksi, tetapi riwayat transaksinya tetap tersimpan. |
| B2 | Nama wallet | Nama dompet |
| B2 | Hola, amigo | Selamat datang |
| B2 | Selamat datang di Smart Money. Catat uang masuk dan keluar, dan lihat total kekayaanmu dalam satu tempat. Semua data tersimpan terenkripsi di ponselmu. | Smart Money membantu kamu mencatat uang masuk dan keluar, lalu melihat total saldomu dalam satu tempat. Semua data tersimpan terenkripsi di ponselmu. |
| B2 | Banyak wallet | Banyak dompet |
| B2 | Pemasukan, pengeluaran, dan transfer antar wallet, lengkap dengan kategori dan ikon. | Catat pemasukan, pengeluaran, dan transfer antardompet, lengkap dengan kategori dan ikon. |
| B2 | Pisahkan uang tunai, rekening, e-wallet, dan tabungan. | Pisahkan uang tunai, rekening bank, e-wallet, dan tabungan. |
| B2 | Data dienkripsi AES-256. ... semua tetap berjalan. | Data dienkripsi dengan AES-256. ... Tanpa internet pun, semua tetap berjalan. |
| B2 | Wallet pertamamu | Dompet pertamamu |
| B2 | Mulai dari satu wallet. Kamu bisa menambah wallet lain nanti. | Mulai dari satu dompet. Kamu bisa menambah dompet lain nanti. |
| B2 | Nama wallet tidak boleh kosong | Nama dompet tidak boleh kosong. |
| B2 | Boleh Rp 0 | Boleh Rp 0 jika belum ada saldo awal. |
| B2 | Punya cadangan? Pulihkan lewat Setting › Data setelah masuk. | Punya cadangan? Pulihkan lewat Pengaturan › Data setelah masuk. |
| B2 | Tunai (nilai default nama, kini kunci onboarding_default_wallet_name) | Tunai (teks sama, dipindah ke resource) |
| B2 | Masukkan PIN untuk membuka data kamu. | Masukkan PIN untuk membuka datamu. |
| B2 | Setting | Pengaturan |
| B2 | Aplikasi manajemen keuangan pribadi yang offline-first. | Aplikasi pengelola keuangan pribadi yang tetap berjalan tanpa internet. |
| B3 | Setting | Pengaturan |
| B3 | Tema terang, gelap, atau ikuti sistem | Tema terang, gelap, atau mengikuti sistem |
| B3 | Segera (pil pada baris Bahasa) | Segera hadir |
| B3 | Cadangan, pemulihan, dan atur ulang | Cadangan, pemulihan, dan atur ulang aplikasi |
| B3 | Lainnya | Lainnya (common_other) |
| B3 | Segera (batas waktu kunci otomatis) | Langsung |
| B3 | Kunci lagi setelah aplikasi ada di latar belakang | Kunci lagi setelah aplikasi berpindah ke latar belakang |
| B3 | Siapa pun yang memegang ponsel bisa membuka aplikasi | Siapa pun yang memegang ponselmu bisa membuka aplikasi |
| B3 | Data dienkripsi AES-256 di ponselmu. Dengan PIN aktif, aplikasi dikunci sesuai batas di atas. PIN yang hilang tidak bisa dipulihkan, jadi simpan cadangan. | Data dienkripsi dengan AES-256 di ponselmu. Dengan PIN aktif, aplikasi dikunci sesuai batas waktu di atas. PIN yang hilang tidak bisa dipulihkan, jadi simpan cadangannya. |
| B3 | Konfirmasi PIN tidak sama | Konfirmasi PIN tidak sama. Masukkan PIN yang sama di kedua kolom. |
| B3 | PIN diaktifkan | PIN berhasil diaktifkan. |
| B3 | PIN diubah | PIN berhasil diubah. |
| B3 | PIN dimatikan | PIN berhasil dimatikan. |
| B3 | Kategori | Kategori (common_category) |
| B3 | Kategori (tombol tambah) | Tambah kategori |
| B3 | Kategori ini belum dipakai transaksi. | Kategori ini belum dipakai di transaksi mana pun. |
| B3 | Tidak ada kategori lain yang aktif. Buat dulu, atau arsipkan saja. | Tidak ada kategori lain yang aktif. Buat kategori baru dulu, atau arsipkan saja. |
| B3 | Menu {nama kategori} | Opsi untuk {nama kategori} |
| B4 | Total kekayaan | Total saldo |
| B4 | Wallet | Dompet |
| B4 | Terakhir: ... | Terakhir dibuat: ... |
| B4 | Tidak bisa dibatalkan. Pastikan sudah punya cadangan sebelum mengatur ulang. | Tindakan ini tidak dapat dibatalkan. Pastikan kamu sudah membuat cadangan sebelum mengatur ulang. |
| B4 | Semua data, wallet, transaksi, dan PIN di ponsel ini akan dihapus. | Semua data, dompet, transaksi, dan PIN di ponsel ini akan dihapus. |
| B4 | ... kecuali kamu memilih. | ... kecuali kamu memilihnya. |
| B4 | Cadangan polos bisa dibaca siapa pun yang memegangnya. | Cadangan tanpa enkripsi dapat dibaca siapa pun yang memegangnya. |
| B4 | Rahasia ini tidak disimpan aplikasi. Tanpanya cadangan tidak bisa dibuka siapa pun, termasuk kami. | Rahasia ini tidak disimpan oleh aplikasi. Tanpanya, cadangan tidak dapat dibuka siapa pun, termasuk kami. |
| B4 | Simpan kode ini di tempat aman (pengelola kata sandi atau kertas). Kode tidak akan ditampilkan lagi. | Simpan kode ini di tempat yang aman, misalnya pengelola kata sandi atau kertas. Kode ini tidak akan ditampilkan lagi. |
| B4 | Minimal 10 karakter. Kata sandi angka saja tidak diterima. | Minimal 10 karakter. Kata sandi yang hanya berisi angka tidak dapat diterima. |
| B4 | Semua data saat ini akan diganti. Disarankan membuat cadangan dulu. | Semua data saat ini akan diganti. Sebaiknya buat cadangan terlebih dahulu. |
| B4 | Cadangan tersimpan | Cadangan tersimpan. |
| B4 | Cadangan gagal disimpan | Cadangan gagal disimpan. Coba lagi beberapa saat. |
| B4 | Data berhasil dipulihkan | Data berhasil dipulihkan. |
| B5 | Tes semua | Uji semua |
| B5 | Tes | Uji |
| B5 | Tes koneksi | Uji koneksi |
| B5 | API key baru | Tambah API key |
| B5 | Kosong = alamat resmi penyedia. | Kosongkan untuk memakai alamat resmi penyedia. |
| B5 | Key ini akan dikirim ke <host> | Key ini akan dikirim ke %1$s. |
| B5 | Key nonaktif dilewati saat failover. | Key nonaktif dilewati saat pengalihan otomatis. |
| B5 | Jika satu key kena limit, aplikasi memakai key berikutnya dari penyedia yang sama. | Jika satu key mencapai batas pemakaian, aplikasi memakai key berikutnya dari penyedia yang sama. |
| B5 | Tambahkan API key dulu untuk mengambil daftar model | Tambahkan API key terlebih dahulu untuk mengambil daftar model. |
| B5 | Model disimpan | Model disimpan. |
| B5 | Terhubung · N model tersedia | Terhubung · %1$d model tersedia |
| B6 | Setting › Kategori | Pengaturan › Kategori |
| B6 | Kategori aktif untuk jenis ini belum ada. Buat atau aktifkan kategori di Setting › Kategori. | Belum ada kategori aktif untuk jenis ini. Buat atau aktifkan kategori di Pengaturan › Kategori. |
| B6 | Belum ada wallet | Belum ada dompet |
| B6 | Tambah wallet dulu untuk mencatat transaksi. | Tambah dompet dulu untuk mencatat transaksi. |
| B6 | Cooldown | Jeda |
| B6 | wallet tidak tersedia | dompet tidak tersedia |
| B6 | Q1..Q4 | K1..K4 (lewat ui_quarter_short, placeholder %1$d) |
| B7 | Key ditolak (N). Periksa key-nya. | API key ditolak penyedia (N). Periksa kembali API key-mu. |
| B7 | Kuota atau saldo habis. | Kuota atau saldo habis. Isi ulang atau gunakan API key lain. |
| B7 | Model atau alamat API tidak ditemukan. | Model atau alamat API tidak ditemukan. Periksa kembali model dan Base URL-mu. |
| B7 | Kena limit. Coba lagi nanti. | Batas permintaan penyedia tercapai. Coba lagi nanti. |
| B7 | Layanan sedang gangguan. Coba lagi nanti. | Layanan penyedia sedang mengalami gangguan. Coba lagi nanti. |
| B7 | Permintaan ditolak oleh penyedia (N). | Permintaan ditolak oleh penyedia (%1$d). |
| B7 | Tidak ada koneksi internet. | Tidak ada koneksi internet. Periksa jaringanmu, lalu coba lagi. |
| B7 | Alamat API tidak valid. | Alamat API tidak valid. Periksa Base URL-mu. |
| B7 | Base URL terlalu panjang | Base URL terlalu panjang. Maksimal 200 karakter. |
| B7 | Base URL tidak valid | Base URL tidak valid. Periksa kembali alamatnya. |
| B7 | Key tidak ditemukan (x4) | API key tidak ditemukan. |
| B7 | Penyedia tidak mengembalikan daftar model | Penyedia tidak mengembalikan daftar model. |
| B7 | Pilih model untuk penyedia aktif dulu | Pilih model untuk penyedia aktif terlebih dahulu. |
| B7 | Berhasil via X · N ms | Berhasil melalui %1$s · %2$d ms |
| B7 | Semua key sedang cooldown, coba lagi pukul HH:mm | Semua API key sedang jeda. Coba lagi pukul %1$s. |
| B7 | Tidak ada key yang aktif untuk penyedia ini | Tidak ada API key yang aktif untuk penyedia ini. Aktifkan atau tambahkan API key di Pengaturan › AI. |
| B7 | Semua key gagal (N dicoba). Periksa Setting › AI. | Semua API key gagal (%1$d dicoba). Periksa Pengaturan › AI. |
| B7 | Base URL wajib diisi | Base URL wajib diisi. |
| B7 | Versi berkas tidak didukung | Versi berkas ini tidak didukung. |
| B7 | Rahasia salah atau berkas rusak | Kata sandi atau Kode Pemulihan salah, atau berkas rusak. |
| B7 | Jenis rahasia belum dipilih | Pilih jenis rahasia cadangan terlebih dahulu. |
| B7 | Berkas cadangan rusak | Berkas cadangan rusak atau tidak lengkap. |
| B7 | Verifikasi saldo gagal. Data Anda tidak diubah. | Verifikasi saldo gagal. Datamu tidak diubah. |
| B7 | Kata sandi cadangan minimal N karakter | Kata sandi cadangan minimal %1$d karakter. |
| B7 | Kata sandi angka saja tidak diterima | Kata sandi tidak boleh hanya berisi angka. |
| B7 | Berkas dari versi aplikasi yang lebih baru. Perbarui aplikasi. | Berkas ini dibuat dengan versi aplikasi yang lebih baru. Perbarui aplikasi terlebih dahulu. |
| B7 | Nama wallet tidak valid | Nama dompet tidak boleh kosong dan maksimal 40 karakter. |
| B7 | Jenis wallet tidak valid | Jenis dompet tidak valid. |
| B7 | Data bentrok: ID ganda | Data bentrok karena ada ID yang sama. |
| B7 | Nama kategori tidak valid | Nama kategori tidak boleh kosong dan maksimal 30 karakter. |
| B7 | Nama kategori kembar | Ada kategori dengan nama yang sama. |
| B7 | Catatan terlalu panjang | Catatan terlalu panjang. Maksimal 200 karakter. |
| B7 | Data tidak lengkap: wallet tidak ditemukan | Data tidak lengkap: dompet tidak ditemukan. |
| B7 | Wallet tujuan tidak valid | Dompet tujuan transfer tidak valid. |
| B7 | Transfer tidak memakai kategori | Transfer tidak boleh memakai kategori. |
| B7 | Kategori wajib diisi | Kategori wajib dipilih. |
| B7 | Kategori tidak sesuai jenis transaksi | Kategori tidak sesuai dengan jenis transaksi. |
| B7 | Pesan galat tanpa titik (mis. Berkas terlalu besar, API key tidak valid) | Diakhiri titik (konvensi §5). |
| B7 | Masukkan kata sandi atau Kode Pemulihan | Masukkan kata sandi atau Kode Pemulihan. |
| B8a | Saldo wallet harus Rp 0 sebelum diarsipkan | Saldo dompet harus Rp 0 sebelum diarsipkan. |
| B8a | Wallet tidak ditemukan | Dompet tidak ditemukan. |
| B8a | Wallet sudah diarsipkan | Dompet sudah diarsipkan. |
| B8a | Pilih wallet tujuan | Pilih dompet tujuan. |
| B8a | Wallet tujuan harus berbeda | Dompet tujuan harus berbeda dari dompet asal. |
| B8a | Wallet tujuan tidak ditemukan | Dompet tujuan tidak ditemukan. |
| B8a | Wallet tujuan sudah diarsipkan | Dompet tujuan sudah diarsipkan. |
| B8a | Hanya transfer yang punya wallet tujuan | Hanya transfer yang punya dompet tujuan. |
| B8a | Kategori sudah diarsipkan, pilih kategori lain | Kategori sudah diarsipkan. Pilih kategori lain. |
| B8a | Kategori bawaan tidak bisa dihapus, arsipkan saja | Kategori bawaan tidak bisa dihapus. Arsipkan saja. |
| B8a | PIN terlalu mudah ditebak (pola berulang) | PIN terlalu mudah ditebak karena pola berulang. |
| B8a | PIN terlalu umum, pilih yang lain | PIN terlalu umum. Pilih kombinasi lain. |
| B8a | Tunggu N detik lagi | Terlalu banyak percobaan. Tunggu N detik lagi. |
| B8a | PIN salah | PIN salah. Coba lagi. |
| B8a | Aplikasi harus dalam keadaan terbuka | Aplikasi harus terbuka. Buka kunci dulu, lalu coba lagi. |
| B8a | Tanpa kategori (nama slice, di Stats) | name = null (dipetakan ke tx_uncategorized di UI) |
| B8a | Lainnya (nama slice gabungan, di Stats) | name = null, isOther = true (dipetakan ke common_other di UI) |
