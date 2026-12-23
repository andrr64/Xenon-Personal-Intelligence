package com.andreas.xenon.navigation

import kotlinx.serialization.Serializable

/** Rute bertipe (type-safe) dengan kotlinx.serialization (dokumen 06 §2). */

@Serializable data object IntroRoute
@Serializable data object FeaturesRoute
@Serializable data object SetupRoute

@Serializable data object DashboardRoute
@Serializable data object ToolsRoute
@Serializable data object WalletsRoute
@Serializable data object TransactionsRoute
@Serializable data object SettingsRoute
@Serializable data object AboutRoute
@Serializable data object ChatRoute

@Serializable data class WalletDetailRoute(val walletId: Long)
@Serializable data class WalletFormRoute(val walletId: Long = -1L)
@Serializable data class TransactionFormRoute(
    val txId: Long = -1L,
    val walletId: Long = -1L,
    val type: String = "EXPENSE",
)

@Serializable data object SecurityRoute
@Serializable data object AppearanceRoute
@Serializable data object CategoriesRoute
@Serializable data object AiRoute
@Serializable data class CredentialFormRoute(
    val credentialId: Long = -1L,
    val provider: String = "OPENAI",
)
@Serializable data object DataRoute

@Serializable data object FutureRoute
@Serializable data class IncomePlanFormRoute(val planId: Long = -1L)
@Serializable data class ExpensePlanFormRoute(val planId: Long = -1L)
/** Rincian satu bulan proyeksi Future. */
@Serializable data class FutureMonthRoute(val year: Int, val month: Int)

@Serializable data object HutangRoute
@Serializable data class DebtFormRoute(
    val debtId: Long = -1L,
    val installment: Boolean = false,
    val jsonMode: Boolean = false,
)
/** Detail satu hutang (termasuk satu cicilan), atau ringkasan cicilan bila [planId] terisi. */
@Serializable data class DebtDetailRoute(val debtId: Long = -1L, val planId: Long = -1L)

/** Daftar transaksi berulang, dan formnya (dokumen 09 §4). */
@Serializable data object RecurringRoute
@Serializable data class RecurringFormRoute(val ruleId: Long = -1L)

/** Daftar impian, dan formnya (impian baru bila [goalId] kosong). */
@Serializable data object GoalsRoute
@Serializable data class GoalFormRoute(val goalId: Long = -1L)

/** Daftar batas pengeluaran per kategori, dan formnya (batas baru bila [limitId] kosong). */
@Serializable data object SpendLimitsRoute
@Serializable data class SpendLimitFormRoute(val limitId: Long = -1L)
