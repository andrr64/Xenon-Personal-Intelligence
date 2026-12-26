package com.andreas.xenon.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Katalog ikon flat-design kustom milik Xenon (gaya Flat Geometric Duotone, 100% offline-first).
 * Seluruh artboard memakai grid tepat 24×24 dp (area aktif 20×20 dp) dengan tinta hitam ber-alpha
 * (0.18f untuk bidang isi duotone, 1.0f untuk garis geometris 1.85 dp) sehingga warna tint dari
 * `Icon(..., tint = ...)` otomatis mewarnai kedua lapisan di mode Terang maupun Gelap.
 */
object XenonIcons {
    private val Ink = SolidColor(Color.Black)
    private const val DUOTONE_ALPHA = 0.18f
    private const val STROKE_WIDTH = 1.85f
    private const val BADGE_STROKE_WIDTH = 1.6f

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

    /** Gelembung dialog geometris datar dengan bintang 4-sudut asisten Personal Intelligence. */
    private fun buildChat(): ImageVector = iconBuilder("Xenon.Chat").apply {
        path(fill = Ink, fillAlpha = DUOTONE_ALPHA) {
            moveTo(7f, 4f)
            horizontalLineTo(17f)
            quadTo(20.5f, 4f, 20.5f, 7.5f)
            verticalLineTo(14f)
            quadTo(20.5f, 17.5f, 17f, 17.5f)
            horizontalLineTo(8.2f)
            lineTo(3.5f, 20.5f)
            verticalLineTo(7.5f)
            quadTo(3.5f, 4f, 7f, 4f)
            close()
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(7f, 4f)
            horizontalLineTo(17f)
            quadTo(20.5f, 4f, 20.5f, 7.5f)
            verticalLineTo(14f)
            quadTo(20.5f, 17.5f, 17f, 17.5f)
            horizontalLineTo(8.2f)
            lineTo(3.5f, 20.5f)
            verticalLineTo(7.5f)
            quadTo(3.5f, 4f, 7f, 4f)
            close()
        }
        path(fill = Ink) {
            moveTo(12f, 7.25f)
            quadTo(12f, 10.75f, 15.5f, 10.75f)
            quadTo(12f, 10.75f, 12f, 14.25f)
            quadTo(12f, 10.75f, 8.5f, 10.75f)
            quadTo(12f, 10.75f, 12f, 7.25f)
            close()
        }
    }.build()

    /** Kartu/nota tagihan datar bergaris catatan dengan lencana jatuh tempo di sudut kanan bawah. */
    private fun buildDebt(): ImageVector = iconBuilder("Xenon.Debt").apply {
        path(fill = Ink, fillAlpha = DUOTONE_ALPHA) {
            moveTo(6f, 3.5f)
            horizontalLineTo(14f)
            quadTo(16.5f, 3.5f, 16.5f, 6f)
            verticalLineTo(18f)
            quadTo(16.5f, 20.5f, 14f, 20.5f)
            horizontalLineTo(6f)
            quadTo(3.5f, 20.5f, 3.5f, 18f)
            verticalLineTo(6f)
            quadTo(3.5f, 3.5f, 6f, 3.5f)
            close()
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(16.5f, 11f)
            verticalLineTo(6f)
            quadTo(16.5f, 3.5f, 14f, 3.5f)
            horizontalLineTo(6f)
            quadTo(3.5f, 3.5f, 3.5f, 6f)
            verticalLineTo(18f)
            quadTo(3.5f, 20.5f, 6f, 20.5f)
            horizontalLineTo(11.7f)
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(7f, 8f)
            horizontalLineTo(13f)
            moveTo(7f, 12f)
            horizontalLineTo(11f)
            moveTo(7f, 16f)
            horizontalLineTo(10f)
        }
        path(fill = Ink, fillAlpha = DUOTONE_ALPHA) {
            moveTo(20.5f, 16.5f)
            arcTo(3.5f, 3.5f, 0f, true, true, 13.5f, 16.5f)
            arcTo(3.5f, 3.5f, 0f, true, true, 20.5f, 16.5f)
            close()
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(20.5f, 16.5f)
            arcTo(3.5f, 3.5f, 0f, true, true, 13.5f, 16.5f)
            arcTo(3.5f, 3.5f, 0f, true, true, 20.5f, 16.5f)
            close()
        }
        path(
            stroke = Ink,
            strokeLineWidth = BADGE_STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(17f, 14.9f)
            verticalLineTo(16.6f)
            lineTo(18.3f, 17.3f)
        }
    }.build()

    /** Grafik proyeksi horizon naik dengan bidang duotone datar dan bintang penunjuk arah. */
    private fun buildFuture(): ImageVector = iconBuilder("Xenon.Future").apply {
        path(fill = Ink, fillAlpha = DUOTONE_ALPHA) {
            moveTo(4f, 19.5f)
            verticalLineTo(15.5f)
            lineTo(9.5f, 11.5f)
            lineTo(13.5f, 13.5f)
            lineTo(20f, 7.5f)
            verticalLineTo(19.5f)
            close()
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4f, 15.5f)
            lineTo(9.5f, 11.5f)
            lineTo(13.5f, 13.5f)
            lineTo(20f, 7.5f)
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(3.5f, 19.5f)
            horizontalLineTo(20.5f)
        }
        path(fill = Ink) {
            moveTo(7.5f, 3.6f)
            quadTo(7.5f, 6.2f, 10.1f, 6.2f)
            quadTo(7.5f, 6.2f, 7.5f, 8.8f)
            quadTo(7.5f, 6.2f, 4.9f, 6.2f)
            quadTo(7.5f, 6.2f, 7.5f, 3.6f)
            close()
        }
    }.build()

    /** Dua jalur arus kas datar berlawanan arah di atas bidang kapsul duotone lembut. */
    private fun buildTransactions(): ImageVector = iconBuilder("Xenon.Transactions").apply {
        path(fill = Ink, fillAlpha = DUOTONE_ALPHA) {
            moveTo(7.5f, 4.5f)
            horizontalLineTo(16.5f)
            quadTo(20f, 4.5f, 20f, 8f)
            verticalLineTo(16f)
            quadTo(20f, 19.5f, 16.5f, 19.5f)
            horizontalLineTo(7.5f)
            quadTo(4f, 19.5f, 4f, 16f)
            verticalLineTo(8f)
            quadTo(4f, 4.5f, 7.5f, 4.5f)
            close()
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(6.5f, 9f)
            horizontalLineTo(17.5f)
            moveTo(14.5f, 6f)
            lineTo(17.5f, 9f)
            lineTo(14.5f, 12f)
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(17.5f, 15f)
            horizontalLineTo(6.5f)
            moveTo(9.5f, 12f)
            lineTo(6.5f, 15f)
            lineTo(9.5f, 18f)
        }
    }.build()

    /** Indikator batas pengeluaran datar (busur meter duotone + jarum penunjuk ke ambang atas). */
    private fun buildSpendLimit(): ImageVector = iconBuilder("Xenon.SpendLimit").apply {
        path(fill = Ink, fillAlpha = DUOTONE_ALPHA) {
            moveTo(4.5f, 17.2f)
            arcTo(8f, 8f, 0f, true, true, 19.5f, 17.2f)
            close()
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4.5f, 17.2f)
            arcTo(8f, 8f, 0f, true, true, 19.5f, 17.2f)
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(12f, 6.5f)
            verticalLineTo(8.6f)
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(12f, 15f)
            lineTo(15.6f, 10.6f)
        }
        path(fill = Ink) {
            moveTo(13.5f, 15f)
            arcTo(1.5f, 1.5f, 0f, true, true, 10.5f, 15f)
            arcTo(1.5f, 1.5f, 0f, true, true, 13.5f, 15f)
            close()
        }
    }.build()

    /** Grafik tiga pilar datar duotone di atas garis dasar. */
    private fun buildChart(): ImageVector = iconBuilder("Xenon.Chart").apply {
        val pillars = listOf(
            Triple(4.75f, 8.25f, 12.5f),
            Triple(10.25f, 13.75f, 5.5f),
            Triple(15.75f, 19.25f, 9.5f),
        )
        pillars.forEach { (left, right, top) ->
            val r = 1.2f
            path(fill = Ink, fillAlpha = DUOTONE_ALPHA) {
                moveTo(left, 19.5f)
                verticalLineTo(top + r)
                quadTo(left, top, left + r, top)
                horizontalLineTo(right - r)
                quadTo(right, top, right, top + r)
                verticalLineTo(19.5f)
                close()
            }
            path(
                stroke = Ink,
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(left, 19.5f)
                verticalLineTo(top + r)
                quadTo(left, top, left + r, top)
                horizontalLineTo(right - r)
                quadTo(right, top, right, top + r)
                verticalLineTo(19.5f)
            }
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(3.5f, 19.5f)
            horizontalLineTo(20.5f)
        }
    }.build()

    /** Lingkaran siklus berulang dua arah datar (duotone lembut + dua busur panah). */
    private fun buildRecurring(): ImageVector = iconBuilder("Xenon.Recurring").apply {
        path(fill = Ink, fillAlpha = DUOTONE_ALPHA) {
            moveTo(18.5f, 12f)
            arcTo(6.5f, 6.5f, 0f, true, true, 5.5f, 12f)
            arcTo(6.5f, 6.5f, 0f, true, true, 18.5f, 12f)
            close()
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(5.5f, 12f)
            arcTo(6.5f, 6.5f, 0f, false, true, 16.6f, 7.4f)
            moveTo(13.8f, 7.4f)
            horizontalLineTo(16.6f)
            verticalLineTo(4.6f)
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(18.5f, 12f)
            arcTo(6.5f, 6.5f, 0f, false, true, 7.4f, 16.6f)
            moveTo(10.2f, 16.6f)
            horizontalLineTo(7.4f)
            verticalLineTo(19.4f)
        }
    }.build()

    /** Sasaran impian datar (cakram duotone + cincin target terbuka + anak panah menuju pusat). */
    private fun buildGoal(): ImageVector = iconBuilder("Xenon.Goal").apply {
        path(fill = Ink, fillAlpha = DUOTONE_ALPHA) {
            moveTo(20f, 12f)
            arcTo(8f, 8f, 0f, true, true, 4f, 12f)
            arcTo(8f, 8f, 0f, true, true, 20f, 12f)
            close()
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(19.6f, 9.5f)
            arcTo(8f, 8f, 0f, true, true, 14.5f, 4.4f)
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(16.3f, 10.6f)
            arcTo(4.5f, 4.5f, 0f, true, true, 13.4f, 7.7f)
        }
        path(fill = Ink) {
            moveTo(13.6f, 12f)
            arcTo(1.6f, 1.6f, 0f, true, true, 10.4f, 12f)
            arcTo(1.6f, 1.6f, 0f, true, true, 13.6f, 12f)
            close()
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(19.5f, 4.5f)
            lineTo(12f, 12f)
            moveTo(17f, 4.5f)
            horizontalLineTo(19.5f)
            verticalLineTo(7f)
        }
    }.build()
}
