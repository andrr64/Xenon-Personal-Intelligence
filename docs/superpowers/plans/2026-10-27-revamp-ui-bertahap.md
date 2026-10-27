# Rencana revamp UI bertahap (semua layar)

Tanggal: 2026-10-27
Status: rencana, belum dikerjakan. Dibuat untuk dieksekusi oleh model yang lebih kecil (Haiku), jadi setiap tahap dibuat kecil, tertutup, dan punya cara cek sendiri.

## 0. Keputusan pemilik (jangan dibuka ulang)

- Cakupan: **semua layar**, dikerjakan **bertahap**.
- Gaya: **rapikan gaya sekarang**. Warna dan tema tidak diubah (`Theme.kt` final, lihat `CLAUDE.md`). Fokus ke tata letak, jarak, hierarki teks, dan kartu yang konsisten.
- Tidak mengubah logika, alur, navigasi, atau isi data. Hanya tampilan.
- Bahasa UI: Indonesia. Dilarang emoji. Ikon hanya `Icons.Rounded.*` / `Icons.AutoMirrored.Rounded.*`.

## 1. Aturan kerja untuk eksekutor (wajib dibaca dulu)

1. Baca `docs/design-system.md` bagian §0, §5, §8, §9, §14 sebelum mengubah apa pun.
2. Satu tahap = satu branch kecil = satu commit = satu PR. Jangan menggabung tahap.
3. Branch dibuat dari `master` yang sudah memuat branch `feat/future-grafik-batang` (cek `git log master --oneline -3`). Bila belum merge, cabangkan dari `feat/future-grafik-batang`. Nama branch: `revamp/<nomor-tahap>-<nama>`. **Jangan commit langsung ke master.**
4. Pakai komponen di `core/ui/components/`. Jangan menulis komponen visual baru di layar. Kalau butuh komponen baru, tambahkan dulu di `core/ui/components/` (design-system §13) dan catat di §1.2 dan §6 dokumen itu.
5. Jarak dari `Spacing`, bentuk dari `MaterialTheme.shapes`, warna dari `MaterialTheme.colorScheme` atau `LocalMoneyColors`. Tidak ada `Color(0x...)`, tidak ada `.dp` lepas selain ketebalan garis (`1.dp`, `2.dp`) dan tinggi grafik.
6. Jaga tiap berkas di bawah ±400 baris. Bila melewati, pecah per komponen ke berkas baru di paket yang sama.
7. Jangan ubah string yang sudah ada kecuali perlu. String baru ditambah di `app/src/main/res/values/strings.xml` (hanya satu berkas bahasa).
8. Setiap tahap selesai hanya bila **semua** cek di §3 lulus. Kalau satu cek gagal dan penyebabnya tidak jelas, berhenti dan laporkan apa yang sudah dicoba. Jangan memaksa.
9. Jangan merge dan jangan rilis tanpa diminta pemilik. Jangan menaikkan `versionCode`/`versionName`.
10. Perubahan visual wajib dicek di emulator (§3.3), bukan hanya dibaca dari kode.

## 2. Pola desain yang dipakai di semua tahap

Pola ini sudah diputuskan selama sesi sebelumnya. Terapkan konsisten.

| Pola | Aturan |
|------|--------|
| Ringkasan angka | Satu kartu per angka (`AppCard { KeyValueRow(...) }`), bukan satu kartu berisi banyak baris. Catatan kecil boleh jadi teks `bodySmall` di bawah kartu. |
| Kartu bulan / baris dengan banyak badge | Judul kecil `bodyMedium` warna `onSurfaceVariant`, nominal besar `titleLarge`, badge satu baris dengan `BadgeScrollRow`, `Chevron()` di tengah vertikal. |
| Penanda "buka detail" | Selalu `Chevron()` (lingkaran dengan panah di tengah). Jangan panah lain. |
| Grafik batang | `GroupedBarChart` (`core/ui/components/GroupedBarChart.kt`): batang persegi, skala linear, bisa digeser mendatar. Bulan Masa depan 4 tampil, Dompet 6 tampil. |
| Kartu saldo | `BalanceHero`. Ikon mata sejajar dengan nominal, bukan di baris judul. |
| Jarak antar kartu | `Arrangement.spacedBy(Spacing.lg)` di `Column`, atau `padding(top = Spacing.md)` di `LazyColumn`. Dua kartu tidak boleh menempel tanpa jarak. |
| Kosong | Selalu `EmptyHint` atau `EmptyState` dengan penjelasan dan aksi. |
| Satu tombol utama per layar | Satu `AppButton(Primary)` atau satu FAB. |
| Judul bagian | `SectionLabel`, dengan `Spacing.textGutter` di `LazyColumn`. |

## 3. Cek yang berlaku untuk setiap tahap

### 3.1 Cek kode (cepat)

Jalankan dari root repo, ganti `<folder>` dengan folder `feature/<fitur>` yang disentuh:

```bash
grep -rn "Color(0x" app/src/main/java/com/andreas/smartmoney/feature/<folder>
grep -rnE "\b(Button|Card|OutlinedTextField|TextField|AlertDialog|TopAppBar|FloatingActionButton|FilterChip|AssistChip|ModalBottomSheet)\(" app/src/main/java/com/andreas/smartmoney/feature/<folder>
grep -rnE "[0-9]+(\.[0-9]+)?\.dp" app/src/main/java/com/andreas/smartmoney/feature/<folder>
```

Hasil dua perintah pertama harus kosong. Perintah ketiga hanya boleh menyisakan ketebalan garis dan tinggi grafik.

### 3.2 Build, tes, lint

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug *> "$env:TEMP\sm-build.log"
```

Baca hasil dari berkas, jangan dipotong dengan `Select-Object -First`:
- `BUILD SUCCESSFUL` di akhir log.
- Tes: jumlahkan `tests`, `failures`, `errors` dari XML di `app\build\test-results\testDebugUnitTest`. Harus 0 gagal. Jumlah tes saat rencana ini dibuat: **386**.
- Lint: baca `app\build\reports\lint-results-debug.xml`. Tidak boleh ada temuan baru di berkas yang diubah. Temuan lama (`PluralsCandidate`, `UnusedResources`, `GradleDependency`) di `strings.xml` dan `libs.versions.toml` sudah ada sebelum revamp dan boleh diabaikan.

### 3.3 Cek visual di emulator

- AVD: `Pixel_8_2`. Bila mati: `%LOCALAPPDATA%\Android\Sdk\emulator\emulator.exe -avd Pixel_8_2 -no-snapshot-save`, lalu tunggu `sys.boot_completed` = 1.
- Pasang: `adb install -r app\build\outputs\apk\debug\app-debug.apk`. Pastikan APK baru terpasang (cek timestamp), jangan dipotong outputnya.
- Buka layar, ambil `adb shell screencap -p`, tarik dengan `adb pull`, lalu lihat gambarnya.
- Layar 1080x2400, screenshot ditampilkan 900x2000, jadi koordinat tap = koordinat gambar × 1,2.
- Jangan jalankan `.\scripts\test-avd.ps1` di sela-sela: skrip itu menghapus data aplikasi di emulator. Bila data hilang, siapkan ulang satu dompet (Tunai), satu rencana gaji, dan beberapa transaksi.
- Cek tiga hal pada tiap layar yang diubah: tidak ada teks terpotong, tidak ada dua kartu menempel, tidak ada elemen terdorong ke tepi.
- Cek mode gelap dan mode terang bila layar berubah warna/kartu. Mode gelap ada di pengaturan Tampilan.

### 3.4 Commit dan PR

- Pesan commit bahasa Indonesia, ringkas, apa yang berubah dan kenapa.
- Akhiri pesan commit dengan baris atribusi yang diminta sistem saat itu.
- Buka PR ke `master`. Jangan merge sebelum pemilik setuju.

## 4. Tahap-tahap

Urutan penting: komponen bersama dulu, supaya layar mewarisi perbaikannya.

### Tahap 1. Komponen bersama

Branch: `revamp/1-komponen-bersama`

Berkas: `core/ui/components/` (`Surfaces.kt`, `ScreenLayout.kt`, `BalanceCards.kt`, `Feedback.kt`, `Bars.kt`, `NavRow.kt`, `TransactionList.kt`, `Charts.kt`).

Tugas:
1. `KeyValueRow`: pastikan label panjang membungkus tanpa menekan nilai, dan nilai tidak terpotong.
2. `ScreenHeader`: cek ketinggian dan jarak judul-subjudul pada layar kecil (lebar 360 dp).
3. `SectionLabel`: samakan jarak atas antar layar (`Spacing.xxl`), lalu hapus semua `.padding(top = 0.dp)` di layar pemanggil (`AppearanceScreen.kt:39`, `SettingsScreens.kt:58`) bila tidak lagi perlu.
4. `Chevron`, `BadgeScrollRow`, `StatusPill`: cek konsistensi ukuran dan jarak.
5. `Charts.kt`: pastikan `BarChart` dan `QuarterColumns` memakai batang persegi, sama dengan `GroupedBarChart` (hapus `CornerRadius` bulat di `drawBar`). Cek tampilan di Beranda dan Transaksi.
6. Perbarui `docs/design-system.md` bila ada komponen berubah perilaku, termasuk menambah `GroupedBarChart` ke §1.2 dan §6.11, dan mengganti rujukan `BalanceChart` (sudah dihapus).

Cek visual: Beranda, Dompet, Pengaturan, Masa depan.

### Tahap 2. Beranda

Branch: `revamp/2-beranda`. Berkas: `feature/dashboard/DashboardScreen.kt`.

Tugas:
1. Susun ulang urutan dan jarak: header, `BalanceHero`, dua `MetricTile`, "Rencana keuangan", kartu grafik periode, transaksi terbaru.
2. `PeriodStepper`: rapikan agar panah dan label periode seimbang.
3. Ganti `height = 150.dp` dengan konstanta bernama bila dipakai lebih dari sekali, atau biarkan (tinggi grafik diperbolehkan).
4. Cek `BalanceHero` dengan saldo panjang (misalnya Rp 123.456.789.012) dan saat saldo disembunyikan lewat ikon mata.

Cek visual: terang dan gelap, saldo pendek dan panjang, saldo disembunyikan.

### Tahap 3. Dompet dan detail dompet

Branch: `revamp/3-dompet`. Berkas: `feature/wallets/WalletScreens.kt`, `WalletFlowCard.kt`, `WalletFormScreen` (di berkas yang sama).

Tugas:
1. Daftar dompet: baris `WalletRow` dengan lencana jenis, saldo, dan `Chevron`.
2. Pastikan `WalletFlowCard` tidak menempel kartu di atasnya (sudah `padding(top = Spacing.md)`).
3. Detail dompet: urutan ringkasan, grafik, tombol arsip, lalu transaksi. Tombol "Arsipkan" tidak boleh terlihat sebagai tombol utama.
4. Form dompet: kelompokkan field jadi `AppCard` bermakna.
5. Berkas ini sudah 377 baris. Pecah `WalletFormScreen` ke `WalletFormScreen.kt` bila bertambah.

Cek visual: Dompet kosong (belum ada dompet), satu dompet, banyak dompet, detail dompet kosong dan berisi.

### Tahap 4. Transaksi dan form transaksi

Branch: `revamp/4-transaksi`. Berkas: `feature/transactions/TransactionsScreen.kt`, `TransactionFormScreen.kt`, `core/ui/components/TransactionList.kt`.

Tugas:
1. Ringkasan periode di atas daftar: rapikan, hapus `height(8.dp)` lepas (`TransactionsScreen.kt:262`) ke token bila memang jarak.
2. Filter: chip dan pencarian rapi, hasil kosong memakai pesan "tidak ada hasil", bukan aksi membuat.
3. `TransactionRow`: pastikan nominal, wallet, dan kategori tidak terpotong pada nama panjang.
4. Form: kartu per kelompok (nominal; dompet dan kategori; tanggal dan catatan; lampiran), `BottomActionBar` dengan satu tombol Simpan.

Cek visual: daftar kosong, daftar banyak, form dengan error, form dengan lampiran.

### Tahap 5. Masa depan

Branch: `revamp/5-masa-depan`. Berkas: `feature/future/*`.

Tugas:
1. `FutureScreen`: ringkasan tiga kartu (sudah), grafik `GroupedBarChart` 4 bulan tampil, `AdviceRow`, daftar bulan, rencana pemasukan dan pengeluaran. Cek jarak antar bagian.
2. `FutureMonthScreen`: kartu per kelompok (pemasukan, pengeluaran, hutang), saklar dan tombol "−" di bawah badge, teks tidak terpotong.
3. `PlanMonthToggles.kt`, form rencana pemasukan dan pengeluaran: samakan dengan pola form di Tahap 4.
4. Hindari berkas lebih dari ±400 baris (`FutureScreen.kt` 352, `FutureMonthScreen.kt` 349).

Cek visual: status READY, NEEDS_PLAN, EXPIRED; bulan dengan banyak badge; mode gelap.

### Tahap 6. Hutang

Branch: `revamp/6-hutang`. Berkas: `feature/hutang/*` (`HutangScreen.kt`, `DebtDetailScreen.kt`, `DebtFormScreen.kt`, `HutangVisuals.kt`, `HutangOverview.kt`, `HutangRows.kt`).

Tugas:
1. Ringkasan hutang: satu kartu per angka seperti di Masa depan.
2. Baris hutang: judul kreditur, nominal, badge jatuh tempo satu baris (`BadgeScrollRow` bila banyak), `Chevron`.
3. Detail hutang: kelompokkan riwayat bayar, aksi bayar dan batalkan.
4. Grafik hutang: tinggi `CHART_HEIGHT` boleh tetap.

Cek visual: tanpa hutang, hutang sekali bayar, hutang cicilan, lunas.

### Tahap 7. Pengaturan dan layar turunannya

Branch: `revamp/7-pengaturan`. Berkas: `feature/settings/*`, `feature/about/AboutScreen.kt`.

Tugas:
1. `SettingsScreens.kt`: daftar menu dengan `NavRow`, jarak `SectionLabel` seragam.
2. `AppearanceScreen`, `SecurityScreen`, `DataScreens`, `AiScreens`, `CredentialFormScreen`, `CategoriesScreen`: samakan `DetailScaffold`, kelompok `SectionCard`, dan `InfoNote`.
3. `AboutScreen` dan `UpdateSection`: kartu pembaruan rapi, catatan rilis tidak meluap.
4. `CategoriesScreen.kt` (349 baris): `height(232.dp)` pada pemilih ikon adalah tinggi daftar, boleh tetap.

Cek visual: tiap sub-layar Pengaturan, terang dan gelap.

### Tahap 8. Chat

Branch: `revamp/8-chat`. Berkas: `feature/chat/*`.

Tugas:
1. Gelembung pesan, kartu hasil alat (`ToolWidgets.kt`), dan composer: jarak, sudut, dan kontras.
2. Pastikan composer tidak menutupi pesan terakhir dan keyboard tidak merusak tata letak.
3. `height(220.dp)` di `ChatScreen.kt:108` adalah tinggi area glow, boleh tetap.

Cek visual: percakapan kosong, percakapan panjang, mode suara, keyboard terbuka.

### Tahap 9. Transaksi berulang, impian, batas pengeluaran

Branch: `revamp/9-rencana-lain`. Berkas: `feature/recurring/*`, `feature/goals/*`, `feature/limits/*`.

Tugas:
1. Daftar dan form: pola kartu, badge, dan kosong seragam dengan tahap sebelumnya.
2. Satu tombol utama per layar.

Cek visual: kosong dan berisi untuk ketiganya.

### Tahap 10. Kunci, onboarding, dan penutup

Branch: `revamp/10-penutup`. Berkas: `feature/lock/LockScreen.kt`, `feature/onboarding/Onboarding.kt`.

Tugas:
1. Layar penuh sesuai design-system §5.4: `IconBadge(size = BadgeSize.Hero)`, tombol utama selebar layar.
2. `Onboarding.kt:136-141` (titik indikator 24/8 dp): boleh tetap, atau pindahkan ke token bila sudah ada.
3. Jalankan ulang audit §3.1 untuk **seluruh** `feature/` dan catat hasilnya di PR.
4. Perbarui `docs/design-system.md` (§15 Riwayat keputusan) dan `CLAUDE.md` bila ada aturan yang berubah.
5. Jalankan seluruh tes: `.\scripts\test-avd.ps1` (menghapus data emulator, jalankan terakhir).

## 5. Selesai bila

- Semua tahap sudah di-PR dan disetujui pemilik.
- Audit §3.1 untuk seluruh `feature/` bersih.
- Build, 386+ tes unit, dan lint tanpa temuan baru.
- Pemilik sudah melihat screenshot tiap layar utama, terang dan gelap.
- Tidak ada perubahan pada `Theme.kt`, logika, navigasi, skema database, atau format cadangan.

## 6. Hal yang sudah diketahui (jangan diulang)

- Audit 2026-10-27: tidak ada `Color(0x…)` dan tidak ada komponen Material mentah di `feature/`. Hanya 16 nilai `.dp`, hampir semua tinggi grafik atau ketebalan garis.
- `BalanceChart` sudah dihapus. Penggantinya `GroupedBarChart` (Masa depan dan Dompet).
- Ikon mata sembunyikan saldo sudah di baris nominal pada `BalanceHero`. Bila angka sangat panjang, ukurannya turun bertahap (28 sp lalu 22 sp).
- Saat `adb` mencetak output panjang, jangan potong dengan `Select-Object -First`. Itu pernah membuat APK lama terpasang.
- Satu ViewModel per berkas, layar tidak menyimpan kelas ViewModel (lihat `CLAUDE.md`).
