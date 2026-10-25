package com.andreas.smartmoney.data.repository

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.DebtOffMonthEntity
import com.andreas.smartmoney.data.db.MonthReductionEntity
import com.andreas.smartmoney.data.db.PlanKind
import com.andreas.smartmoney.data.db.PlanOffMonthEntity
import com.andreas.smartmoney.domain.model.ForecastItemKind
import com.andreas.smartmoney.domain.model.ForecastOverrides
import com.andreas.smartmoney.domain.model.MonthItemKey
import com.andreas.smartmoney.domain.repository.ForecastOverrideRepository
import com.andreas.smartmoney.domain.usecase.MonthReductionRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.YearMonth

class ForecastOverrideRepositoryImpl(private val db: AppDatabase) : ForecastOverrideRepository {
    private val debtDao = db.debtOffMonthDao()
    private val planDao = db.planOffMonthDao()
    private val reductionDao = db.monthReductionDao()

    override fun observeOverrides(): Flow<ForecastOverrides> =
        combine(debtDao.observeAll(), reductionDao.observeAll()) { debtRows, reductionRows ->
            ForecastOverrides(
                offDebtMonths = debtRows.mapTo(HashSet()) { it.debtId to it.month.toYearMonth() },
                reductions = reductionRows.associate { row ->
                    MonthItemKey(ForecastItemKind.valueOf(row.kind), row.itemId, row.month.toYearMonth()) to Money(row.amount)
                },
            )
        }

    override suspend fun setDebtOff(debtId: Long, month: YearMonth, off: Boolean) {
        if (off) debtDao.insert(DebtOffMonthEntity(debtId, month.toKey())) else debtDao.delete(debtId, month.toKey())
    }

    override suspend fun setPlanOff(planId: Long, month: YearMonth, off: Boolean) {
        if (off) {
            planDao.insertOne(PlanOffMonthEntity(PlanKind.EXPENSE, planId, month.toKey()))
        } else {
            planDao.deleteOne(PlanKind.EXPENSE, planId, month.toKey())
        }
    }

    override suspend fun setReduction(kind: ForecastItemKind, itemId: Long, month: YearMonth, amount: Money) {
        if (MonthReductionRules.isStored(amount)) {
            reductionDao.insert(MonthReductionEntity(kind.name, itemId, month.toKey(), amount.minor))
        } else {
            reductionDao.delete(kind.name, itemId, month.toKey())
        }
    }

    /** Bulan disimpan sebagai yyyyMM, sama seperti kolom bulan di plan_off_months. */
    private fun YearMonth.toKey(): Int = year * 100 + monthValue

    private fun Int.toYearMonth(): YearMonth = YearMonth.of(this / 100, this % 100)
}
