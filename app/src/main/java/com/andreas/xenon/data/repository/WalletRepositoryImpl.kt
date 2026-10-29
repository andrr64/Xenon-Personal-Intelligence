package com.andreas.xenon.data.repository

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.data.db.AppDatabase
import com.andreas.xenon.data.db.WalletBalanceRow
import com.andreas.xenon.data.db.WalletEntity
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.Wallet
import com.andreas.xenon.domain.model.WalletDraft
import com.andreas.xenon.domain.model.WalletType
import com.andreas.xenon.domain.model.WalletWithBalance
import com.andreas.xenon.domain.repository.WalletRepository
import com.andreas.xenon.domain.usecase.WalletRules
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
