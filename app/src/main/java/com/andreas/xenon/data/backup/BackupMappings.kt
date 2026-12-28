package com.andreas.xenon.data.backup

import com.andreas.xenon.data.db.AiCredentialEntity
import com.andreas.xenon.data.db.AttachmentMetaRow
import com.andreas.xenon.data.db.CategoryEntity
import com.andreas.xenon.data.db.DebtEntity
import com.andreas.xenon.data.db.DebtOffMonthEntity
import com.andreas.xenon.data.db.DebtPaymentBatchEntity
import com.andreas.xenon.data.db.DebtPaymentEntity
import com.andreas.xenon.data.db.DebtPlanEntity
import com.andreas.xenon.data.db.GoalEntity
import com.andreas.xenon.data.db.GoalPhotoEntity
import com.andreas.xenon.data.db.ExpensePlanEntity
import com.andreas.xenon.data.db.IncomePlanEntity
import com.andreas.xenon.data.db.MonthReductionEntity
import com.andreas.xenon.data.db.PlanOffMonthEntity
import com.andreas.xenon.data.db.RecurringPostingEntity
import com.andreas.xenon.data.db.RecurringRuleEntity
import com.andreas.xenon.data.db.SpendLimitEntity
import com.andreas.xenon.data.db.TransactionAttachmentEntity
import com.andreas.xenon.data.db.TransactionCategoryEntity
import com.andreas.xenon.data.db.TransactionEntity
import com.andreas.xenon.data.db.WalletEntity
import java.util.Base64

internal fun WalletEntity.toDto() = WalletDto(id, name, type, initialBalance, currency, colorHex, isArchived, createdAt)

internal fun CategoryEntity.toDto() =
    CategoryDto(id, name, kind, iconKey, colorHex, systemKey, isArchived, sortOrder, createdAt)

/** Metadata lampiran plus isinya yang sudah dibaca per potongan. Isi dikodekan Base64 seperti format berkas v5. */
internal fun AttachmentMetaRow.toDto(data: ByteArray) = AttachmentDto(
    id, transactionId, fileName, mimeType, sizeBytes, Base64.getEncoder().encodeToString(data), createdAt,
)

internal fun AttachmentDto.toEntity() = TransactionAttachmentEntity(
    id = id,
    transactionId = transactionId,
    fileName = fileName,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    data = Base64.getDecoder().decode(dataBase64),
    createdAt = createdAt,
)

internal fun TransactionEntity.toDto() = TransactionDto(
    id, type, amount, walletId, toWalletId, categoryId, note, occurredAt, createdAt, updatedAt, source,
    currency = currency,
    originalAmount = originalAmount,
    idrPerUnit = idrPerUnit,
    rateSource = rateSource,
)

internal fun IncomePlanEntity.toDto(inactiveMonths: List<Int>) =
    IncomePlanDto(id, label, amount, startMonth, endMonth, createdAt, inactiveMonths)

internal fun ExpensePlanEntity.toDto(inactiveMonths: List<Int>) =
    ExpensePlanDto(id, label, amount, startMonth, endMonth, createdAt, inactiveMonths)

/** Bulan nonaktif sebuah rencana dalam bentuk yyyyMM, diurutkan agar berkas stabil. */
internal fun List<PlanOffMonthEntity>.keysFor(kind: String, planId: Long): List<Int> =
    filter { it.kind == kind && it.planId == planId }.map { it.month }.sorted()

internal fun DebtPlanEntity.toDto() = DebtPlanDto(
    id, title, description, creditor, category, urgency, principal, interestBps, tenor, firstDueEpochDay, createdAt,
)

/** Bulan nonaktif sebuah hutang dalam bentuk yyyyMM, diurutkan agar berkas stabil. */
internal fun List<DebtOffMonthEntity>.monthsFor(debtId: Long): List<Int> =
    filter { it.debtId == debtId }.map { it.month }.sorted()

/** Kolom tautan lama tidak ditulis lagi; pelunasan ditulis lewat [DebtPaymentDto]. */
internal fun DebtEntity.toDto(offMonths: List<Int> = emptyList()) = DebtDto(
    id, planId, installmentNo, title, description, creditor, urgency, amount, dueEpochDay, paidAt,
    paymentTransactionId = null, createdAt = createdAt, offMonths = offMonths,
)

internal fun DebtPaymentBatchEntity.toDto() = DebtPaymentBatchDto(id, label, createdAt)

internal fun DebtPaymentEntity.toDto() = DebtPaymentDto(id, batchId, debtId, transactionId, amount, paidAt)

internal fun MonthReductionEntity.toDto() = MonthReductionDto(kind, itemId, month, amount)

internal fun MonthReductionDto.toEntity() = MonthReductionEntity(kind, itemId, month, amount)

internal fun DebtPaymentBatchDto.toEntity() = DebtPaymentBatchEntity(id, label, createdAt)

internal fun DebtPaymentDto.toEntity() = DebtPaymentEntity(id, batchId, debtId, transactionId, amount, paidAt)

internal fun AiCredentialEntity.toDto() = CredentialDto(provider, label, apiKey, baseUrl, priority)

internal fun WalletDto.toEntity() = WalletEntity(id, name, type, initialBalance, currency, colorHex, isArchived, createdAt)

internal fun CategoryDto.toEntity() =
    CategoryEntity(id, name, kind, iconKey, colorHex, systemKey, isArchived, sortOrder, createdAt)

internal fun TransactionDto.toEntity() = TransactionEntity(
    id, type, amount, walletId, toWalletId, categoryId, note, occurredAt, createdAt, updatedAt, source,
    currency = currency ?: "IDR",
    originalAmount = originalAmount,
    idrPerUnit = idrPerUnit,
    rateSource = rateSource,
)

internal fun TransactionCategoryEntity.toDto() = TransactionCategoryDto(id, transactionId, categoryId, amount)

internal fun TransactionCategoryDto.toEntity() = TransactionCategoryEntity(id, transactionId, categoryId, amount)

internal fun IncomePlanDto.toEntity() = IncomePlanEntity(id, label, amount, startMonth, endMonth, createdAt)

internal fun GoalEntity.toDto(photo: GoalPhotoEntity?) = GoalDto(
    id = id,
    title = title,
    description = description,
    amount = amount,
    priority = priority,
    targetMonth = targetMonth,
    targetEpochDay = targetEpochDay,
    createdAt = createdAt,
    photoMimeType = photo?.mimeType,
    photoBase64 = photo?.let { Base64.getEncoder().encodeToString(it.data) },
)

internal fun GoalDto.toEntity() =
    GoalEntity(id, title, description, amount, priority, targetMonth, targetEpochDay, createdAt)

/** Foto impian dari berkas. Null bila impian tidak punya foto di berkas. */
internal fun GoalDto.toPhotoEntity(): GoalPhotoEntity? {
    val mime = photoMimeType ?: return null
    val encoded = photoBase64 ?: return null
    val bytes = Base64.getDecoder().decode(encoded)
    return GoalPhotoEntity(goalId = id, mimeType = mime, sizeBytes = bytes.size.toLong(), data = bytes)
}

internal fun SpendLimitEntity.toDto() =
    SpendLimitDto(id, categoryId, amount, period, createdAt, anchorDay, anchorEpochDay)

internal fun SpendLimitDto.toEntity() =
    SpendLimitEntity(id, categoryId, amount, period, createdAt, anchorDay, anchorEpochDay)

internal fun ExpensePlanDto.toEntity() = ExpensePlanEntity(id, label, amount, startMonth, endMonth, createdAt)

internal fun RecurringRuleEntity.toDto() = RecurringRuleDto(
    id, type, title, amount, walletId, categoryId, startMonth, endMonth, dayOfMonth, createdAt,
)

internal fun RecurringRuleDto.toEntity() = RecurringRuleEntity(
    id, type, title, amount, walletId, categoryId, startMonth, endMonth, dayOfMonth, createdAt,
)

internal fun RecurringPostingEntity.toDto() = RecurringPostingDto(id, ruleId, period, transactionId, postedAt)

internal fun RecurringPostingDto.toEntity() = RecurringPostingEntity(id, ruleId, period, transactionId, postedAt)

internal fun DebtPlanDto.toEntity() = DebtPlanEntity(
    id, title, description, creditor, category, urgency, principal, interestBps, tenor, firstDueEpochDay, createdAt,
)

internal fun DebtDto.toEntity() = DebtEntity(
    id, planId, installmentNo, title, description, creditor, urgency, amount, dueEpochDay, paidAt,
    paymentTransactionId, createdAt,
)

internal fun CredentialDto.toEntity(now: Long) = AiCredentialEntity(
    provider = provider,
    label = label,
    apiKey = apiKey,
    baseUrl = baseUrl,
    priority = priority,
    enabled = false,
    status = "ACTIVE",
    createdAt = now,
)
