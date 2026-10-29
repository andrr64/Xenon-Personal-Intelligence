package com.andreas.xenon.domain.usecase

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.domain.model.WalletWithBalance

/** Aturan wallet (dokumen 02 §4 dan 06 §3.5). */
object WalletRules {
    /** Wallet hanya boleh diarsipkan saat saldonya Rp 0. Mengembalikan pesan galat, atau null bila boleh. */
    fun archiveError(balance: Money): UserMsg? =
        if (balance.minor != 0L) userMsg(MsgKey.WALLET_ARCHIVE_NOT_ZERO) else null

    /** Total kekayaan: jumlah saldo semua wallet yang tidak diarsipkan. */
    fun netWorth(wallets: List<WalletWithBalance>): Money =
        Money.sum(wallets.filter { !it.wallet.isArchived }.map { it.balance })
}
