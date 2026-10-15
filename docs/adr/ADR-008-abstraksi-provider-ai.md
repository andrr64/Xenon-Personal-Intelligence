# ADR-008: `AiProvider`, satu provider aktif, tiga adapter

**Status:** Accepted
**Tanggal:** 2026-10-14
**Pemutus:** Derza Andreas

## Context
Pengguna ingin menyimpan API key untuk Gemini, OpenAI, Claude, dan OpenRouter, dengan base URL kustom opsional, dan memastikan koneksinya berhasil. Pemilik memutuskan: **cukup terkoneksi ke API AI dulu** (tanpa fitur AI untuk pengguna di 1.0.0), dan **hanya satu provider pada satu waktu**, yang bisa diganti di Setting.

## Decision
1. Antarmuka `AiProvider { listModels, complete }` dengan request netral-provider (`AiRequest`).
2. **Tiga implementasi:** `OpenAiCompatibleClient` (OpenAI, OpenRouter, `CUSTOM_OPENAI`), `AnthropicClient`, `GeminiClient`.
3. **Satu provider aktif** (`activeProvider` di preferensi). Setiap provider menyimpan daftar key dan modelnya sendiri.
4. **Model** dipilih di tingkat provider (`ai_provider_configs`), diambil dari `listModels` atau diketik manual; tidak ada daftar model yang ditulis tetap di kode.
5. **Base URL kustom** per key: hanya `https`, host ditampilkan saat menyimpan, tidak pernah terisi otomatis dari sumber lain.
6. Gemini memakai header `x-goog-api-key`, bukan parameter query.
7. Pada 0.1.0, tombol **Tes** per key adalah satu-satunya pemakai AI. *(Diperbarui oleh ADR-014: asisten Chat memakai pool yang sama atas izin eksplisit pengguna.)*

## Options Considered

### Opsi A: Interface + 3 adapter + satu provider aktif (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Kompleksitas | Rendah–sedang |
| Privasi | Data hanya ke satu pihak |
| Perluasan | Tambah provider = satu kelas baru |

### Opsi B: Pustaka multi-LLM pihak ketiga
**Pro:** cepat. **Kontra:** kontrol dan keamanan key berkurang; ketergantungan besar untuk 4 endpoint.

### Opsi C: Pool lintas provider
**Pro:** ketahanan maksimal. **Kontra:** data bisa berpindah ke provider lain tanpa sepengetahuan pengguna; kemampuan model berbeda — ditunda (backlog).

### Opsi D: Proxy backend sendiri
**Kontra:** bertentangan dengan ADR-001.

## Trade-off Analysis
Satu provider aktif mengorbankan sedikit ketahanan demi privasi yang mudah dijelaskan dan perilaku yang seragam.

## Consequences
- Mudah: pengguna tahu persis ke mana data AI pergi; adapter terisolasi dan mudah diuji.
- Sulit: bila provider aktif mati total, pengguna harus mengganti provider secara manual.
- Ditinjau ulang bila: pengguna meminta failover lintas provider (butuh persetujuan eksplisit + ADR baru).
- 🔎 Detail endpoint, header, dan nama field harus diverifikasi ke dokumentasi resmi saat implementasi.

## Action Items
1. [ ] `AiProvider`, tiga adapter, `UrlRules`, `ErrorClassifier` (M8).
2. [ ] Tes `MockWebServer` per provider (dokumen 05 §12).
3. [ ] Redaksi header sensitif pada logging.
