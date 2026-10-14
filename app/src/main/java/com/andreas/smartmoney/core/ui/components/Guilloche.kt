package com.andreas.smartmoney.core.ui.components

import android.util.LruCache
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.theme.BanknoteAmountStyle
import com.andreas.smartmoney.core.ui.theme.LocalBanknote
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Cetakan pengaman ala uang kertas: satu rosette (keluarga hypotrochoid) dan dua pita gelombang
 * bersilangan. Digambar lewat Canvas, tanpa aset gambar.
 *
 * Menggambar puluhan ribu segmen garis di setiap frame itu mahal, jadi hasilnya dirender sekali ke bitmap
 * dan disimpan di [GuillocheCache]; setiap frame hanya menggambar bitmap itu. Pindah tab memakai bitmap
 * yang sama selama ukuran dan warnanya sama.
 *
 * @param rosetteCenter pusat rosette sebagai pecahan lebar dan tinggi (0..1).
 * @param rosetteRadius jari-jari rosette sebagai pecahan dari tinggi.
 */
fun Modifier.guilloche(
    line: Color,
    rosetteCenter: Offset = Offset(0.88f, 0.32f),
    rosetteRadius: Float = 0.95f,
    waves: Boolean = true,
    frame: Boolean = true,
    strength: Float = 1f,
): Modifier = drawWithCache {
    val width = size.width.toInt()
    val height = size.height.toInt()
    if (width <= 0 || height <= 0) return@drawWithCache onDrawBehind { }
    val key = GuillocheKey(
        width, height, rosetteCenter.x, rosetteCenter.y, rosetteRadius, waves, frame, strength,
        line.toArgb(), density,
    )
    val bitmap = GuillocheCache.get(key) ?: run {
        val image = ImageBitmap(width, height)
        CanvasDrawScope().draw(this, layoutDirection, Canvas(image), Size(width.toFloat(), height.toFloat())) {
            drawGuilloche(line, rosetteCenter, rosetteRadius, waves, frame, strength)
        }
        GuillocheCache.put(key, image)
        image
    }
    onDrawBehind { drawImage(bitmap) }
}

private data class GuillocheKey(
    val width: Int,
    val height: Int,
    val cx: Float,
    val cy: Float,
    val radius: Float,
    val waves: Boolean,
    val frame: Boolean,
    val strength: Float,
    val color: Int,
    val density: Float,
)

private object GuillocheCache {
    // Batas 24 MB: kartu uang sekitar 1,5 MB, layar sambutan penuh sekitar 10 MB.
    private val cache = object : LruCache<GuillocheKey, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: GuillocheKey, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun get(key: GuillocheKey): ImageBitmap? = cache.get(key)

    fun put(key: GuillocheKey, value: ImageBitmap) {
        cache.put(key, value)
    }
}

private fun DrawScope.drawGuilloche(
    line: Color,
    rosetteCenter: Offset,
    rosetteRadius: Float,
    waves: Boolean,
    frame: Boolean,
    strength: Float,
) {
    val w = size.width
    val h = size.height
    val hair = 0.6.dp.toPx()

    if (waves) {
        val ribbons = Path()
        val baseY = h * 0.80f
        val amp = h * 0.075f
        val lambda = w / 7.5f
        for (band in 0..1) {
            for (j in 0 until RIBBON_LINES) {
                val phase = band * PI + j * 0.2
                val shift = j * h * 0.011f + band * h * 0.07f
                for (s in 0..RIBBON_STEPS) {
                    val x = w * s / RIBBON_STEPS
                    val y = baseY + shift + amp * sin(x / lambda + phase).toFloat()
                    if (s == 0) ribbons.moveTo(x, y) else ribbons.lineTo(x, y)
                }
            }
        }
        drawPath(ribbons, line.copy(alpha = 0.12f * strength), style = Stroke(hair))
    }

    val scale = h * rosetteRadius
    withTransform({
        translate(w * rosetteCenter.x, h * rosetteCenter.y)
        scale(scale, scale, Offset.Zero)
    }) {
        // Lebar garis ikut diskalakan, jadi dibagi agar tetap setipis rambut.
        drawPath(RosetteUnit, line.copy(alpha = 0.2f * strength), style = Stroke(hair / scale))
    }

    if (frame) {
        val inset = 8.dp.toPx()
        drawRoundRect(
            color = line.copy(alpha = 0.28f * strength),
            topLeft = Offset(inset, inset),
            size = Size(max(0f, w - inset * 2), max(0f, h - inset * 2)),
            cornerRadius = CornerRadius(22.dp.toPx()),
            style = Stroke(hair),
        )
    }
}

/**
 * Rosette hypotrochoid R=11, r=4 (menutup setelah t = 8π) dengan d yang berubah per kurva sehingga
 * terbentuk moiré. Jari-jari terluar dinormalkan menjadi 1. Dibangun sekali per proses.
 */
private val RosetteUnit: Path by lazy(LazyThreadSafetyMode.PUBLICATION) {
    val bigR = 11.0
    val smallR = 4.0
    val extent = (bigR - smallR) + DMAX
    Path().also { path ->
        for (i in 0 until CURVES) {
            val d = DMIN + (DMAX - DMIN) * i / (CURVES - 1)
            for (s in 0..STEPS) {
                val t = 8.0 * PI * s / STEPS
                val x = (bigR - smallR) * cos(t) + d * cos((bigR - smallR) / smallR * t)
                val y = (bigR - smallR) * sin(t) - d * sin((bigR - smallR) / smallR * t)
                val px = (x / extent).toFloat()
                val py = (y / extent).toFloat()
                if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
        }
    }
}

/** Membangun rosette lebih awal (aman dipanggil dari thread mana pun). */
fun prewarmGuilloche() {
    RosetteUnit
}

private const val CURVES = 26
private const val STEPS = 720
private const val DMIN = 2.0
private const val DMAX = 9.0
private const val RIBBON_LINES = 12
private const val RIBBON_STEPS = 160

/** Kartu "uang kertas": tinta tua, cetakan guilloche, teks terang. Satu-satunya kartu besar di aplikasi. */
@Composable
fun BanknoteCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val note = LocalBanknote.current
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(note.surface)
            .guilloche(note.line)
            .padding(contentPadding),
    ) {
        CompositionLocalProvider(LocalContentColor provides note.onSurface) {
            content()
        }
    }
}

/**
 * Isi standar kartu uang: judul, saldo besar, lalu dua angka pendamping (pemasukan dan pengeluaran).
 * Dipakai di Dashboard, Wallets, dan detail wallet.
 */
@Composable
fun BanknoteSummary(
    title: String,
    amount: Money,
    incomeLabel: String,
    income: Money,
    expenseLabel: String,
    expense: Money,
    modifier: Modifier = Modifier,
) {
    val note = LocalBanknote.current
    BanknoteCard(modifier) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = note.onSurface.copy(alpha = 0.8f))
        // Angka sangat panjang (ratusan miliar ke atas) mengecil agar tidak terpotong.
        val long = amount.formatRupiah().length > 16
        AmountText(
            money = amount,
            style = if (long) BanknoteAmountStyle.copy(fontSize = 28.sp, lineHeight = 36.sp) else BanknoteAmountStyle,
            color = note.onSurface,
            fontWeight = null,
            modifier = Modifier.padding(top = 6.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(top = 20.dp, bottom = 14.dp), color = note.line.copy(alpha = 0.22f))
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(incomeLabel, style = MaterialTheme.typography.labelMedium, color = note.onSurface.copy(alpha = 0.75f))
                Text(
                    "+ " + income.formatRupiah(),
                    style = MaterialTheme.typography.titleMedium,
                    color = note.income,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(expenseLabel, style = MaterialTheme.typography.labelMedium, color = note.onSurface.copy(alpha = 0.75f))
                Text(
                    "− " + expense.formatRupiah(),
                    style = MaterialTheme.typography.titleMedium,
                    color = note.expense,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
