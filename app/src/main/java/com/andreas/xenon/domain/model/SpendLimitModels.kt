package com.andreas.xenon.domain.model

import com.andreas.xenon.core.money.Money
import java.time.LocalDate

/**
 * Periode batas pengeluaran.
 * - [DAILY]: hari ini.
 * - [WEEKLY]: Senin sampai Minggu.
 * - [MONTHLY]: tanggal 1 sampai akhir bulan.
 * - [CUSTOM_WEEKLY]: siklus mingguan berulang setiap 7 hari mulai dari [SpendLimit.anchorDate].
 * - [CUSTOM_DATE]: siklus bulanan mulai setiap tanggal [SpendLimit.anchorDay] (1–31) atau tanggal
 *   dari [SpendLimit.anchorDate]; bila tanggal melebihi panjang bulan (mis. 29–31 di Februari),
 *   dijepit ke hari terakhir bulan itu.
 */
enum class SpendLimitPeriod {
    DAILY,
    WEEKLY,
    MONTHLY,
    CUSTOM_WEEKLY,
    CUSTOM_DATE;

    val isCustom: Boolean get() = this == CUSTOM_WEEKLY || this == CUSTOM_DATE
}

/** Tingkat pemakaian batas. [NEAR] mulai pada 80 persen, [OVER] sejak batas tercapai. */
enum class SpendLimitLevel { OK, NEAR, OVER }

/** Batas pengeluaran untuk satu kategori. Satu kategori hanya boleh punya satu batas. */
data class SpendLimit(
    val id: Long,
    val categoryId: Long,
    val categoryName: String,
    val amount: Money,
    val period: SpendLimitPeriod,
    val categoryIconKey: String? = null,
    val categoryColorHex: String? = null,
    /** Tanggal reset bulanan (1–31) khusus untuk [SpendLimitPeriod.CUSTOM_DATE], null untuk periode lain. */
    val anchorDay: Int? = null,
    /** Tanggal mulai siklus untuk [SpendLimitPeriod.CUSTOM_WEEKLY] dan [SpendLimitPeriod.CUSTOM_DATE]. */
    val anchorDate: LocalDate? = null,
)

/** Rentang tanggal periode, kedua ujungnya ikut terhitung. */
data class PeriodWindow(val start: LocalDate, val end: LocalDate)

/** Batas beserta pemakaiannya pada periode yang memuat hari ini (atau periode pertama jika [isUpcoming]). */
data class SpendLimitStatus(
    val limit: SpendLimit,
    val spent: Money,
    val window: PeriodWindow,
    val level: SpendLimitLevel,
    val isUpcoming: Boolean = false,
) {
    /** Sisa anggaran. Bernilai nol atau negatif bila batas sudah tercapai atau terlampaui. */
    val remaining: Money get() = limit.amount - spent

    /** Bagian batas yang sudah terpakai, 0 sampai 1, untuk lebar batang pemakaian. */
    fun usageFraction(): Float =
        if (limit.amount.minor <= 0L) 0f else (spent.minor.toFloat() / limit.amount.minor).coerceIn(0f, 1f)
}

/** Isian form batas pengeluaran. [categoryId] kosong hanya saat form belum dilengkapi. */
data class SpendLimitDraft(
    val categoryId: Long?,
    val amount: Money,
    val period: SpendLimitPeriod,
    val anchorDay: Int? = null,
    val anchorDate: LocalDate? = null,
)
