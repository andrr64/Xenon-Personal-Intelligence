package com.andreas.smartmoney.domain.repository

import com.andreas.smartmoney.domain.model.Currency
import com.andreas.smartmoney.domain.model.ExchangeRate
import java.time.LocalDate

/** Kurs mata uang terhadap rupiah. Implementasinya di data/fx; domain tidak tahu soal jaringan. */
interface ExchangeRateRepository {
    /**
     * Kurs [currency] ke rupiah untuk tanggal [date]. Memakai cache bila ada, lalu penyedia, lalu kurs terakhir yang
     * tersimpan. Melempar UserMessageException bila tidak ada kurs sama sekali.
     */
    suspend fun rateOn(currency: Currency, date: LocalDate): ExchangeRate
}
