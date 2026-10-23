package com.andreas.smartmoney.data.fx

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.ExchangeRateEntity
import com.andreas.smartmoney.domain.model.Currency
import com.andreas.smartmoney.domain.model.ExchangeRate
import com.andreas.smartmoney.domain.model.RateSource
import com.andreas.smartmoney.domain.repository.ExchangeRateRepository
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Urutan: cache untuk tanggal itu, lalu penyedia (hasilnya disimpan ke cache), lalu kurs terakhir yang tersimpan.
 * Rupiah selalu 1 tanpa jaringan.
 */
class ExchangeRateRepositoryImpl(
    private val db: AppDatabase,
    private val provider: FrankfurterClient,
) : ExchangeRateRepository {
    private val dao = db.exchangeRateDao()

    override suspend fun rateOn(currency: Currency, date: LocalDate): ExchangeRate {
        if (currency == Currency.IDR) return ExchangeRate(currency, date, BigDecimal.ONE, date, RateSource.AUTO)
        val key = date.toString()
        dao.find(currency.name, key)?.let { return it.toDomain(currency, date, RateSource.CACHE) }

        provider.rateFor(currency, date)?.let { (sourceDate, rate) ->
            val entity = ExchangeRateEntity(currency.name, key, rate.toPlainString(), sourceDate.toString(), RateSource.AUTO.name)
            dao.upsert(entity)
            return entity.toDomain(currency, date, RateSource.AUTO)
        }

        dao.nearestBefore(currency.name, key)?.let { return it.toDomain(currency, date, RateSource.CACHE) }
        throw UserMessageException(userMsg(MsgKey.FX_RATE_UNAVAILABLE))
    }

    private fun ExchangeRateEntity.toDomain(currency: Currency, date: LocalDate, source: RateSource) = ExchangeRate(
        currency = currency,
        date = date,
        idrPerUnit = BigDecimal(idrPerUnit),
        sourceDate = LocalDate.parse(sourceDate),
        source = source,
    )
}
