package com.andreas.smartmoney.core.ui.state

import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.domain.model.TransactionRecord

/** Pesan singkat untuk snackbar, termasuk aksi undo bila ada. */
data class UiEvent(val message: UiText, val undo: TransactionRecord? = null)
