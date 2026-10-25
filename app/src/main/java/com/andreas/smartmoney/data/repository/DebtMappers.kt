package com.andreas.smartmoney.data.repository

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.data.db.DebtEntity
import com.andreas.smartmoney.data.db.DebtPaymentEntity
import com.andreas.smartmoney.data.db.DebtPlanEntity
import com.andreas.smartmoney.data.db.DebtWithPaid
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtPaymentRecord
import com.andreas.smartmoney.domain.model.DebtPlan
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.InstallmentCategory
import java.time.LocalDate

internal fun DebtEntity.toDomain(paidAmount: Long = 0L): Debt = Debt(
    id = id,
    planId = planId,
    installmentNo = installmentNo,
    title = title,
    description = description,
    creditor = creditor,
    urgency = DebtUrgency.valueOf(urgency),
    amount = Money(amount),
    dueDate = LocalDate.ofEpochDay(dueEpochDay),
    paidAt = paidAt,
    paidAmount = Money(paidAmount),
)

internal fun DebtWithPaid.toDomain(): Debt = debt.toDomain(paidAmount)

internal fun DebtPaymentEntity.toRecord(): DebtPaymentRecord = DebtPaymentRecord(
    id = id,
    batchId = batchId,
    debtId = debtId,
    amount = Money(amount),
    paidAt = paidAt,
)

internal fun DebtPlanEntity.toDomain(): DebtPlan = DebtPlan(
    id = id,
    title = title,
    description = description,
    creditor = creditor,
    category = InstallmentCategory.valueOf(category),
    urgency = DebtUrgency.valueOf(urgency),
    principal = Money(principal),
    interestBps = interestBps,
    tenor = tenor,
    firstDueDate = LocalDate.ofEpochDay(firstDueEpochDay),
)
