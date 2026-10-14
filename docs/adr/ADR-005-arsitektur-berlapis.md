# ADR-005: MVVM berlapis, satu modul, DI manual, `UnlockedScope`

**Status:** Proposed
**Tanggal:** 2026-10-14
**Pemutus:** Derza Andreas

## Context
Satu pengembang, aplikasi berukuran kecil–menengah, UI Compose. Database terenkripsi hanya bisa dibuka setelah kunci tersedia, dan harus ditutup rapi saat dikunci. AGP 9 dengan Kotlin bawaan membuat setiap plugin KSP/kapt tambahan berisiko.

## Decision
1. Tiga lapis: `feature/` (UI) → `domain/` ← `data/`. `domain/` adalah Kotlin murni.
2. **Unidirectional Data Flow:** `UiState` turun, event naik, `ViewModel` dengan `StateFlow`.
3. **Satu modul** `:app`; paket per fitur di dalam lapisan.
4. **DI manual**: `AppContainer` (selalu ada) dan `UnlockedScope` (hanya saat terbuka kuncinya; berisi `AppDatabase`, Repository, use case, dan `ViewModelStore` sendiri).
5. `UnlockedScope.close()`: `viewModelStore.clear()` **lalu** `database.close()`.
6. Kesalahan bisnis dikembalikan sebagai `AppResult`, bukan exception lintas lapisan.
7. Use case hanya dibuat bila ada aturan atau penggabungan beberapa sumber.

## Options Considered

### Opsi A: Berlapis + DI manual + scope terbuka-kunci (dipilih)
| Dimensi | Penilaian |
|---------|-----------|
| Kompleksitas | Sedang |
| Kesesuaian | Cocok dengan DB yang terkunci/terbuka |
| Plugin build | Paling sedikit |

### Opsi B: Hilt
**Pro:** standar industri. **Kontra:** tambahan plugin KSP; scoping "terbuka-kunci" tetap perlu dibuat sendiri.

### Opsi C: Multi-module
**Pro:** batas ketat, build paralel. **Kontra:** overhead besar untuk satu pengembang.

### Opsi D: Repository dibuat saat aplikasi mulai, DB dibuka lambat
**Kontra:** mudah tak sengaja menyentuh DB yang belum terbuka — ditolak.

## Trade-off Analysis
Kita menukar kenyamanan DI otomatis dengan kontrol eksplisit atas siklus hidup yang paling penting di aplikasi ini: kapan DB boleh disentuh.

## Consequences
- Mudah: tidak mungkin ada Repository hidup saat terkunci; pembersihan terurut dan terbukti.
- Sulit: pembuatan objek ditulis tangan (kerangka kecil di `AppContainer`/`UnlockedScope`); ViewModel factory manual.
- Ditinjau ulang bila: graf dependensi >15 kelas; waktu build mengganggu (multi-module).

## Action Items
1. [ ] Spike M0: `NavHost` dengan `LocalViewModelStoreOwner` buatan sendiri.
2. [ ] Tes: setelah `lockNow()`, tidak ada ViewModel hidup dan DB tertutup.
3. [ ] Pemeriksaan impor lapisan (tidak ada `androidx.room` di `domain/` dan `feature/`).
