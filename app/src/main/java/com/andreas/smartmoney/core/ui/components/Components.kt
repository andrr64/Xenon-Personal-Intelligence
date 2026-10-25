package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.labels.labelRes
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors
import com.andreas.smartmoney.domain.model.TxType

/* ---------- Nominal ---------- */

/** Nominal dengan tanda dan warna sesuai jenis. Angka tabular agar kolom nominal rata. */
@Composable
fun AmountText(
    money: Money,
    modifier: Modifier = Modifier,
    type: TxType? = null,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = FontWeight.SemiBold,
) {
    val colors = LocalMoneyColors.current
    val (prefix, typeColor) = when (type) {
        TxType.INCOME -> "+ " to colors.income
        TxType.EXPENSE -> "− " to colors.expense
        TxType.TRANSFER -> "" to MaterialTheme.colorScheme.onSurface
        null -> "" to MaterialTheme.colorScheme.onSurface
    }
    // Saldo (tanpa jenis) ikut disembunyikan saat pengguna menyembunyikan saldo. Nominal transaksi tetap terlihat.
    val hideBalance = type == null && LocalBalanceVisibility.current?.hidden == true
    // Dengan jenis, tanda +/− ditampilkan sebagai awalan; tanpa jenis (saldo), tanda minus asli dipertahankan.
    val text = when {
        hideBalance -> "Rp " + BALANCE_MASK
        type != null -> prefix + money.formatRupiah().removePrefix("-")
        else -> money.formatRupiah().replaceFirst("-", "−")
    }
    val typeLabel = type?.let { stringResource(it.labelRes()) } ?: stringResource(R.string.ui_money_fallback)
    val description = if (hideBalance) {
        stringResource(R.string.balance_hidden_description)
    } else {
        typeLabel + " " + money.formatRupiah()
    }
    Text(
        text = text,
        modifier = modifier.semantics {
            contentDescription = description
        },
        style = style,
        color = if (color == Color.Unspecified) typeColor else color,
        fontWeight = fontWeight,
        maxLines = 1,
    )
}

fun String.toComposeColor(): Color? = runCatching { Color(this.toColorInt()) }.getOrNull()

/* ---------- Kartu saldo ---------- */

/* ---------- Teks dan tata letak ---------- */

/** Titik bulat kecil, mis. penanda status. */
@Composable
fun Dot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(8.dp).background(color, CircleShape))
}
