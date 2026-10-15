package com.andreas.smartmoney.navigation

import kotlinx.serialization.Serializable

/** Rute bertipe (type-safe) dengan kotlinx.serialization (dokumen 06 §2). */

@Serializable data object IntroRoute
@Serializable data object FeaturesRoute
@Serializable data object SetupRoute

@Serializable data object DashboardRoute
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
