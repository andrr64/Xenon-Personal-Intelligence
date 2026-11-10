# Dokumen Solusi Audit Kode Sumber Xenon (Code Review Solutions)

> **Tanggal:** 2026-11-10  
> **Dokumen Audit Acuan:** [docs/audit/2026-11-10-code-review-audit.md](../audit/2026-11-10-code-review-audit.md)  
> **Skema Relasi:** 1 Temuan Audit $\longrightarrow$ $0..N$ Solusi Teknis. Setiap solusi merujuk ke temuan audit melalui `audit_uuid`.  
> **Status Implementasi:** Seluruh solusi aktif telah selesai diimplementasikan (**7 Solusi Terimplementasi**, 1 Opsi Alternatif superseded, 3 Benchmark Compliant).

---

## 1. Matriks Relasi Solusi $\to$ Audit

| ID Solusi | UUID Solusi | Target Audit | Target Audit UUID (`audit_uuid`) | Deskripsi Solusi | Status |
| :--- | :--- | :---: | :--- | :--- | :---: |
| **SOL-01** | `59afd9e1-0b58-469f-8737-32396d807c78` | AUDIT-01 | `311596e0-6aea-4297-b761-9b67c9a1b9b4` | Dekoupling `AndroidSpeechToText` via `AppContainer` factory | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-02** | `07b9b120-ae74-4f10-92f8-e67e9fa4e9f0` | AUDIT-02 | `cd196fac-cb2b-4eca-af0a-5d642c4a90f4` | Migrasi `mutableStateOf(Long)` ke `mutableLongStateOf` | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-03A** | `45683f56-5586-47a7-a0c1-9f992fb1c21f` | AUDIT-03 | `51a283b1-6bd4-4a0e-aa82-0c5fd7e58acf` | Anotasi spesifik `@OptIn(ExperimentalCoroutinesApi::class)` | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-03B** | `5d2fbcb7-edea-43d2-a27b-6a26824e6b1b` | AUDIT-03 | `51a283b1-6bd4-4a0e-aa82-0c5fd7e58acf` | Argumen kompilasi global `-opt-in` di `build.gradle.kts` | ![Superseded](https://img.shields.io/badge/Status-Superseded-lightgrey?style=flat-square) |
| **SOL-04** | `7e8a917d-7bce-41f2-a2e2-129a6153268f` | AUDIT-04 | `79ec6eff-5d5d-40ab-93ef-81e8f934341e` | Penerapan use-site target `@param:StringRes` pada data class | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-05** | `1ed9e789-20ec-4745-949a-25816b3b97f9` | AUDIT-05 | `07ef8872-8763-464e-befb-4da05fcbbbb9` | Eliminasi dead-check `SDK_INT >= 28` di `KeyVault.kt` | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-06** | `354427be-ca19-4bea-8a56-cc1c38ce3246` | AUDIT-06 | `0d884ec6-9b97-4300-a064-e1ce9d841254` | Migrasi ikon ke katalog `Icons.AutoMirrored.Rounded.*` | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |
| **SOL-07** | `3e4261d1-c0fc-40d9-b626-5a6c669a3a1e` | AUDIT-07 | `6c1aa766-1f37-4c63-86e4-0dc5962b7dea` | Pembersihan resource string voice lama di `strings.xml` | ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square) |

---

## 2. Rincian Solusi Teknis & Hasil Penerapan

### SOL-01 · Abstraksi Injeksi `SpeechToText` Melalui `AppContainer` ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID Solusi:** `59afd9e1-0b58-469f-8737-32396d807c78`
* **audit_uuid:** `311596e0-6aea-4297-b761-9b67c9a1b9b4` (AUDIT-01)
* **Status:** **`IMPLEMENTED`**
* **Akar Masalah:**
  Lapisan perutean navigasi (`navigation/TransactionRoutes.kt` dan `HomeRoutes.kt`) secara langsung mengimpor kelas konkret data layer `com.andreas.xenon.data.speech.AndroidSpeechToText`. Hal ini melanggar isolasi arsitektur Clean Architecture di mana layer UI/Navigasi hanya boleh bergantung pada antarmuka domain (`SpeechToText`) dan kontainer DI (`AppContainer`).
* **Penerapan:**
  1. Pada [`AppContainer.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/di/AppContainer.kt):
     Menambahkan metode factory `fun createSpeechToText(): SpeechToText = AndroidSpeechToText(appContext)`.
  2. Pada [`TransactionRoutes.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/navigation/TransactionRoutes.kt) & [`HomeRoutes.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/navigation/HomeRoutes.kt):
     Menghapus impor `com.andreas.xenon.data.speech.AndroidSpeechToText` dan mengganti instansiasi langsung dengan `container.createSpeechToText()`.
* **Hasil Verifikasi:**
  Package `navigation/` kini 100% bebas dari impor package `data/`.

---

### SOL-02 · Optimasi State Compose Primitive Menggunakan `mutableLongStateOf` ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID Solusi:** `07b9b120-ae74-4f10-92f8-e67e9fa4e9f0`
* **audit_uuid:** `cd196fac-cb2b-4eca-af0a-5d642c4a90f4` (AUDIT-02)
* **Status:** **`IMPLEMENTED`**
* **Akar Masalah:**
  Penggunaan `mutableStateOf(System.currentTimeMillis())` menyebabkan alokasi objek boxed `Long` pada setiap perubahan atau pembacaan snapshot state di Compose runtime.
* **Penerapan:**
  Di berkas [`app/src/main/java/com/andreas/xenon/feature/recurring/RecurringListScreen.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/feature/recurring/RecurringListScreen.kt#L188):
  ```kotlin
  var occurredAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
  ```
* **Hasil Verifikasi:**
  Autoboxing allocation pada recomposition tereliminasi sepenuhnya, lint warning `AutoboxingStateCreation` terselesaikan.

---

### SOL-03A · Anotasi Opt-in Coroutines API pada File/Kelas Terkait ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID Solusi:** `45683f56-5586-47a7-a0c1-9f992fb1c21f`
* **audit_uuid:** `51a283b1-6bd4-4a0e-aa82-0c5fd7e58acf` (AUDIT-03)
* **Status:** **`IMPLEMENTED`**
* **Akar Masalah:**
  Penggunaan operator Flow `flatMapLatest` membutuhkan opt-in eksplisit pada compiler Kotlin.
* **Penerapan:**
  Menambahkan anotasi `@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)` pada kelas-kelas pengguna:
  1. [`feature/settings/AiViewModel.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/feature/settings/AiViewModel.kt)
  2. [`feature/dashboard/DashboardViewModel.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/feature/dashboard/DashboardViewModel.kt)
  3. [`feature/recurring/RecurringFormViewModel.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/feature/recurring/RecurringFormViewModel.kt)
  4. [`data/ai/AiRepositoryImpl.kt`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/data/ai/AiRepositoryImpl.kt)
* **Hasil Verifikasi:**
  Seluruh peringatan kompilasi `This declaration needs opt-in` berhasil dihilangkan.

---

### SOL-03B · Alternatif: Konfigurasi Compiler Flag Global di Gradle ![Superseded](https://img.shields.io/badge/Status-Superseded-lightgrey?style=flat-square)

* **UUID Solusi:** `5d2fbcb7-edea-43d2-a27b-6a26824e6b1b`
* **audit_uuid:** `51a283b1-6bd4-4a0e-aa82-0c5fd7e58acf` (AUDIT-03)
* **Status:** **`SUPERSEDED`** (Digantikan oleh `SOL-03A` karena anotasi lokal lebih aman dan eksplisit).

---

### SOL-04 · Penyesuaian Use-site Target Anotasi `@param:StringRes` ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID Solusi:** `7e8a917d-7bce-41f2-a2e2-129a6153268f`
* **audit_uuid:** `79ec6eff-5d5d-40ab-93ef-81e8f934341e` (AUDIT-04)
* **Status:** **`IMPLEMENTED`**
* **Akar Masalah:**
  Kotlin 2.2 mengeluarkan deprecation warning bahwa anotasi pada primary constructor property tanpa use-site target akan mengubah target default di rilis mendatang (KT-73255).
* **Penerapan:**
  Menambahkan target `@param:` pada:
  1. [`navigation/MainTabs.kt:21`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/navigation/MainTabs.kt#L21): `@param:StringRes val labelRes: Int`
  2. [`core/ui/text/UiText.kt:16`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/core/ui/text/UiText.kt#L16): `@param:StringRes val id: Int`
  3. [`feature/dashboard/DashboardScreen.kt:96`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/feature/dashboard/DashboardScreen.kt#L96): `@param:StringRes val labelRes: Int`
  4. [`feature/onboarding/Onboarding.kt:96,97`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/feature/onboarding/Onboarding.kt#L96): `@param:StringRes val titleRes: Int, @param:StringRes val bodyRes: Int`
* **Hasil Verifikasi:**
  Warning deprecation KT-73255 bersih dari kompilasi.

---

### SOL-05 · Penghapusan Pengecekan SDK Versi Obsolete pada `KeyVault.kt` ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID Solusi:** `1ed9e789-20ec-4745-949a-25816b3b97f9`
* **audit_uuid:** `07ef8872-8763-464e-befb-4da05fcbbbb9` (AUDIT-05)
* **Status:** **`IMPLEMENTED`**
* **Penerapan:**
  Di [`app/src/main/java/com/andreas/xenon/data/crypto/KeyVault.kt:170`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/data/crypto/KeyVault.kt#L170):
  Menghapus kondisi `&& Build.VERSION.SDK_INT >= 28` dan menghapus impor `android.os.Build` yang tidak terpakai.
* **Hasil Verifikasi:**
  Lint warning `ObsoleteSdkInt` tereliminasi.

---

### SOL-06 · Migrasi Ikon Vektor ke Katalog `AutoMirrored` ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID Solusi:** `354427be-ca19-4bea-8a56-cc1c38ce3246`
* **audit_uuid:** `0d884ec6-9b97-4300-a064-e1ce9d841254` (AUDIT-06)
* **Status:** **`IMPLEMENTED`**
* **Penerapan:**
  Di [`app/src/main/java/com/andreas/xenon/core/icons/IconCatalog.kt:72,75,78`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/java/com/andreas/xenon/core/icons/IconCatalog.kt#L72):
  Mengganti `Icons.Rounded.MenuBook` dan `Icons.Rounded.TrendingUp` ke `Icons.AutoMirrored.Rounded.MenuBook` dan `Icons.AutoMirrored.Rounded.TrendingUp`.
* **Hasil Verifikasi:**
  Warning deprecation ikon Compose hilang dan mendukung layout mirroring RTL otomatis.

---

### SOL-07 · Pembersihan Resource String Lama di `strings.xml` ![Implemented](https://img.shields.io/badge/Status-Implemented-2ea44f?style=flat-square)

* **UUID Solusi:** `3e4261d1-c0fc-40d9-b626-5a6c669a3a1e`
* **audit_uuid:** `6c1aa766-1f37-4c63-86e4-0dc5962b7dea` (AUDIT-07)
* **Status:** **`IMPLEMENTED`**
* **Penerapan:**
  Menghapus 35 entri string yang tidak lagi dipanggil di kode Kotlin maupun XML dari [`app/src/main/res/values/strings.xml`](file:///D:/repository/entropy-labs/xenon-personal-assistant/Xenon-Source/app/src/main/res/values/strings.xml) (termasuk `voice_title`, `voice_command_*`, `voice_line_*`, `tx_fx_currency_label`, `tx_summary_net`, `dashboard_plan_title`, dll.).
* **Hasil Verifikasi:**
  Ukuran resource string berkurang, kompilasi bersih, seluruh 391 unit test tetap 100% lulus.
