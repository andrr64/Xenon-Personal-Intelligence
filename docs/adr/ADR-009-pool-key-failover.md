# ADR-009: Pool API key dan failover

**Status:** Accepted
**Tanggal:** 2026-10-14
**Pemutus:** Derza Andreas

## Context
Pemilik meminta API key berupa **array**: bila key X kena limit, aplikasi berganti ke key lain. Limit dan kuota provider berbeda sifatnya (per menit vs habis saldo), dan kegagalan jaringan bukan salah key.

## Decision
1. Key milik provider aktif membentuk **daftar terurut** (`priority`); strategi v1 = **prioritas berurutan** (selalu coba yang teratas yang tersedia).
2. `ErrorClassifier` memetakan kegagalan ke 7 jenis: `RATE_LIMITED`, `QUOTA_EXHAUSTED`, `AUTH_INVALID`, `TRANSIENT`, `MODEL_NOT_FOUND`, `NETWORK`, `CLIENT_ERROR`.
3. Status key: `ACTIVE`, `COOLING_DOWN` (menurut `Retry-After` atau tangga 30 dtk → 2 mnt → 10 mnt → 1 jam), `EXHAUSTED` (≈ 6 jam atau Tes sukses), `INVALID` (sampai diedit atau Tes sukses). Dipersist.
4. `FailoverExecutor`: maksimal 4 key dan 60 detik per permintaan; `TRANSIENT` diulang sekali pada key yang sama; `NETWORK`, `CLIENT_ERROR`, `MODEL_NOT_FOUND` **tidak** memindah key.
5. `acquire` + penandaan status di bawah `Mutex`.
6. Tombol **Tes** per key tidak memakai failover; menguji persis key yang ditekan dan memperbarui statusnya.

## Options Considered

### Opsi A: Prioritas berurutan + klasifikasi error (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Kompleksitas | Sedang |
| Perilaku | Mudah dijelaskan dan diprediksi |
| Biaya | Terkendali (batas percobaan) |

### Opsi B: Round-robin
**Pro:** membagi beban. **Kontra:** sulit diprediksi; tidak perlu untuk 1.0.0. (Backlog.)

### Opsi C: Coba ulang semua error ke key lain
**Kontra:** offline atau 400 akan menghabiskan semua key tanpa manfaat.

### Opsi D: Pool lintas provider
Lihat ADR-008 — ditunda.

## Trade-off Analysis
Klasifikasi error menambah kode, tetapi mencegah dua kegagalan mahal: menganggap offline sebagai key rusak, dan membakar seluruh pool untuk permintaan yang memang salah.

## Consequences
- Mudah: pengguna cukup menambah key cadangan; status terlihat di UI.
- Sulit: kode error tiap provider berubah-ubah → klasifikasi harus diuji per provider.
- Ditinjau ulang bila: round-robin diminta; muncul sinyal limit yang lebih jelas dari provider.

## Action Items
1. [ ] `CredentialPool`, `FailoverExecutor`, `ErrorClassifier` (M8).
2. [ ] Semua skenario tes di dokumen 05 §12.
3. [ ] Riwayat 50 peristiwa terakhir (tanpa prompt/key) di Setting › AI.
