package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.repository.CategoryRepository
import com.andreas.smartmoney.domain.repository.WalletRepository

/**
 * Isi awal saat onboarding selesai (dokumen 01 §8 dan 07 M2): kategori bawaan lalu wallet pertama.
 * Dipanggil oleh mesin kunci setelah database baru dibuka, bukan oleh mesin kunci sendiri.
 */
class InitializeApp(
    private val categories: CategoryRepository,
    private val wallets: WalletRepository,
    /** Nama kategori bawaan dari kunci sistemnya, diterjemahkan lewat resource di lapisan aplikasi. */
    private val categoryName: (String) -> String,
) {
    suspend operator fun invoke(firstWallet: WalletDraft) {
        categories.seedDefaults(categoryName)
        wallets.create(firstWallet)
    }
}
