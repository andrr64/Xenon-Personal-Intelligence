package com.andreas.smartmoney.core.ui.labels

import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.domain.model.DebtUrgency

/** Warna lencana tingkat urgensi hutang. */
internal fun DebtUrgency.tone(): Tone = when (this) {
    DebtUrgency.PRIMER -> Tone.Rose
    DebtUrgency.TERSIER -> Tone.Peach
    DebtUrgency.SEKUNDER -> Tone.Neutral
}
