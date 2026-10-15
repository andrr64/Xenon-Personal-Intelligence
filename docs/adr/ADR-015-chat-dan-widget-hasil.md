# ADR-015: Tab Chat dengan widget hasil per tool

**Status:** Proposed (belum diuji di perangkat)
**Tanggal:** 2026-10-15
**Pemutus:** Derza Andreas (usulan: asisten kode)

## Context
Asisten (ADR-012/013/014) awalnya hidup di satu layar "Perintah suara" yang diakses dari ikon di Beranda, dengan satu hasil pada satu waktu dan konfirmasi lewat dialog. Pemilik menginginkan pengalaman chat sungguhan sebagai menu tetap di bottom navbar, dan setiap tool punya widget hasilnya sendiri.

## Decision
1. **Tab Chat** di bottom navbar (di tengah: Beranda, Dompet, **Chat**, Transaksi, Pengaturan). Ikon mikrofon di Beranda membuka tab ini. Layar "Perintah suara" lama dihapus; suara menjadi tombol di kolom tulis.
2. **Riwayat hanya di memori.** `ChatViewModel` hidup di `UnlockedScope`, jadi riwayat bertahan antar tab selama aplikasi terbuka dan hilang saat terkunci atau ditutup. Tidak ada percakapan keuangan yang ditulis ke disk. Penyimpanan riwayat (terenkripsi) adalah keputusan terpisah bila dibutuhkan.
3. **Konfirmasi di dalam percakapan.** Tool yang menulis menghasilkan *usulan*: gelembung berisi widget ringkasan dengan tombol Batal/Simpan, menggantikan dialog. Invarian tetap: hanya usulan berstatus PENDING yang bisa dijalankan, sekali saja; pesan baru otomatis membatalkan usulan yang menunggu; usulan lama tidak bisa dihidupkan lagi. Usulan dari model bahasa ditandai.
4. **Widget hasil per tool.** Setiap jenis `ToolReply` dan `ToolPreview` dirender oleh satu widget (`feature/chat/ToolWidgets.kt`). `when` pada sealed interface sengaja tanpa `else`, sehingga tool baru dengan jenis hasil baru tidak lolos kompilasi sebelum widgetnya dibuat. Widget memakai komponen design system (`AmountText`, `FlowTiles`, `BalanceHero`, `StatusPill`, `KeyValueRow`, dst.).
5. **Komponen inti baru** di `core/ui/components/Chat.kt`: `ChatBubble`, `ChatBubbleText`, `ChatComposer` (sesuai aturan design system: komponen baru ditambah di sana dulu).
6. **Kontrol AI di header chat.** Subjudul menunjukkan "Dipahami di ponsel ini" atau "AI membantu memahami"; ikon AI membuka alur izin eksplisit ADR-014.
7. **Satu tombol Primary.** Hanya usulan terbuka yang punya tombol Simpan (Primary); usulan lama berubah menjadi label status.

## Options Considered

### Opsi A: Chat sebagai tab dengan widget per jenis hasil (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| UX | Percakapan alami, hasil kaya, konfirmasi kontekstual |
| Privasi | Riwayat tidak menyentuh disk |
| Biaya | Satu widget per jenis hasil baru (dijaga kompilator) |

### Opsi B: Tetap satu layar dengan dialog
**Kontra:** tidak ada konteks percakapan; tidak sesuai arah "personal intelligence".

### Opsi C: Riwayat disimpan di database terenkripsi
**Pro:** percakapan bertahan. **Kontra:** menambah skema dan migrasi, memperluas data sensitif di disk; ditunda sampai ada kebutuhan nyata.

## Trade-off Analysis
Riwayat sementara mengorbankan kemampuan melanjutkan percakapan setelah aplikasi dikunci demi privasi dan kesederhanaan.

## Consequences
- Mudah: menambah tool dengan widget baru; tes ViewModel tanpa Android.
- Sulit: tidak ada riwayat lintas sesi; asisten belum menjawab konteks percakapan sebelumnya (tiap pesan berdiri sendiri).
- Ditinjau ulang bila: percakapan multi-giliran, penyimpanan riwayat, atau tampilan tablet.

## Action Items
1. [x] Tab Chat, `ChatViewModel`, `ChatScreen`, `ToolWidgets`, komponen `Chat.kt`, tes ViewModel.
2. [ ] Uji di perangkat: keyboard dan bottom navbar, auto-scroll, tampilan widget terang/gelap, alur izin mikrofon dari tab.
3. [ ] Putuskan penyimpanan riwayat dan konteks multi-giliran bila dibutuhkan.
