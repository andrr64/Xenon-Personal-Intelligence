# 05 — API Key AI, Tombol Tes, dan Pindah Key Otomatis

> **Intinya:** pengguna memilih **satu provider aktif** (Gemini, OpenAI, Claude, atau OpenRouter), lalu mengisi satu atau lebih **API key** untuk provider itu. Setiap key punya tombol **Tes**. Kalau sebuah key kena limit, aplikasi otomatis memakai key berikutnya milik provider yang sama.
> Pada 0.1.0 yang dibuat adalah **koneksi yang terbukti berfungsi**. Sejak 0.1.2, pool key yang sama juga dipakai asisten Chat sebagai cadangan pemahaman perintah, hanya bila pengguna mengizinkan (lihat [08](08-asisten-ai.md) dan ADR-014).

## 1. Analogi: beberapa kartu pulsa, satu operator

Bayangkan punya tiga kartu pulsa dari **operator yang sama**. Kalau pulsa kartu pertama habis, kamu pakai kartu kedua tanpa mengganti operator. Kalau kartu ditolak karena rusak, kamu tandai rusak dan pakai yang lain. Kalau internet mati, kamu tidak membuang kartu satu per satu; kamu sadar masalahnya ada di jaringan.

## 2. Komponen

| Komponen | File | Tugas |
|----------|------|-------|
| `AiProvider` | `data/ai/AiProvider.kt` | Antarmuka: `listModels`, `complete` |
| `OpenAiCompatibleClient` | `data/ai/OpenAiCompatibleClient.kt` | Melayani **OpenAI**, **OpenRouter**, dan `CUSTOM_OPENAI` (format sama) |
| `AnthropicClient` | `data/ai/AnthropicClient.kt` | Claude |
| `GeminiClient` | `data/ai/GeminiClient.kt` | Gemini |
| `ErrorClassifier` | `data/ai/ErrorClassifier.kt` | Mengubah respons/exception menjadi jenis error yang seragam |
| `CredentialPool` | `data/ai/CredentialPool.kt` | Memilih key yang tersedia, mencatat status (di bawah `Mutex`) |
| `FailoverExecutor` | `data/ai/FailoverExecutor.kt` | Menjalankan permintaan, memindah key bila perlu |
| `UrlRules` | `data/ai/UrlRules.kt` | Memvalidasi dan menormalkan base URL |
| `TestAiCredential` | `domain/usecase/` | Alur tombol Tes |

Hanya **3 implementasi** untuk 4 provider (+1 kustom) karena OpenAI dan OpenRouter berformat sama.

## 3. Model data

```kotlin
enum class ProviderId { GEMINI, OPENAI, CLAUDE, OPENROUTER, CUSTOM_OPENAI }
enum class CredentialStatus { ACTIVE, COOLING_DOWN, EXHAUSTED, INVALID }

data class AiCredential(
    val id: Long, val provider: ProviderId, val label: String,
    val apiKey: String,                 // rahasia: jangan di-log, jangan di toString
    val baseUrl: String?,               // null = alamat resmi
    val priority: Int, val enabled: Boolean,
    val status: CredentialStatus, val cooldownUntil: Long?, val failCount: Int,
    val lastError: String?, val lastUsedAt: Long?,
) { override fun toString() = "AiCredential(id=$id, provider=$provider, label=$label)" }   // key disembunyikan

data class AiRequest(val system: String?, val messages: List<AiMessage>, val maxTokens: Int, val temperature: Double? = null)
data class AiMessage(val role: AiRole, val text: String)    // AiRole: USER, ASSISTANT
data class AiResponse(val text: String, val model: String, val latencyMs: Long)

enum class AiErrorKind { RATE_LIMITED, QUOTA_EXHAUSTED, AUTH_INVALID, TRANSIENT, MODEL_NOT_FOUND, NETWORK, CLIENT_ERROR }
data class AiFailure(val kind: AiErrorKind, val httpStatus: Int?, val retryAfterMillis: Long?, val safeMessage: String)

sealed interface AiResult<out T> { data class Ok<T>(val v: T) : AiResult<T>; data class Fail(val f: AiFailure) : AiResult<Nothing> }
```

`safeMessage` **tidak pernah** memuat API key atau isi prompt.

Aturan "satu provider": semua query pool selalu memakai `provider = activeProvider`.

## 4. Antarmuka provider dan alamat

```kotlin
interface AiProvider {
    val id: ProviderId
    val defaultBaseUrl: String
    suspend fun listModels(cred: AiCredential): AiResult<List<ModelInfo>>
    suspend fun complete(req: AiRequest, cred: AiCredential, model: String): AiResult<AiResponse>
}
```

> 🔎 **VERIFIKASI** semua path, header, dan nama field di bawah terhadap dokumentasi resmi terbaru sebelum dikode. Tabel ini adalah titik awal, bukan sumber kebenaran.

| Provider | Alamat dasar bawaan | Path `complete` | Path `listModels` | Autentikasi |
|----------|---------------------|-----------------|-------------------|-------------|
| OpenAI | `https://api.openai.com/v1` | `/chat/completions` | `/models` | `Authorization: Bearer <key>` |
| OpenRouter | `https://openrouter.ai/api/v1` | `/chat/completions` | `/models` | `Authorization: Bearer <key>` |
| CUSTOM_OPENAI | wajib diisi pengguna | `/chat/completions` | `/models` | `Authorization: Bearer <key>` |
| Claude | `https://api.anthropic.com` | `/v1/messages` | `/v1/models` | `x-api-key: <key>` dan `anthropic-version: 2023-06-01` |
| Gemini | `https://generativelanguage.googleapis.com` | `/v1beta/models/{model}:generateContent` | `/v1beta/models` | header `x-goog-api-key: <key>` (**bukan** `?key=`) |

Alamat akhir = `(baseUrl ?: defaultBaseUrl) + path`.

Bentuk badan permintaan (ringkas):

```text
OpenAI/OpenRouter :  {"model": M, "messages":[{"role":"system|user|assistant","content":T}], "max_tokens": N}
                     jawaban: choices[0].message.content
Claude            :  {"model": M, "max_tokens": N, "system": S, "messages":[{"role":"user","content":T}]}
                     jawaban: content[0].text
Gemini            :  {"contents":[{"role":"user","parts":[{"text":T}]}],
                      "systemInstruction":{"parts":[{"text":S}]},
                      "generationConfig":{"maxOutputTokens": N}}
                     jawaban: candidates[0].content.parts[0].text
```

Catatan: beberapa model OpenAI baru memakai `max_completion_tokens`, bukan `max_tokens`. Adapter harus menanganinya (verifikasi).

## 5. Base URL kustom (`UrlRules`)

| Aturan | Detail |
|--------|--------|
| Skema | Hanya `https` |
| Struktur | Host wajib ada; **tanpa** userinfo (`user:pass@`), tanpa query, tanpa fragment; panjang ≤ 200 |
| Normalisasi | Trim spasi; buang `/` di akhir; huruf kecil untuk skema dan host |
| Tampilan | Saat menyimpan, tampilkan host tujuan: *"API key ini akan dikirim ke `proxy.contoh.com`"* |
| Sumber | Hanya diketik pengguna. **Dilarang** diisi otomatis oleh restore, output AI, atau deep link |
| Protokol | Mengikuti adapter provider yang dipilih (OpenAI-kompatibel untuk `CUSTOM_OPENAI`) |
| Di luar v1 | `http://` (mis. Ollama di LAN), gateway dengan header/path berbeda |

## 6. Klasifikasi error (`ErrorClassifier`)

Aturan umum (cek berurutan; jenis spesifik provider menimpa aturan umum):

| Sinyal | Jenis | Keterangan |
|--------|-------|-----------|
| Tidak ada koneksi (`UnknownHostException`, `ConnectException`, tidak ada jaringan tervalidasi) | `NETWORK` | Tidak mengubah status key |
| `SocketTimeoutException` saat perangkat online | `TRANSIENT` | |
| HTTP 401, 403 | `AUTH_INVALID` | |
| HTTP 402; OpenAI `insufficient_quota`; kredit OpenRouter habis | `QUOTA_EXHAUSTED` | |
| HTTP 429 (selain kuota) | `RATE_LIMITED` | Baca header `Retry-After` (detik **atau** tanggal HTTP); Gemini juga bisa mengirim `retryDelay` di badan 🔎 |
| HTTP 408, 500–599, 529 (Anthropic *overloaded*) | `TRANSIENT` | |
| HTTP 404 pada `complete` | `MODEL_NOT_FOUND` | Model dipilih di tingkat provider |
| HTTP 400, 413, 422 | `CLIENT_ERROR` | Prompt terlalu panjang, parameter salah |
| Lainnya | `CLIENT_ERROR` | |

Kode error khusus tiap provider (mis. `RESOURCE_EXHAUSTED` Gemini yang bisa berarti per-menit atau per-hari) **harus diuji per provider** dengan `MockWebServer`. Jika ragu antara limit-per-menit dan kuota, pilih `RATE_LIMITED` (tangga cooldown akhirnya mencapai 1 jam).

## 7. Status sebuah key

```
                      sukses / Tes sukses
          ┌──────────────────────────────────────────────┐
          ▼                                               │
     ┌─────────┐  RATE_LIMITED   ┌───────────────┐  waktu lewat
     │ ACTIVE  │ ───────────────►│ COOLING_DOWN  │ ──────────────► (dianggap ACTIVE lagi)
     │         │                 └───────────────┘
     │         │  QUOTA_EXHAUSTED ┌───────────────┐  +6 jam atau Tes sukses
     │         │ ────────────────►│  EXHAUSTED    │ ──────────────► ACTIVE
     │         │                 └───────────────┘
     │         │  AUTH_INVALID    ┌───────────────┐  edit key atau Tes sukses
     │         │ ────────────────►│   INVALID     │ ──────────────► ACTIVE
     └─────────┘                 └───────────────┘
```

**Cooldown RATE_LIMITED:** pakai `Retry-After` jika ada. Jika tidak, tangga `failCount`: 0 → 30 detik, 1 → 2 menit, 2 → 10 menit, ≥ 3 → 1 jam. `failCount` naik tiap kegagalan beruntun dan **kembali 0 saat sukses**.

Status `COOLING_DOWN` dibaca "malas": jika `cooldownUntil ≤ sekarang`, key dianggap tersedia tanpa perlu tugas latar belakang.

**Key tersedia** bila: milik `activeProvider`, `enabled`, status bukan `INVALID`/`EXHAUSTED` (atau `EXHAUSTED` yang `cooldownUntil` sudah lewat), dan `cooldownUntil ≤ sekarang`. Diurutkan `priority` naik, lalu `id`.

## 8. `FailoverExecutor`: algoritma lengkap

```kotlin
suspend fun execute(req: AiRequest): AiResult<AiResponse> {
    if (!connectivity.isOnline()) return fail(NETWORK)            // jangan menyentuh key
    val provider = prefs.activeProvider
    val model = configRepo.modelOf(provider) ?: return fail(CLIENT_ERROR, "Model belum dipilih")
    val deadline = clock.nowMillis() + 60_000
    val tried = mutableSetOf<Long>()

    repeat(MAX_ATTEMPTS /* 4 */) {
        val cred = pool.acquire(provider, exclude = tried, now = clock.nowMillis())   // di bawah Mutex
            ?: return noKeyAvailable(pool.earliestRetryAt(provider))
        tried += cred.id

        var result = adapter(provider).complete(req, cred, model)
        // TRANSIENT: ulangi SEKALI pada key yang sama (jeda ±500 ms + jitter)
        if (result.kindOrNull() == TRANSIENT) { delay(500 + jitter()); result = adapter(provider).complete(req, cred, model) }

        when (val kind = result.kindOrNull()) {
            null             -> { pool.markSuccess(cred); return result }
            NETWORK          -> return result                       // status key tidak diubah
            CLIENT_ERROR,
            MODEL_NOT_FOUND  -> return result                       // key lain akan gagal sama
            RATE_LIMITED     -> pool.coolDown(cred, result.retryAfterOrLadder(cred))
            QUOTA_EXHAUSTED  -> pool.exhaust(cred, until = clock.nowMillis() + 6.hours)
            AUTH_INVALID     -> pool.invalidate(cred)
            TRANSIENT        -> pool.coolDown(cred, 30.seconds)
        }
        if (clock.nowMillis() > deadline) return fail(TRANSIENT, "Waktu habis")
    }
    return allFailed(pool.summary(tried))
}
```

Sifat-sifat penting:
- **Terbatas:** maksimal 4 key per permintaan dan 60 detik total. Satu permintaan tidak boleh "membakar" semua key.
- **Atomik:** `acquire` dan penandaan status berada di bawah satu `Mutex` dan ditulis ke database; dua permintaan paralel tidak memilih key yang sama yang baru ditandai gagal.
- **Offline ≠ key rusak:** `NETWORK` tidak mengubah status apa pun.
- **Error milik permintaan** (`CLIENT_ERROR`, `MODEL_NOT_FOUND`) tidak berpindah key.
- **Satu tujuan data:** tidak pernah berpindah ke provider lain.
- **Transparan:** hasil membawa `usedCredentialLabel` supaya UI bisa menampilkan chip "via {label}".
- Streaming tidak ada di v1; kalau ditambah: berpindah key hanya sebelum potongan pertama diterima.

## 9. Tombol Tes (per key)

Alur `TestAiCredential(credentialId)`:

1. Validasi base URL (`UrlRules`). Gagal → tampilkan pesan, jangan kirim apa pun.
2. Jika tidak online → hasil `NETWORK`; **status key tidak diubah**.
3. `listModels(cred)`:
   - Gagal → klasifikasikan (langkah 6), selesai.
   - Berhasil → isi daftar model; jika provider belum punya model terpilih, minta pengguna memilih.
4. Permintaan minimal: `maxTokens = 8`, prompt `"Balas: OK"`, ke model terpilih. (Biaya sangat kecil tapi tidak nol; dialog informasi sekali.)
5. Berhasil → status `ACTIVE`, `failCount = 0`, hapus cooldown; hasil: `Terhubung · {latensi} ms · {model}`.
6. Gagal → perbarui status sesuai jenis (sama seperti `FailoverExecutor`, kecuali `NETWORK`); hasil: pesan ramah.

Aturan tombol:
- **Tidak** memakai `FailoverExecutor`: selalu menguji persis key yang ditekan, tidak pernah pindah.
- Dinonaktifkan selama berjalan; batas waktu 15 detik; maksimal satu tes per key per 3 detik.
- "Tes semua" (menu) menjalankan berurutan, bukan paralel.
- Pesan tidak pernah memuat API key.

Status UI per kartu: `Idle → Running → Success(latencyMs, model) | Failure(kind, message)`.

| Jenis | Pesan |
|-------|-------|
| `AUTH_INVALID` | "Key ditolak (401/403). Periksa key-nya." |
| `RATE_LIMITED` | "Kena limit. Coba lagi dalam 02:10." |
| `QUOTA_EXHAUSTED` | "Kuota atau saldo habis." |
| `MODEL_NOT_FOUND` | "Model tidak tersedia. Pilih model lain." |
| `NETWORK` | "Tidak ada koneksi internet." |
| `TRANSIENT` | "Layanan sedang gangguan. Coba lagi nanti." |
| `CLIENT_ERROR` | "Permintaan ditolak oleh provider." |

## 10. Layar Setting › AI

```
┌ Setting › AI ─────────────────────────────┐
│ Provider aktif   [ OpenAI            ▼ ]  │
│ Model            [ gpt-…             ▼ ]  │  ← dari listModels, bisa ketik manual
│                                            │
│ API key (urutan = prioritas, seret untuk ubah)
│ ┌────────────────────────────────────────┐ │
│ │ ≡ Utama      sk-…a1b2   ● Aktif   [Tes]│ │
│ │ ≡ Cadangan   sk-…c3d4   ◔ Cooldown 02:10│ │
│ │ ≡ Lama       sk-…e5f6   ✕ Tidak valid  │ │
│ └────────────────────────────────────────┘ │
│                                  [+ Tambah key]
│ Riwayat (50 terakhir): waktu · label · hasil
└────────────────────────────────────────────┘
```

- Mengganti provider aktif → dialog konfirmasi: *"Mulai sekarang data AI dikirim ke {provider}."* Key milik provider lain tidak dihapus.
- Form key: label, API key (disembunyikan, tombol Tempel), base URL opsional (dengan peringatan host), tombol Tes sebelum menyimpan. Hapus memakai Snackbar **Urungkan**.
- Jika provider aktif tidak punya key tersedia: banner "Tambah atau aktifkan sebuah key".
- API key tampil disamarkan: `sk-…a1b2` (tiga karakter awal tidak ditampilkan jika format tak dikenal; selalu 4 karakter akhir).

## 11. Keamanan jaringan

| Item | Aturan |
|------|--------|
| TLS | Bawaan sistem; tidak ada `TrustManager` kustom, tidak ada pembatalan verifikasi host |
| Cleartext | Mati (`usesCleartextTraffic=false`) |
| Batas waktu | connect 10 dtk, read 30 dtk, call 45 dtk |
| Logging | Interceptor **menyunting** header `Authorization`, `x-api-key`, `x-goog-api-key`; badan tidak dicatat; hanya di build debug |
| Pesan error | `safeMessage` dibuat dari kode status/jenis, bukan dari badan respons mentah |
| Pengiriman data | Hanya atas aksi eksplisit pengguna (Tes). Tidak ada panggilan otomatis di latar belakang |

## 12. Tes wajib (`MockWebServer` + jam palsu)

| Skenario | Hasil yang diharapkan |
|----------|-----------------------|
| Key A 429 → key B 200 | Hasil dari B; A `COOLING_DOWN` |
| 429 dengan `Retry-After` (detik dan tanggal) | `cooldownUntil` sesuai header |
| 401 | A `INVALID`, lanjut ke B |
| 5xx | Ulang sekali pada A; gagal lagi → A cooldown 30 dtk, lanjut ke B |
| `insufficient_quota` / 402 | A `EXHAUSTED` ± 6 jam |
| Offline | `NETWORK`; status semua key **tidak berubah** |
| 400 | Dikembalikan; tidak pindah key |
| Semua key gagal | `AllFailed` dengan ringkasan; maksimal 4 percobaan |
| Cooldown berakhir | Key dipakai lagi |
| Urutan prioritas | Key `priority` terkecil dicoba dulu |
| Dua permintaan paralel | Tidak ada balapan status (Mutex) |
| Status bertahan setelah proses mati | Dibaca ulang dari database |
| Tombol Tes | Hanya mengenai key yang ditekan; sukses menghapus `COOLING_DOWN`/`INVALID`; `NETWORK` tidak mengubah status; pembatasan 1 tes/3 dtk |
| Base URL | Tolak `http://`, userinfo, query; normalisasi `/` |
| Kebocoran | API key tidak ada di log, pesan error, maupun `toString()` |
