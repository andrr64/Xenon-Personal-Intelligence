package com.andreas.smartmoney.data.repository

import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.DebtOffMonthEntity
import com.andreas.smartmoney.data.db.PlanKind
import com.andreas.smartmoney.data.db.PlanOffMonthEntity
import com.andreas.smartmoney.domain.repository.ForecastOverrideRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.YearMonth

class ForecastOverrideRepositoryImpl(private val db: AppDatabase) : ForecastOverrideRepository {
    private val debtDao = db.debtOffMonthDao()
    private val planDao = db.planOffMonthDao()

    override fun observeDebtOffMonths(): Flow<Set<Pair<Long, YearMonth>>> =
        debtDao.observeAll().map { rows -> rows.mapTo(HashSet()) { it.debtId to it.month.toYearMonth() } }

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

    /** Bulan disimpan sebagai yyyyMM, sama seperti kolom bulan di plan_off_months. */
    private fun YearMonth.toKey(): Int = year * 100 + monthValue

    private fun Int.toYearMonth(): YearMonth = YearMonth.of(this / 100, this % 100)
}
