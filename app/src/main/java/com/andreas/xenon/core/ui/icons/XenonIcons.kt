package com.andreas.xenon.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Katalog ikon **Pure Flat 2D Monochrome** kustom milik Xenon (rounded geometric ala Samsung One UI,
 * 100% offline-first). Seluruh artboard memakai grid tepat 24×24 dp dengan lapisan tinta solid
 * akromatik (`1.0f` primer, `0.45f` menengah, `0.22f` lembut) serta `EvenOdd` cutout tanpa gradien,
 * shadow, maupun efek 3D, sehingga seragam dengan [XenonNavIcons] di sidebar dan bottom navbar.
 */
object XenonIcons {
    private val Ink = SolidColor(Color.Black)
    private const val ALPHA_PRIMARY = 1.0f
    private const val ALPHA_MID = 0.45f
    private const val ALPHA_SOFT = 0.22f

    private var _chat: ImageVector? = null
    private var _debt: ImageVector? = null
    private var _future: ImageVector? = null
    private var _transactions: ImageVector? = null
    private var _spendLimit: ImageVector? = null
    private var _chart: ImageVector? = null
    private var _recurring: ImageVector? = null
    private var _goal: ImageVector? = null

    val Chat: ImageVector get() = _chat ?: buildChat().also { _chat = it }
    val Debt: ImageVector get() = _debt ?: buildDebt().also { _debt = it }
    val Future: ImageVector get() = _future ?: buildFuture().also { _future = it }
    val Transactions: ImageVector get() = _transactions ?: buildTransactions().also { _transactions = it }
    val SpendLimit: ImageVector get() = _spendLimit ?: buildSpendLimit().also { _spendLimit = it }
    val Chart: ImageVector get() = _chart ?: buildChart().also { _chart = it }
    val Recurring: ImageVector get() = _recurring ?: buildRecurring().also { _recurring = it }
    val Goal: ImageVector get() = _goal ?: buildGoal().also { _goal = it }

    private fun iconBuilder(name: String): ImageVector.Builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )

    private fun PathBuilder.roundedRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radius: Float,
    ) {
        val r = radius.coerceAtMost((right - left) / 2f).coerceAtMost((bottom - top) / 2f)
        moveTo(left + r, top)
        horizontalLineTo(right - r)
        quadTo(right, top, right, top + r)
        verticalLineTo(bottom - r)
        quadTo(right, bottom, right - r, bottom)
        horizontalLineTo(left + r)
        quadTo(left, bottom, left, bottom - r)
        verticalLineTo(top + r)
        quadTo(left, top, left + r, top)
        close()
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx + r, cy)
        arcTo(r, r, 0f, true, true, cx - r, cy)
        arcTo(r, r, 0f, true, true, cx + r, cy)
        close()
    }

    private fun PathBuilder.fourPointStar(cx: Float, cy: Float, radius: Float) {
        moveTo(cx, cy - radius)
        quadTo(cx, cy, cx + radius, cy)
        quadTo(cx, cy, cx, cy + radius)
        quadTo(cx, cy, cx - radius, cy)
        quadTo(cx, cy, cx, cy - radius)
        close()
    }

    private fun PathBuilder.speechBubble(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        tailX: Float,
        tailY: Float,
        radius: Float,
    ) {
        moveTo(left + radius, top)
        horizontalLineTo(right - radius)
        quadTo(right, top, right, top + radius)
        verticalLineTo(bottom - radius)
        quadTo(right, bottom, right - radius, bottom)
        horizontalLineTo(left + radius * 1.35f)
        lineTo(tailX, tailY)
        quadTo(left + 0.3f, tailY + 0.8f, left + 0.3f, bottom - radius * 0.6f)
        verticalLineTo(top + radius)
        quadTo(left, top, left + radius, top)
        close()
    }

    private fun px(cx: Float, r: Float, deg: Float): Float = cx + r * cos(deg * PI / 180.0).toFloat()
    private fun py(cy: Float, r: Float, deg: Float): Float = cy + r * sin(deg * PI / 180.0).toFloat()

    /** Busur cincin solid berujung bulat searah jarum jam (derajat layar: 0° = kanan, 90° = bawah). */
    private fun PathBuilder.roundedAnnularArc(
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        startDeg: Float,
        endDeg: Float,
    ) {
        val capR = (rOut - rIn) / 2f
        val largeArc = (endDeg - startDeg) > 180f
        moveTo(px(cx, rOut, startDeg), py(cy, rOut, startDeg))
        arcTo(rOut, rOut, 0f, largeArc, true, px(cx, rOut, endDeg), py(cy, rOut, endDeg))
        arcTo(capR, capR, 0f, false, true, px(cx, rIn, endDeg), py(cy, rIn, endDeg))
        arcTo(rIn, rIn, 0f, largeArc, false, px(cx, rIn, startDeg), py(cy, rIn, startDeg))
        arcTo(capR, capR, 0f, false, true, px(cx, rOut, startDeg), py(cy, rOut, startDeg))
        close()
    }

    /** Panah siklus solid berujung pangkal bulat searah jarum jam di sekeliling ([cx], [cy]). */
    private fun PathBuilder.cycleArrow(
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        startDeg: Float,
        headBaseDeg: Float,
        tipDeg: Float,
        wingSpread: Float,
    ) {
        val capR = (rOut - rIn) / 2f
        val rMid = (rIn + rOut) / 2f
        val largeArc = (headBaseDeg - startDeg) > 180f
        moveTo(px(cx, rOut, startDeg), py(cy, rOut, startDeg))
        arcTo(rOut, rOut, 0f, largeArc, true, px(cx, rOut, headBaseDeg), py(cy, rOut, headBaseDeg))
        lineTo(px(cx, rOut + wingSpread, headBaseDeg), py(cy, rOut + wingSpread, headBaseDeg))
        lineTo(px(cx, rMid, tipDeg), py(cy, rMid, tipDeg))
        lineTo(px(cx, rIn - wingSpread, headBaseDeg), py(cy, rIn - wingSpread, headBaseDeg))
        lineTo(px(cx, rIn, headBaseDeg), py(cy, rIn, headBaseDeg))
        arcTo(rIn, rIn, 0f, largeArc, false, px(cx, rIn, startDeg), py(cy, rIn, startDeg))
        arcTo(capR, capR, 0f, false, true, px(cx, rOut, startDeg), py(cy, rOut, startDeg))
        close()
    }

    /** Panah horizontal solid membulat; [right] = true mengarah kanan, false mengarah kiri. */
    private fun PathBuilder.horizontalArrow(
        yCenter: Float,
        left: Float,
        right: Float,
        shaftHalf: Float,
        wingHalf: Float,
        headLen: Float,
        pointRight: Boolean,
    ) {
        if (pointRight) {
            val headX = right - headLen
            moveTo(left + shaftHalf, yCenter - shaftHalf)
            horizontalLineTo(headX)
            verticalLineTo(yCenter - wingHalf)
            lineTo(right, yCenter)
            lineTo(headX, yCenter + wingHalf)
            verticalLineTo(yCenter + shaftHalf)
            horizontalLineTo(left + shaftHalf)
            quadTo(left, yCenter + shaftHalf, left, yCenter)
            quadTo(left, yCenter - shaftHalf, left + shaftHalf, yCenter - shaftHalf)
            close()
        } else {
            val headX = left + headLen
            moveTo(right - shaftHalf, yCenter + shaftHalf)
            horizontalLineTo(headX)
            verticalLineTo(yCenter + wingHalf)
            lineTo(left, yCenter)
            lineTo(headX, yCenter - wingHalf)
            verticalLineTo(yCenter - shaftHalf)
            horizontalLineTo(right - shaftHalf)
            quadTo(right, yCenter - shaftHalf, right, yCenter)
            quadTo(right, yCenter + shaftHalf, right - shaftHalf, yCenter + shaftHalf)
            close()
        }
    }

    /** Gelembung dialog solid membulat dengan bintang 4-sudut EvenOdd cutout. */
    private fun buildChat(): ImageVector = iconBuilder("Xenon.Chat").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            speechBubble(left = 3.0f, top = 3.2f, right = 21.0f, bottom = 17.9f, tailX = 4.9f, tailY = 20.6f, radius = 4.6f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY, pathFillType = PathFillType.EvenOdd) {
            speechBubble(left = 4.3f, top = 4.5f, right = 19.7f, bottom = 16.6f, tailX = 5.9f, tailY = 19.0f, radius = 3.9f)
            fourPointStar(cx = 12f, cy = 10.55f, radius = 3.4f)
        }
    }.build()

    /** Kartu tagihan membulat (cutout EvenOdd baris catatan) dengan lencana jam jatuh tempo solid. */
    private fun buildDebt(): ImageVector = iconBuilder("Xenon.Debt").apply {
        path(fill = Ink, fillAlpha = ALPHA_MID, pathFillType = PathFillType.EvenOdd) {
            roundedRect(left = 3.4f, top = 3.2f, right = 16.8f, bottom = 20.4f, radius = 3.0f)
            roundedRect(left = 6.0f, top = 6.8f, right = 13.8f, bottom = 8.8f, radius = 1.0f)
            roundedRect(left = 6.0f, top = 10.6f, right = 10.8f, bottom = 12.6f, radius = 1.0f)
            roundedRect(left = 6.0f, top = 14.4f, right = 10.0f, bottom = 16.4f, radius = 1.0f)
        }
        // Lencana jam jatuh tempo bulat dengan potongan jarum L tunggal (tanpa tumpang-tindih EvenOdd).
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY, pathFillType = PathFillType.EvenOdd) {
            circle(cx = 16.4f, cy = 16.4f, r = 4.6f)
            moveTo(15.65f, 13.7f)
            horizontalLineTo(17.15f)
            verticalLineTo(15.75f)
            horizontalLineTo(19.0f)
            verticalLineTo(17.25f)
            horizontalLineTo(15.65f)
            close()
        }
    }.build()

    /** Tiga pilar proyeksi naik bertingkat membulat di atas garis dasar dengan bintang kanan/kiri atas. */
    private fun buildFuture(): ImageVector = iconBuilder("Xenon.Future").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            roundedRect(left = 3.6f, top = 13.2f, right = 7.8f, bottom = 18.0f, radius = 1.5f)
        }
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            roundedRect(left = 9.9f, top = 9.6f, right = 14.1f, bottom = 18.0f, radius = 1.5f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            roundedRect(left = 16.2f, top = 4.8f, right = 20.4f, bottom = 18.0f, radius = 1.5f)
        }
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            roundedRect(left = 3.2f, top = 19.2f, right = 20.8f, bottom = 20.8f, radius = 0.8f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            fourPointStar(cx = 6.2f, cy = 6.8f, radius = 2.8f)
        }
    }.build()

    /** Dua panah arus kas solid berlawanan arah di dalam squircle lembut. */
    private fun buildTransactions(): ImageVector = iconBuilder("Xenon.Transactions").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            roundedRect(left = 3.2f, top = 3.6f, right = 20.8f, bottom = 20.4f, radius = 5.4f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            horizontalArrow(
                yCenter = 8.6f,
                left = 6.5f,
                right = 17.5f,
                shaftHalf = 1.0f,
                wingHalf = 2.7f,
                headLen = 3.5f,
                pointRight = true,
            )
        }
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            horizontalArrow(
                yCenter = 15.4f,
                left = 6.5f,
                right = 17.5f,
                shaftHalf = 1.0f,
                wingHalf = 2.7f,
                headLen = 3.5f,
                pointRight = false,
            )
        }
    }.build()

    /** Kapsul datar solid berujung bulat dari ([x1], [y1]) ke ([x2], [y2]) dengan ketebalan penuh [width]. */
    private fun PathBuilder.roundedSegment(x1: Float, y1: Float, x2: Float, y2: Float, width: Float) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (len <= 0f) return
        val ux = dx / len
        val uy = dy / len
        val r = width / 2f
        val nx = -uy * r
        val ny = ux * r
        moveTo(x1 + nx, y1 + ny)
        lineTo(x2 + nx, y2 + ny)
        arcTo(r, r, 0f, false, false, x2 - nx, y2 - ny)
        lineTo(x1 - nx, y1 - ny)
        arcTo(r, r, 0f, false, false, x1 + nx, y1 + ny)
        close()
    }

    /** Gauge setengah lingkaran solid membulat (track lembut + segmen batas + jarum & poros primer). */
    private fun buildSpendLimit(): ImageVector = iconBuilder("Xenon.SpendLimit").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            roundedAnnularArc(cx = 12f, cy = 14.8f, rIn = 5.2f, rOut = 8.6f, startDeg = 160f, endDeg = 380f)
        }
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            roundedAnnularArc(cx = 12f, cy = 14.8f, rIn = 5.2f, rOut = 8.6f, startDeg = 160f, endDeg = 305f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            roundedSegment(12f, 14.8f, px(12f, 6.2f, 305f), py(14.8f, 6.2f, 305f), width = 2.2f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY, pathFillType = PathFillType.EvenOdd) {
            circle(cx = 12f, cy = 14.8f, r = 2.4f)
            circle(cx = 12f, cy = 14.8f, r = 0.85f)
        }
    }.build()

    /** Grafik tiga pilar solid membulat dengan puncak di tengah di atas garis dasar lembut. */
    private fun buildChart(): ImageVector = iconBuilder("Xenon.Chart").apply {
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            roundedRect(left = 3.6f, top = 11.0f, right = 8.2f, bottom = 18.2f, radius = 1.7f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            roundedRect(left = 9.7f, top = 4.4f, right = 14.3f, bottom = 18.2f, radius = 1.7f)
        }
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            roundedRect(left = 15.8f, top = 8.0f, right = 20.4f, bottom = 18.2f, radius = 1.7f)
        }
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            roundedRect(left = 3.0f, top = 19.2f, right = 21.0f, bottom = 20.8f, radius = 0.8f)
        }
    }.build()

    /** Lingkaran siklus berulang dua arah dengan dua panah busur solid simetris dan inti lembut. */
    private fun buildRecurring(): ImageVector = iconBuilder("Xenon.Recurring").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            circle(cx = 12f, cy = 12f, r = 3.3f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            cycleArrow(
                cx = 12f,
                cy = 12f,
                rIn = 5.7f,
                rOut = 8.1f,
                startDeg = 188f,
                headBaseDeg = 304f,
                tipDeg = 338f,
                wingSpread = 1.4f,
            )
        }
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            cycleArrow(
                cx = 12f,
                cy = 12f,
                rIn = 5.7f,
                rOut = 8.1f,
                startDeg = 8f,
                headBaseDeg = 124f,
                tipDeg = 158f,
                wingSpread = 1.4f,
            )
        }
    }.build()

    /** Target sasaran konsentris datar (3 cakram bertingkat) dengan anak panah solid menuju pusat. */
    private fun buildGoal(): ImageVector = iconBuilder("Xenon.Goal").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            circle(cx = 11.0f, cy = 13.0f, r = 7.8f)
        }
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            circle(cx = 11.0f, cy = 13.0f, r = 5.0f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            circle(cx = 11.0f, cy = 13.0f, r = 2.3f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            roundedSegment(11.0f, 13.0f, 18.8f, 5.2f, width = 2.0f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            moveTo(17.2f, 3.6f)
            horizontalLineTo(19.6f)
            quadTo(20.6f, 3.6f, 20.6f, 4.6f)
            verticalLineTo(7.0f)
            lineTo(18.6f, 8.2f)
            lineTo(15.8f, 5.4f)
            close()
        }
    }.build()
}
