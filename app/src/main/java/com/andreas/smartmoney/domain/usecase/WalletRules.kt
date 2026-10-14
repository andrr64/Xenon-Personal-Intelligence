package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.WalletWithBalance

/** Aturan wallet (dokumen 02 §4 dan 06 §3.5). */
object WalletRules {
    /** Wallet hanya boleh diarsipkan saat saldonya Rp 0. Mengembalikan pesan galat, atau null bila boleh. */
    fun archiveError(balance: Money): String? =
        if (balance.minor != 0L) "Saldo wallet harus Rp 0 sebelum diarsipkan" else null

    /** Total kekayaan: jumlah saldo semua wallet yang tidak diarsipkan. */
    fun netWorth(wallets: List<WalletWithBalance>): Money =
        Money.sum(wallets.filter { !it.wallet.isArchived }.map { it.balance })
}
