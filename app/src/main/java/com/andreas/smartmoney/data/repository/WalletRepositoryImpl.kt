package com.andreas.smartmoney.data.repository

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.WalletBalanceRow
import com.andreas.smartmoney.data.db.WalletEntity
import com.andreas.smartmoney.domain.model.Currency
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import com.andreas.smartmoney.domain.model.WalletWithBalance
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.usecase.WalletRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WalletRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : WalletRepository {
    private val dao = db.walletDao()

    override fun observeWallets(): Flow<List<WalletWithBalance>> =
        dao.observeBalances().map { rows -> rows.map { it.toDomain() } }

    override fun observeWallet(id: Long): Flow<WalletWithBalance?> =
        observeWallets().map { list -> list.firstOrNull { it.wallet.id == id } }

    override fun observeNetWorth(): Flow<Money> = observeWallets().map { WalletRules.netWorth(it) }

    override suspend fun wallets(): List<Wallet> = dao.all().map { it.toWallet() }

    override suspend fun create(draft: WalletDraft): Long =
        dao.insert(
            WalletEntity(
                name = validName(draft.name),
                type = draft.type.name,
                initialBalance = draft.initialBalance.minor,
                colorHex = draft.colorHex,
                createdAt = clock.nowMillis(),
            ),
        )

    override suspend fun update(id: Long, draft: WalletDraft) {
        val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.WALLET_NOT_FOUND))
        dao.update(
            existing.copy(
                name = validName(draft.name),
                type = draft.type.name,
                initialBalance = draft.initialBalance.minor,
                colorHex = draft.colorHex,
            ),
        )
    }

    override suspend fun archive(id: Long) {
        val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.WALLET_NOT_FOUND))
        val balance = Money(dao.balanceOf(id)?.balance ?: 0L)
        WalletRules.archiveError(balance)?.let { throw UserMessageException(it) }
        dao.update(existing.copy(isArchived = true))
    }
}

internal fun WalletBalanceRow.toDomain(): WalletWithBalance = WalletWithBalance(
    wallet = Wallet(
        id = id,
        name = name,
        type = WalletType.valueOf(type),
        colorHex = colorHex,
        isArchived = isArchived,
    ),
    balance = Money(balance),
)

internal fun WalletEntity.toWallet(): Wallet = Wallet(
    id = id,
    name = name,
    type = WalletType.valueOf(type),
    colorHex = colorHex,
    isArchived = isArchived,
    currency = Currency.of(currency),
)
