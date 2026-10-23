package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.GoalDraft

/** Aturan impian: validasi isian. Target waktu tidak punya batasan tambahan. */
object GoalRules {
    const val MAX_TITLE = 60
    const val MAX_DESCRIPTION = 300

    fun validate(draft: GoalDraft): UserMsg? {
        val title = draft.title.trim()
        if (title.isEmpty() || title.length > MAX_TITLE) return userMsg(MsgKey.GOAL_TITLE_INVALID, MAX_TITLE)
        if (draft.description.trim().length > MAX_DESCRIPTION) {
            return userMsg(MsgKey.GOAL_DESCRIPTION_TOO_LONG, MAX_DESCRIPTION)
        }
        if (draft.price.minor <= 0L) return userMsg(MsgKey.AMOUNT_NOT_POSITIVE)
        if (draft.price > Money(Money.MAX_PER_TRANSACTION)) return userMsg(MsgKey.AMOUNT_TOO_LARGE)
        return null
    }
}
