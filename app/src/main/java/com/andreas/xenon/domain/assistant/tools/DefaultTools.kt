package com.andreas.xenon.domain.assistant.tools

import com.andreas.xenon.domain.assistant.ToolRegistry
import com.andreas.xenon.domain.repository.TransactionRepository
import com.andreas.xenon.domain.repository.WalletRepository

/** Daftar kemampuan bawaan. Kemampuan baru: buat kelas Tool, tambahkan di sini, lalu (opsional) tambahkan aturan bahasanya. */
object DefaultTools {
    fun registry(transactions: TransactionRepository, wallets: WalletRepository): ToolRegistry =
        ToolRegistry(
            listOf(
                RecordTransactionTool(transactions),
                AddWalletTool(wallets),
                SummaryTool(transactions),
                BalanceTool(wallets),
            ),
        )
}
