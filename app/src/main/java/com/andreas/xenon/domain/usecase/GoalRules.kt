package com.andreas.xenon.domain.usecase

import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.validation.isValidText
import com.andreas.xenon.domain.model.GoalDraft

/** Aturan impian: validasi isian. Target waktu tidak punya batasan tambahan. */
object GoalRules {
    const val MAX_TITLE = 60
    const val MAX_DESCRIPTION = 300

    fun validate(draft: GoalDraft): UserMsg? {
        if (!isValidText(draft.title, MAX_TITLE)) return userMsg(MsgKey.GOAL_TITLE_INVALID, MAX_TITLE)
        if (!isValidText(draft.description, MAX_DESCRIPTION, allowEmpty = true)) {
            return userMsg(MsgKey.GOAL_DESCRIPTION_TOO_LONG, MAX_DESCRIPTION)
        }
        return draft.price.validatePositive()
    }
}
