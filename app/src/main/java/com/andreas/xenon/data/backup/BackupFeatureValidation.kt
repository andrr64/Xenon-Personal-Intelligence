package com.andreas.xenon.data.backup

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.failMsg
import com.andreas.xenon.core.result.orFailMsg
import com.andreas.xenon.core.result.requireMsg
import com.andreas.xenon.core.time.toYearMonthOrNull
import com.andreas.xenon.core.validation.allUnique
import com.andreas.xenon.core.validation.enumValueOrNull
import com.andreas.xenon.core.validation.isValidText
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.GoalPriority
import com.andreas.xenon.domain.model.SpendLimitDraft
import com.andreas.xenon.domain.model.SpendLimitPeriod
import com.andreas.xenon.domain.usecase.FxRules
import com.andreas.xenon.domain.usecase.GoalRules
import com.andreas.xenon.domain.usecase.SpendLimitRules
import java.time.LocalDate
import java.util.Base64

internal const val MAX_GOAL_PHOTO_BYTES = 5L * 1024L * 1024L

/** Validasi tabel impian beserta pasangan MIME dan isi Base64 fotonya. */
internal fun validateGoals(goals: List<GoalDto>) {
    requireMsg(goals.map { it.id }.allUnique(), MsgKey.BACKUP_ID_DUPLICATE)
    goals.forEach { g ->
        val validMeta = isValidText(g.title, GoalRules.MAX_TITLE) &&
            isValidText(g.description, GoalRules.MAX_DESCRIPTION, allowEmpty = true) &&
            g.amount in 1L..Money.MAX_PER_TRANSACTION &&
            enumValueOrNull<GoalPriority>(g.priority) != null &&
            !(g.targetMonth != null && g.targetEpochDay != null) &&
            (g.targetMonth == null || g.targetMonth.toYearMonthOrNull() != null) &&
            (g.targetEpochDay == null || runCatching { LocalDate.ofEpochDay(g.targetEpochDay) }.isSuccess)
        requireMsg(validMeta, MsgKey.BACKUP_GOAL_INVALID)

        requireMsg((g.photoMimeType == null) == (g.photoBase64 == null), MsgKey.BACKUP_GOAL_INVALID)
        val mime = g.photoMimeType
        val encoded = g.photoBase64
        if (mime != null && encoded != null) {
            requireMsg(isValidText(mime, MAX_MIME) && mime.startsWith("image/"), MsgKey.BACKUP_GOAL_INVALID)
            val decoded = runCatching { Base64.getDecoder().decode(encoded) }.getOrNull()
                .orFailMsg(MsgKey.BACKUP_GOAL_INVALID)
            requireMsg(decoded.size.toLong() in 1L..MAX_GOAL_PHOTO_BYTES, MsgKey.BACKUP_GOAL_INVALID)
        }
    }
}

/** Validasi batas pengeluaran: kategori pengeluaran ada, unik per kategori, dan jadwal/siklus sah. */
internal fun validateSpendLimits(limits: List<SpendLimitDto>, categoryById: Map<Long, CategoryDto>) {
    requireMsg(limits.map { it.id }.allUnique(), MsgKey.BACKUP_ID_DUPLICATE)
    requireMsg(limits.map { it.categoryId }.allUnique(), MsgKey.BACKUP_SPEND_LIMIT_INVALID)
    limits.forEach { limit ->
        val category = categoryById[limit.categoryId].orFailMsg(MsgKey.BACKUP_SPEND_LIMIT_INVALID)
        requireMsg(category.kind == "EXPENSE", MsgKey.BACKUP_SPEND_LIMIT_INVALID)
        val period = enumValueOrNull<SpendLimitPeriod>(limit.period)
            .orFailMsg(MsgKey.BACKUP_SPEND_LIMIT_INVALID)
        val anchorDate = limit.anchorEpochDay?.let { epoch ->
            runCatching { LocalDate.ofEpochDay(epoch) }.getOrNull() ?: failMsg(MsgKey.BACKUP_SPEND_LIMIT_INVALID)
        }
        requireMsg(
            limit.anchorDay == null || limit.anchorDay in SpendLimitRules.MIN_ANCHOR_DAY..SpendLimitRules.MAX_ANCHOR_DAY,
            MsgKey.BACKUP_SPEND_LIMIT_INVALID,
        )
        val draft = SpendLimitDraft(
            categoryId = limit.categoryId,
            amount = Money(limit.amount),
            period = period,
            anchorDay = limit.anchorDay,
            anchorDate = anchorDate,
        )
        requireMsg(SpendLimitRules.validate(draft) == null, MsgKey.BACKUP_SPEND_LIMIT_INVALID)
    }
}

/** Validasi kode mata uang dompet dan data kurs pada transaksi valas. */
internal fun validateCurrenciesAndFx(wallets: List<WalletDto>, transactions: List<TransactionDto>) {
    wallets.forEach { wallet ->
        requireMsg(enumValueOrNull<Currency>(wallet.currency) != null, MsgKey.BACKUP_FILE_INVALID)
    }
    transactions.forEach { tx ->
        val code = tx.currency ?: return@forEach
        val currency = enumValueOrNull<Currency>(code).orFailMsg(MsgKey.BACKUP_TX_DATA_INVALID)
        if (currency != Currency.IDR) {
            requireMsg(tx.originalAmount != null && tx.originalAmount > 0L, MsgKey.BACKUP_TX_DATA_INVALID)
            val rate = tx.idrPerUnit?.toBigDecimalOrNull().orFailMsg(MsgKey.BACKUP_TX_DATA_INVALID)
            requireMsg(FxRules.isValidRate(rate), MsgKey.BACKUP_TX_DATA_INVALID)
        }
    }
}
