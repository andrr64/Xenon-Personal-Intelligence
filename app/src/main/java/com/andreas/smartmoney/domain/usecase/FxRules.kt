package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.Currency
import java.math.BigDecimal
import java.math.RoundingMode

/** Aturan konversi mata uang. Murni Kotlin: tidak memakai Android, Room, atau jaringan. */
object FxRules {
    /** Rupiah untuk nominal [originalMinor] dalam [currency], dengan kurs [idrPerUnit] per satuan. Dibulatkan ke rupiah. */
    fun toIdr(originalMinor: Long, currency: Currency, idrPerUnit: BigDecimal): Money {
        if (currency == Currency.IDR) return Money(originalMinor)
        val units = BigDecimal.valueOf(originalMinor).movePointLeft(currency.digits)
        return Money(units.multiply(idrPerUnit).setScale(0, RoundingMode.HALF_UP).toLong())
    }

    /** Nominal dalam [currency] dari rupiah, untuk tampilan dan untuk mengisi ulang formulir. */
    fun fromIdr(idr: Money, currency: Currency, idrPerUnit: BigDecimal): Long {
        if (currency == Currency.IDR) return idr.minor
        if (idrPerUnit.signum() <= 0) return 0L
        val units = BigDecimal.valueOf(idr.minor).divide(idrPerUnit, currency.digits, RoundingMode.HALF_UP)
        return units.movePointRight(currency.digits).setScale(0, RoundingMode.HALF_UP).toLong()
    }

    /** Kurs valid: lebih dari nol. Kurs nol atau negatif ditolak sebelum disimpan. */
    fun isValidRate(idrPerUnit: BigDecimal): Boolean = idrPerUnit.signum() > 0
}
