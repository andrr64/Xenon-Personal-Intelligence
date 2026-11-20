package com.andreas.xenon.core.ui.state

import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.domain.model.TransactionRecord

/** Pesan singkat untuk snackbar, termasuk aksi undo bila ada. */
data class UiEvent(val message: UiText, val undo: TransactionRecord? = null)
