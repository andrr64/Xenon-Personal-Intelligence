# 08 · Asisten AI (pondasi modular)

> Dokumen ini adalah **peta pondasi asisten**: siapa bertanggung jawab atas apa, apa yang tidak boleh dilanggar, dan cara menambah kemampuan. Keputusan di baliknya: [ADR-012](../adr/ADR-012-perintah-suara.md) (suara dan privasi), [ADR-013](../adr/ADR-013-arsitektur-asisten-modular.md) (pemisahan modul), [ADR-014](../adr/ADR-014-llm-sebagai-pengusul-perintah.md) (LLM sebagai pengusul), dan [ADR-015](../adr/ADR-015-chat-dan-widget-hasil.md) (tab Chat dan widget hasil). Visi jangka panjang: asisten pribadi yang lebih besar (kerja sama banyak modul data), jadi pondasinya sengaja tidak terikat ke suara, ke Bahasa Indonesia, atau ke keuangan saja.

## 1. Alur satu permintaan

```
 Modalitas (input)          Pemahaman                Pengaman                Kemampuan
┌────────────────┐   ┌───────────────────┐   ┌──────────────────┐   ┌───────────────────┐
│ SpeechToText   │   │ ResolverChain     │   │ ToolCallValidator│   │ QueryTool.query   │ -> jawab langsung
│ (on-device)    │──►│  1. RuleBased     │──►│ ConfirmationPolicy│──►│ ActionTool.prepare│ -> ringkasan
│ atau ketikan   │   │  2. LLM (opt-in)  │   │ (lantai oleh Risk)│   │      ↓ setuju     │
└────────────────┘   └───────────────────┘   └──────────────────┘   │ ActionTool.commit │ -> menulis
   Utterance          ToolCall (+ batas data)    NeedsConfirmation   └───────────────────┘
                                   Assistant (orkestrator) ─► AssistantObserver (kejadian tanpa isi)
```

Semua ini ada di `domain/assistant/` dan tidak tahu Android. UI (`feature/chat`) dan mikrofon (`data/speech`) hanyalah modalitas yang memanggil `Assistant`.

## 1b. Kemampuan bawaan

| Tool | Jenis / Risk | Contoh ucapan |
|------|--------------|---------------|
| `catat_transaksi` | `ActionTool` / WRITE | "Catat pengeluaran 25 ribu untuk makan siang", "Catat uang masuk 100 ribu" |
| `tambah_dompet` | `ActionTool` / WRITE | "Buat dompet baru bernama Mandiri dengan saldo 500 ribu" |
| `lihat_ringkasan` | `QueryTool` / READ | "Berapa pengeluaran hari ini", "Pemasukan kuartal ini", "Ringkasan kuartal 2", "Pengeluaran minggu lalu" |
| `lihat_saldo` | `QueryTool` / READ | "Berapa saldo saya", "Saldo BCA" |

Periode ringkasan: hari ini, kemarin, minggu ini/lalu, bulan ini/lalu (atau nama bulan), kuartal ini/lalu (atau kuartal 1-4), tahun ini/lalu; opsional difokuskan ke pengeluaran atau pemasukan saja.

## 2. Modul dan tanggung jawabnya

| Modul | Berkas | Tanggung jawab | Tidak boleh |
|-------|--------|----------------|-------------|
| **Kontrak** | `Contracts.kt` | `ToolSpec`, `ToolCall`, `Risk`, `ToolReply`, `Problem`, `AssistantContext` | bergantung pada Android, suara, bahasa |
| **Kemampuan** | `Tool.kt`, `tools/` | `QueryTool` (baca), `ActionTool` (prepare + commit), `ToolRegistry` | tahu cara mengenali kalimat |
| **Pemahaman** | `understanding/`, `understanding/llm/` | `IntentResolver`, `ResolverChain`, `RuleBasedResolver`, aturan Indonesia, pembaca nominal, `LlmIntentResolver` | menulis data, memanggil repositori keuangan |
| **Pengaman** | `ToolCallValidator.kt`, `Policy.kt`, `Assistant.kt` | validasi skema, jenjang konfirmasi, lantai `Risk` | dilewati oleh resolver mana pun |
| **Konteks** | `Policy.kt` (`AssistantContextProvider`) | mengumpulkan data yang dilihat asisten | dipanggil dari tool secara langsung |
| **Pengamat** | `Policy.kt` (`AssistantObserver`) | menerima kejadian (nama tool, sumber, batas data) | menerima isi ucapan atau nominal |
| **Modalitas** | `domain/speech`, `data/speech`, `feature/chat` | suara ke teks, tab Chat, izin, riwayat di memori | memilih tool atau melewati konfirmasi |
| **Widget hasil** | `feature/chat/ToolWidgets.kt` | satu widget per jenis `ToolReply`/`ToolPreview` | `else` pada `when` (agar jenis baru wajib punya widget) |

## 3. Invarian (dijaga tes, bukan hanya disiplin)

1. **Tidak ada penulisan tanpa persetujuan.** `ActionTool.commit` hanya dipanggil `Assistant.confirm`. `NeedsConfirmation` punya konstruktor `internal`, jadi UI tidak bisa memalsukannya. (`AssistantTest`, `AssistantContractTest.no_example_writes_without_confirmation`)
2. **Jenis tool harus cocok dengan `Risk`.** `QueryTool` wajib `READ`; `ActionTool` tidak boleh `READ`; `ToolRegistry` menolak sisanya. `DESTRUCTIVE` selalu `STRICT`, apa pun kebijakannya; kebijakan hanya bisa memperketat. (`AssistantArchitectureTest`)
3. **Resolver `REMOTE` tidak pernah dipanggil** kecuali izin eksplisit pengguna (`ResolverChain.allowRemote`), dan selalu setelah resolver lokal. Jangan hapus penanda `DataBoundary` dari resolver baru.
4. **Keluaran resolver tidak dipercaya.** Argumen divalidasi terhadap `ToolSpec` (tipe, enum, rentang, wajib, argumen asing) sebelum tool disentuh. Tool tetap memeriksa aturan bisnisnya sendiri (mis. `TransactionRules`).
5. **Setiap contoh di `ToolSpec.examples` harus menuju tool-nya sendiri**, dan setiap tool bawaan harus punya aturan bahasa. (`AssistantContractTest`)
6. **Model hanya mengusulkan.** `LlmIntentResolver` tidak punya jalan lain selain mengembalikan `ToolCall`; keyakinannya ditetapkan kode, nama tool harus terdaftar, dan semua pagar 1-5 berlaku. Aturan lokal dicoba lebih dulu; data hanya keluar bila aturan gagal dan izin menyala. Isi yang dikirim: ucapan, skema tool, tanggal, nama dompet dan kategori; tidak pernah saldo, riwayat, PIN, atau API key. (`LlmIntentResolverTest`)
7. **Pengamat tidak melihat isi.** `AssistantEvent` hanya memuat nama tool, sumber, dan batas data; kegagalan pengamat tidak menghentikan alur.
8. **Uang tetap `Long`** (ADR-004). `BigDecimal` di pembaca nominal hanya perantara untuk "2,5 juta".

## 4. Cara menambah kemampuan baru

1. Buat kelas di `tools/`: `QueryTool` bila hanya membaca, `ActionTool` bila mengubah data. Isi `ToolSpec` selengkap mungkin (nama `snake_case`, deskripsi, parameter bertipe, `Risk`, contoh ucapan). Gunakan **repositori** yang sudah ada, jangan akses database langsung.
2. Daftarkan di `DefaultTools.registry`.
3. Tambahkan `RuleMatcher` di `understanding/rules/IndonesianRules.kt` (atau modul bahasa baru) dan daftarkan di `IndonesianRules.default()`.
4. Jalankan `AssistantContractTest`: ia sudah memeriksa contoh, dokumentasi, jenjang konfirmasi, dan cakupan aturan. Tambahkan tes perilaku untuk logika baru.
5. Buat widget hasilnya di `feature/chat/ToolWidgets.kt`: jenis `ToolReply`/`ToolPreview` baru tidak akan lolos kompilasi sebelum `ReplyWidget`/`PreviewWidget` menanganinya. Pakai komponen design system.
6. Tool otomatis ikut dikirim ke LLM lewat `ToolSpec`; isi deskripsi dan parameter dengan jelas karena itulah yang dibaca model.
7. Tambahkan teks di `strings.xml` (domain tidak memuat kalimat untuk pengguna).

Kemampuan yang menghapus atau tidak bisa dibatalkan: `Risk.DESTRUCTIVE`, dan UI akan menampilkannya sebagai konfirmasi merusak.

## 5. Titik perluasan yang sudah disiapkan

| Kebutuhan masa depan | Titik pasang | Yang tidak perlu diubah |
|----------------------|--------------|-------------------------|
| Mengganti cara LLM dipanggil (tool calling native, penyedia on-device) | Implementasi `LlmCompletion` atau resolver baru; `ToolSpec` sudah berbentuk skema fungsi | Tool, validator, konfirmasi, UI |
| Bahasa/dialek lain | `RuleMatcher` baru atau resolver baru | Tool, orkestrator |
| Modul data baru (kalender, catatan, kesehatan) | Potongan baru di `AssistantContext` + `AssistantContextProvider`, tool baru | Orkestrator, resolver lain |
| Percakapan banyak langkah / memori | Lapisan di atas `Assistant` (state sesi) yang memanggil `interpret`/`confirm` | Kontrak tool |
| Suara keluar (TTS), modalitas lain (widget, notifikasi) | Modalitas baru yang memanggil `Assistant` | Seluruh `domain/assistant` |
| Log audit lokal | `AssistantObserver` yang menyimpan kejadian | Orkestrator |

## 6. Yang sengaja belum ada

- **Percakapan multi-giliran dan memori**: setiap ucapan berdiri sendiri. Bentuk state sesi sebaiknya diputuskan lewat ADR sendiri bila dibutuhkan.
- **Pemanggilan beberapa tool dalam satu ucapan** dan **rencana bertahap**: orkestrator memilih satu `ToolCall`.
- **Percakapan klarifikasi dengan AI**: bila model kurang paham, hasilnya "belum dikenali"; belum ada tanya-jawab lanjutan.
- **Pengunduhan paket bahasa on-device** dari dalam aplikasi (lihat ADR-012).
