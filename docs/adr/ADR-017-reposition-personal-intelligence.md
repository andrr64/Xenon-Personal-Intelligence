# ADR-017: Reposisi Produk ke Personal Intelligence (Finance, Time & Tasks, Calendars)

**Status:** Accepted  
**Tanggal:** 2026-11-05  
**Pemutus:** Derza Andreas  

## Context
Aplikasi Xenon berakar dari manajemen keuangan pribadi lokal-first (*Personal Intelligence Finance*). Seiring perkembangan kemampuan asisten lokal modular (ADR-013) dan kebutuhan pengguna akan kedaulatan data di seluruh aspek kehidupan sehari-hari, fokus produk diperluas dari sekadar aplikasi keuangan menjadi ekosistem **Personal Intelligence** yang utuh.

Tiga dimensi inti yang dikembangkan:
1. **Keuangan (Finance)**: Buku besar deterministik berpresisi tinggi, multi-wallet, manajemen utang, analitik pengeluaran, dan proyeksi arus kas masa depan (mesin yang sudah berjalan matang).
2. **Manajemen Waktu & Tugas (Time-Management & Tasks)**: Pengelolaan tugas personal, matriks prioritas, dan pelacakan komitmen harian tanpa bergantung pada cloud pihak ketiga.
3. **Kalender (Calendars)**: Manajemen agenda temporal, komitmen berulang, dan keselarasan jadwal harian dengan tugas dan kewajiban finansial (seperti tagihan).

## Decision
1. **Identitas & Positioning Produk**: Mengubah identitas produk dari *Personal Intelligence Finance* / pencatat keuangan menjadi platform **Personal Intelligence** 3 dimensi (Finance, Time-Management & Tasks, Calendars).
2. **Strings & UI**:
   - `about_tagline` diperbarui merefleksikan personal intelligence 3 dimensi lokal yang tetap berjalan tanpa internet.
   - `onboarding_intro_body` diperbarui memperkenalkan Xenon sebagai asisten personal intelligence mandiri yang aman dan terenkripsi.
   - System prompt `LlmIntentResolver` diperbarui perannya menjadi penerjemah perintah untuk asisten personal intelligence.
3. **Kompatibilitas**:
   - Skema database yang ada (`AppDatabase`), format backup (`.xenonbackup` / `.smbk`), dan struktur tabel keuangan dipertahankan 100% tanpa perubahan merusak. Modul data tugas dan kalender akan dirancang mengikuti arsitektur modular yang sudah disiapkan pada `AssistantContext` (ADR-013).

## Consequences
- **Positif**: Visi produk menjadi lebih luas, kohesif, dan bernilai tinggi bagi pengguna yang mengutamakan privasi dan kedaulatan data.
- **Teknis**: Arsitektur asisten dan repository dirancang untuk terus memperluas domain use case tanpa mengorbankan isolasi modul atau performa lokal.
