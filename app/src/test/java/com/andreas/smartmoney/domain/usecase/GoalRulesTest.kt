package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.domain.model.GoalDraft
import com.andreas.smartmoney.domain.model.GoalPhotoChange
import com.andreas.smartmoney.domain.model.GoalPriority
import com.andreas.smartmoney.domain.model.GoalTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoalRulesTest {
    private fun draft(
        title: String = "Laptop baru",
        description: String = "",
        price: Long = 12_000_000L,
    ) = GoalDraft(
        title = title,
        description = description,
        price = Money(price),
        priority = GoalPriority.PRIMARY,
        target = GoalTarget.None,
        photo = GoalPhotoChange.Keep,
    )

    @Test
    fun `validasi menolak judul kosong dan judul terlalu panjang`() {
        assertEquals(MsgKey.GOAL_TITLE_INVALID, GoalRules.validate(draft(title = "   "))?.key)
        val tooLong = "x".repeat(GoalRules.MAX_TITLE + 1)
        assertEquals(MsgKey.GOAL_TITLE_INVALID, GoalRules.validate(draft(title = tooLong))?.key)
        assertNull(GoalRules.validate(draft(title = "x".repeat(GoalRules.MAX_TITLE))))
    }

    @Test
    fun `deskripsi boleh kosong tetapi tidak boleh melebihi batas`() {
        assertNull(GoalRules.validate(draft(description = "")))
        assertEquals(
            MsgKey.GOAL_DESCRIPTION_TOO_LONG,
            GoalRules.validate(draft(description = "x".repeat(GoalRules.MAX_DESCRIPTION + 1)))?.key,
        )
    }

    @Test
    fun `harga harus lebih dari nol dan tidak melebihi batas transaksi`() {
        assertEquals(MsgKey.AMOUNT_NOT_POSITIVE, GoalRules.validate(draft(price = 0L))?.key)
        assertEquals(
            MsgKey.AMOUNT_TOO_LARGE,
            GoalRules.validate(draft(price = Money.MAX_PER_TRANSACTION + 1))?.key,
        )
        assertNull(GoalRules.validate(draft(price = 1L)))
    }
}
