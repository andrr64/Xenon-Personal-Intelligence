package com.andreas.smartmoney.di

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.domain.repository.AiRepository
import com.andreas.smartmoney.domain.repository.BackupRepository
import com.andreas.smartmoney.domain.repository.CategoryRepository
import com.andreas.smartmoney.domain.repository.DebtRepository
import com.andreas.smartmoney.domain.repository.GoalRepository
import com.andreas.smartmoney.domain.repository.ExpensePlanRepository
import com.andreas.smartmoney.domain.repository.IncomePlanRepository
import com.andreas.smartmoney.domain.repository.RecurringRepository
import com.andreas.smartmoney.domain.repository.SpendLimitRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.repository.WalletRepository

/**
 * Semua yang hanya ada selama aplikasi terbuka (dokumen 01 §4).
 * Menjadi ViewModelStoreOwner sendiri agar semua ViewModel mati sebelum database ditutup.
 */
class UnlockedScope(
    val dek: ByteArray,
    val database: AppDatabase,
    val wallets: WalletRepository,
    val categories: com.andreas.smartmoney.domain.repository.CategoryRepository,
    val transactions: TransactionRepository,
    val ai: AiRepository,
    val backup: BackupRepository,
    val debts: DebtRepository,
    val incomePlans: IncomePlanRepository,
    val expensePlans: ExpensePlanRepository,
    val recurring: RecurringRepository,
    val goals: GoalRepository,
    val spendLimits: SpendLimitRepository,
    val fx: com.andreas.smartmoney.domain.repository.ExchangeRateRepository,
    val forecastOverrides: com.andreas.smartmoney.domain.repository.ForecastOverrideRepository,
) : ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()

    /** Urutan wajib: ViewModel dimatikan dulu, baru database ditutup, lalu kunci dinolkan. */
    fun close() {
        viewModelStore.clear()
        database.close()
        dek.fill(0)
    }
}
