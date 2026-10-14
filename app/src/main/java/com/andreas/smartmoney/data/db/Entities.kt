package com.andreas.smartmoney.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Tabel sesuai dokumen 02 §2. Uang disimpan sebagai Long (minor unit). */

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val initialBalance: Long,
    val currency: String = "IDR",
    val colorHex: String?,
    val isArchived: Boolean = false,
    val createdAt: Long,
)

@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["systemKey"], unique = true),
        Index(value = ["kind", "name"], unique = true),
    ],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String,
    val iconKey: String,
    val colorHex: String?,
    val systemKey: String?,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["toWalletId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["occurredAt"]),
        Index(value = ["walletId", "occurredAt"]),
        Index(value = ["toWalletId"]),
        Index(value = ["categoryId", "occurredAt"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amount: Long,
    val walletId: Long,
    val toWalletId: Long?,
    val categoryId: Long?,
    val note: String = "",
    val occurredAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val source: String = "USER",
)

@Entity(tableName = "ai_credentials", indices = [Index(value = ["provider", "priority"])])
data class AiCredentialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val provider: String,
    val label: String,
    val apiKey: String,
    val baseUrl: String?,
    val priority: Int,
    val enabled: Boolean = true,
    val status: String = "ACTIVE",
    val cooldownUntil: Long? = null,
    val failCount: Int = 0,
    val lastError: String? = null,
    val lastUsedAt: Long? = null,
    val createdAt: Long,
)

@Entity(tableName = "ai_provider_configs")
data class AiProviderConfigEntity(
    @PrimaryKey val provider: String,
    val model: String?,
)
