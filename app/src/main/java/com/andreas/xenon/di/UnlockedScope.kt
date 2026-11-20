package com.andreas.xenon.di

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.andreas.xenon.data.crypto.UnlockedSession
import com.andreas.xenon.data.db.AppDatabase
import com.andreas.xenon.domain.repository.AiRepository
import com.andreas.xenon.domain.repository.BackupRepository
import com.andreas.xenon.domain.repository.CategoryRepository
import com.andreas.xenon.domain.repository.DebtRepository
import com.andreas.xenon.domain.repository.ExchangeRateRepository
import com.andreas.xenon.domain.repository.ExpensePlanRepository
import com.andreas.xenon.domain.repository.ForecastOverrideRepository
import com.andreas.xenon.domain.repository.GoalRepository
import com.andreas.xenon.domain.repository.IncomePlanRepository
import com.andreas.xenon.domain.repository.RecurringRepository
import com.andreas.xenon.domain.repository.SpendLimitRepository
import com.andreas.xenon.domain.repository.TransactionRepository
import com.andreas.xenon.domain.repository.WalletRepository

/**
 * Semua yang hanya ada selama aplikasi terbuka (dokumen 01 §4).
 * Menjadi ViewModelStoreOwner sendiri agar semua ViewModel mati sebelum database ditutup.
 */
class UnlockedScope(
    override val dek: ByteArray,
    val database: AppDatabase,
    val wallets: WalletRepository,
    val categories: CategoryRepository,
    val transactions: TransactionRepository,
    val ai: AiRepository,
    val backup: BackupRepository,
    val debts: DebtRepository,
    val incomePlans: IncomePlanRepository,
    val expensePlans: ExpensePlanRepository,
    val recurring: RecurringRepository,
    val goals: GoalRepository,
    val spendLimits: SpendLimitRepository,
    val fx: ExchangeRateRepository,
    val forecastOverrides: ForecastOverrideRepository,
) : ViewModelStoreOwner, UnlockedSession {
    override val viewModelStore: ViewModelStore = ViewModelStore()

    /** Urutan wajib: ViewModel dimatikan dulu, baru database ditutup, lalu kunci dinolkan. */
    override fun close() {
        viewModelStore.clear()
        database.close()
        dek.fill(0)
    }
}
