# ADR-014: LLM sebagai pengusul perintah ("model mengusulkan, kode memutuskan")

**Status:** Proposed (belum diuji dengan penyedia sungguhan di perangkat)
**Tanggal:** 2026-10-15
**Pemutus:** Derza Andreas (usulan: asisten kode)

## Context
Aturan bahasa lokal (ADR-012/013) tidak memahami ucapan bebas. Pemilik ingin memakai AI yang sudah terhubung (ADR-008/009: satu penyedia aktif, pool API key dengan failover) untuk menerjemahkan teks menjadi perintah yang dimengerti tool, dengan tetap menjaga aturan. Ucapan keuangan sensitif, dan ADR-001 menjanjikan data tidak keluar tanpa sepengetahuan pengguna.

## Decision
1. **LLM hanya mengusulkan.** `LlmIntentResolver` (`DataBoundary.REMOTE`) meminta model menjawab satu objek JSON `{"tool","args"}` dari daftar fungsi. Seluruh keputusan lain tetap di kode: nama tool harus terdaftar, argumen dipaksa string, **keyakinan ditetapkan kode (0,75), bukan dari model**, lalu `ToolCallValidator`, aturan bisnis tool (mis. `TransactionRules`, dompet harus ada dan aktif), dan konfirmasi pengguna berlaku persis seperti untuk resolver aturan.
2. **Aturan lokal dulu, AI cadangan.** Urutan `ResolverChain`: `RuleBasedResolver` lalu `LlmIntentResolver`. Bila aturan lokal sudah paham, tidak ada data yang dikirim.
3. **Izin eksplisit, bawaan mati.** Preferensi `assistant_remote_allowed`. Menyalakan memunculkan dialog yang menyebut persis apa yang dikirim; mematikan berlaku langsung. Tanpa izin, `ResolverChain` tidak memanggil resolver REMOTE sama sekali (diuji).
4. **Minimisasi data.** Dikirim hanya bila aturan lokal gagal dan izin ada: teks perintah (dibersihkan, maks. 300 karakter), skema tool, tanggal hari ini, nama dompet aktif dan nama kategori aktif (dibersihkan, dibatasi). **Tidak pernah**: saldo, riwayat atau nominal transaksi tersimpan, PIN, API key, dompet terarsip.
5. **Anti-injeksi berlapis.** Ucapan dibungkus `<perintah>…</perintah>` dengan penanda penutup dibuang dan karakter kontrol dihapus; prompt sistem menyatakan isinya data, bukan instruksi; nama dompet/kategori tidak bisa menyisipkan baris. Karena prompt tidak bisa dijadikan satu-satunya pagar, pagar sebenarnya adalah langkah 1: model yang sepenuhnya dibajak pun hanya bisa mengusulkan tool terdaftar dengan argumen sah, dan aksi yang menulis tetap menunggu persetujuan.
6. **Transparansi.** `NeedsConfirmation.origin` memberi tahu UI siapa yang memahami ucapan; dialog menambahkan catatan "dipahami oleh AI, periksa kembali" untuk usulan model.
7. **Gagal diam-diam menjadi "belum dikenali".** Jaringan, kuota, JSON rusak, atau model belum dipilih membuat resolver mengembalikan `NoMatch`, bukan galat; UI memberi petunjuk bila izin menyala tetapi model belum dipilih.
8. **Lapisan data.** `AiAdapter.complete` untuk OpenAI-compatible, Anthropic, dan Gemini (kunci tetap di header), dan `AiRepository.completeText` yang memakai failover dan status key yang sama dengan tombol Uji pool. Tes `MockWebServer` per format.

## Options Considered

### Opsi A: LLM sebagai pengusul di belakang aturan lokal (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Privasi | Opt-in, data minimal, hanya bila aturan lokal gagal |
| Keamanan | Model tak punya jalan ke aksi selain lewat validator dan konfirmasi |
| Cakupan | Memahami ucapan bebas; bergantung pada kualitas model dan jaringan |

### Opsi B: Tool calling native tiap penyedia (`tools`/`function_calling`)
**Pro:** keluaran lebih terstruktur. **Kontra:** tiga format berbeda untuk dirawat, dukungan tidak seragam di OpenRouter/endpoint kustom. JSON-di-prompt dengan pembacaan toleran dan validasi ketat lebih portabel; bisa dimigrasi nanti karena kontraknya (`ToolSpec`) sudah berbentuk skema fungsi.

### Opsi C: LLM sebagai resolver utama
**Kontra:** semua ucapan keluar dari ponsel, biaya dan latensi di setiap perintah, tak bisa dipakai offline.

### Opsi D: Model boleh langsung mengeksekusi tool
**Kontra:** bertentangan dengan prinsip dasar; satu injeksi prompt bisa menulis data.

## Trade-off Analysis
Sedikit kemampuan (bergantung pada JSON dari model dan pada aturan lokal yang dicoba lebih dulu) ditukar dengan jaminan bahwa pagar keselamatan tidak bergantung pada perilaku model.

## Consequences
- Mudah: menukar penyedia lewat Setting AI; menambah tool otomatis tampil di prompt dan ikut divalidasi.
- Sulit: kualitas bergantung model; JSON di-prompt kadang rusak (jatuh ke "belum dikenali"); nama dompet/kategori tetap terkirim ke penyedia saat dipakai.
- Ditinjau ulang bila: percakapan multi-giliran, tool dengan data lebih sensitif (mis. catatan teks bebas), atau penyedia on-device.

## Action Items
1. [x] `LlmIntentResolver`, `LlmPrompt`, `RepositoryLlm`, izin di preferensi, kartu izin dan dialog di layar suara.
2. [x] `AiAdapter.complete` x3, `AiRepository.completeText`, tes adapter dan tes keselamatan (injeksi, validasi, tanpa izin).
3. [ ] Uji dengan penyedia sungguhan: kualitas JSON, perilaku model "reasoning" (token habis sebelum jawaban), latensi.
4. [ ] Pertimbangkan structured output/tool calling native per penyedia bila JSON-di-prompt kurang andal.
5. [ ] Pertimbangkan batas pemakaian harian dan indikator biaya bila dipakai sering.
