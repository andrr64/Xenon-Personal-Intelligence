package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtEditDraft
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.InstallmentCategory
import com.andreas.smartmoney.domain.model.InstallmentPlanDraft
import java.time.LocalDate

internal val debtRulesToday = LocalDate.of(2026, 10, 15)

internal fun debtOf(
    id: Long,
    due: LocalDate,
    amount: Long = 100_000L,
    urgency: DebtUrgency = DebtUrgency.TERSIER,
    paid: Boolean = false,
    paidAmount: Long = 0L,
) = Debt(
    id = id,
    planId = null,
    installmentNo = null,
    title = "h$id",
    description = "",
    creditor = "Bank",
    urgency = urgency,
    amount = Money(amount),
    dueDate = due,
    paidAt = if (paid) 1L else null,
    paidAmount = Money(paidAmount),
)

internal fun angsuran(no: Int, amount: Long) = debtOf(no.toLong(), debtRulesToday, amount).copy(planId = 9L, installmentNo = no)

internal fun classic(title: String = "Pinjaman", creditor: String = "Teman", amount: Long = 500_000L) =

internal fun installment(
    principal: Long = 1_200_000L,
    bps: Int = 0,
    tenor: Int = 12,
    first: LocalDate = LocalDate.of(2026, 1, 15),
    paidCount: Int = 0,
) = InstallmentPlanDraft(
    title = "Motor",
    description = "",
    creditor = "Kredit",
    category = InstallmentCategory.KREDIT,
    urgency = DebtUrgency.PRIMER,
    principal = Money(principal),
    interestBps = bps,
    tenor = tenor,
    firstDueDate = first,
    paidCount = paidCount,
)

internal fun editDraft(
    title: String = "Pinjaman",
    description: String = "",
    creditor: String = "Teman",
) = DebtEditDraft(title = title, description = description, creditor = creditor)
