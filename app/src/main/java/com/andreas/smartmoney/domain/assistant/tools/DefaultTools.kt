package com.andreas.smartmoney.domain.assistant.tools

import com.andreas.smartmoney.domain.assistant.ToolRegistry
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.repository.WalletRepository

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
