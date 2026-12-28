package com.andreas.xenon.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Katalog ikon **Pure Flat 2D Monochrome** khusus navigasi utama (bottom navbar) dan sidebar (`AppDrawer`).
 * Mengikuti prinsip rounded geometric ala Samsung One UI dengan lapisan tinta solid akromatik
 * (`1.0f` primer, `0.45f` menengah, `0.22f` lembut) serta `EvenOdd` cutout tanpa gradien, shadow,
 * maupun efek 3D. Karena memakai `SolidColor(Color.Black)` ber-alpha, tint dari `Icon(..., tint = ...)`
 * otomatis menyesuaikan kontras monokrom di Mode Terang maupun Mode Gelap.
 */
object XenonNavIcons {
    private val Ink = SolidColor(Color.Black)
    private const val ALPHA_PRIMARY = 1.0f
    private const val ALPHA_MID = 0.45f
    private const val ALPHA_SOFT = 0.22f
    private const val STROKE_WIDTH = 1.85f

    // Bottom Navbar — unselected & selected
    private var _home: ImageVector? = null
    private var _homeFilled: ImageVector? = null
    private var _tools: ImageVector? = null
    private var _toolsFilled: ImageVector? = null
    private var _chat: ImageVector? = null
    private var _chatFilled: ImageVector? = null
    private var _wallet: ImageVector? = null
    private var _walletFilled: ImageVector? = null

    // Sidebar / Drawer
    private var _appearance: ImageVector? = null
    private var _security: ImageVector? = null
    private var _categories: ImageVector? = null
    private var _assistant: ImageVector? = null
    private var _dataBackup: ImageVector? = null
    private var _settings: ImageVector? = null
    private var _about: ImageVector? = null

    val Home: ImageVector get() = _home ?: buildHome().also { _home = it }
    val HomeFilled: ImageVector get() = _homeFilled ?: buildHomeFilled().also { _homeFilled = it }
    val Tools: ImageVector get() = _tools ?: buildTools().also { _tools = it }
    val ToolsFilled: ImageVector get() = _toolsFilled ?: buildToolsFilled().also { _toolsFilled = it }
    val Chat: ImageVector get() = _chat ?: buildChat().also { _chat = it }
    val ChatFilled: ImageVector get() = _chatFilled ?: buildChatFilled().also { _chatFilled = it }
    val Wallet: ImageVector get() = _wallet ?: buildWallet().also { _wallet = it }
    val WalletFilled: ImageVector get() = _walletFilled ?: buildWalletFilled().also { _walletFilled = it }

    val Appearance: ImageVector get() = _appearance ?: buildAppearance().also { _appearance = it }
    val Security: ImageVector get() = _security ?: buildSecurity().also { _security = it }
    val Categories: ImageVector get() = _categories ?: buildCategories().also { _categories = it }
    val Assistant: ImageVector get() = _assistant ?: buildAssistant().also { _assistant = it }
    val DataBackup: ImageVector get() = _dataBackup ?: buildDataBackup().also { _dataBackup = it }
    val Settings: ImageVector get() = _settings ?: buildSettings().also { _settings = it }
    val About: ImageVector get() = _about ?: buildAbout().also { _about = it }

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

    private fun PathBuilder.houseBody() {
        moveTo(10.6f, 4.15f)
        quadTo(12f, 3.05f, 13.4f, 4.15f)
        lineTo(19.2f, 8.75f)
        quadTo(20.5f, 9.75f, 20.5f, 11.4f)
        verticalLineTo(17.5f)
        quadTo(20.5f, 20.2f, 17.8f, 20.2f)
        horizontalLineTo(6.2f)
        quadTo(3.5f, 20.2f, 3.5f, 17.5f)
        verticalLineTo(11.4f)
        quadTo(3.5f, 9.75f, 4.8f, 8.75f)
        close()
    }

    private fun PathBuilder.speechBubble() {
        moveTo(8f, 4f)
        horizontalLineTo(16f)
        quadTo(20.5f, 4f, 20.5f, 8.5f)
        verticalLineTo(12.8f)
        quadTo(20.5f, 17.2f, 16f, 17.2f)
        horizontalLineTo(9.4f)
        lineTo(5.6f, 20.1f)
        quadTo(3.8f, 21.1f, 3.8f, 19.1f)
        verticalLineTo(14.5f)
        quadTo(3.5f, 13.7f, 3.5f, 12.8f)
        verticalLineTo(8.5f)
        quadTo(3.5f, 4f, 8f, 4f)
        close()
    }

    // -------------------------------------------------------------------------
    // Bottom Navbar Icons (Unselected & Selected)
    // -------------------------------------------------------------------------

    /** Rumah membulat lembut ala One UI (unselected: isi lembut + garis tepi). */
    private fun buildHome(): ImageVector = iconBuilder("XenonNav.Home").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) { houseBody() }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) { houseBody() }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(10f, 20.1f)
            verticalLineTo(15.2f)
            quadTo(10f, 13.6f, 11.6f, 13.6f)
            horizontalLineTo(12.4f)
            quadTo(14f, 13.6f, 14f, 15.2f)
            verticalLineTo(20.1f)
        }
    }.build()

    /** Rumah solid membulat dengan pintu cutout negatif (selected). */
    private fun buildHomeFilled(): ImageVector = iconBuilder("XenonNav.HomeFilled").apply {
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY, pathFillType = PathFillType.EvenOdd) {
            houseBody()
            moveTo(9.7f, 20.2f)
            verticalLineTo(15.2f)
            quadTo(9.7f, 13.2f, 11.7f, 13.2f)
            horizontalLineTo(12.3f)
            quadTo(14.3f, 13.2f, 14.3f, 15.2f)
            verticalLineTo(20.2f)
            close()
        }
    }.build()

    /** Bento 2×2 membulat dengan ubin kanan-atas miring (unselected). */
    private fun buildTools(): ImageVector = iconBuilder("XenonNav.Tools").apply {
        // 3 squircle standar
        listOf(
            listOf(3.8f, 3.8f, 10.6f, 10.6f),
            listOf(3.8f, 13.4f, 10.6f, 20.2f),
            listOf(13.4f, 13.4f, 20.2f, 20.2f),
        ).forEach { (l, t, r, b) ->
            path(fill = Ink, fillAlpha = ALPHA_SOFT) { roundedRect(l, t, r, b, 2.3f) }
            path(
                stroke = Ink,
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) { roundedRect(l, t, r, b, 2.3f) }
        }
        // Ubin kanan-atas berbentuk belah ketupat membulat (aksen One UI)
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            moveTo(16.8f, 3.4f)
            quadTo(17.2f, 3.1f, 17.6f, 3.4f)
            lineTo(20.5f, 6.3f)
            quadTo(20.9f, 6.7f, 20.5f, 7.1f)
            lineTo(17.6f, 10f)
            quadTo(17.2f, 10.4f, 16.8f, 10f)
            lineTo(13.9f, 7.1f)
            quadTo(13.5f, 6.7f, 13.9f, 6.3f)
            close()
        }
    }.build()

    /** Bento 2×2 solid monokrom dengan ubin kanan-atas abu-abu menengah (selected). */
    private fun buildToolsFilled(): ImageVector = iconBuilder("XenonNav.ToolsFilled").apply {
        listOf(
            listOf(3.6f, 3.6f, 10.8f, 10.8f),
            listOf(3.6f, 13.2f, 10.8f, 20.4f),
            listOf(13.2f, 13.2f, 20.4f, 20.4f),
        ).forEach { (l, t, r, b) ->
            path(fill = Ink, fillAlpha = ALPHA_PRIMARY) { roundedRect(l, t, r, b, 2.5f) }
        }
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            moveTo(16.2f, 3.2f)
            quadTo(17f, 2.5f, 17.8f, 3.2f)
            lineTo(20.8f, 6.2f)
            quadTo(21.5f, 7f, 20.8f, 7.8f)
            lineTo(17.8f, 10.8f)
            quadTo(17f, 11.5f, 16.2f, 10.8f)
            lineTo(13.2f, 7.8f)
            quadTo(12.5f, 7f, 13.2f, 6.2f)
            close()
        }
    }.build()

    /** Gelembung chat organik membulat dengan dua garis kapsul singkat (unselected). */
    private fun buildChat(): ImageVector = iconBuilder("XenonNav.Chat").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) { speechBubble() }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) { speechBubble() }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(8.2f, 9.5f)
            horizontalLineTo(15.8f)
            moveTo(8.2f, 12.8f)
            horizontalLineTo(13f)
        }
    }.build()

    /** Gelembung chat solid dengan tiga titik percakapan EvenOdd cutout (selected). */
    private fun buildChatFilled(): ImageVector = iconBuilder("XenonNav.ChatFilled").apply {
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY, pathFillType = PathFillType.EvenOdd) {
            speechBubble()
            circle(8.4f, 10.6f, 1.15f)
            circle(12f, 10.6f, 1.15f)
            circle(15.6f, 10.6f, 1.15f)
        }
    }.build()

    /** Dompet membulat dengan lipatan kartu atas dan kancing sisi kanan (unselected). */
    private fun buildWallet(): ImageVector = iconBuilder("XenonNav.Wallet").apply {
        // Kartu lembut mengintip di atas dompet
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            roundedRect(5.2f, 3.9f, 18.2f, 8.2f, 2.2f)
        }
        // Badan dompet
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            roundedRect(3.4f, 6.8f, 20.4f, 19.6f, 3.4f)
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(5.6f, 6.8f)
            verticalLineTo(5.8f)
            quadTo(5.6f, 4.1f, 7.3f, 4.1f)
            horizontalLineTo(16.6f)
            quadTo(18.2f, 4.1f, 18.2f, 5.8f)
            verticalLineTo(6.8f)
        }
        path(
            stroke = Ink,
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) { roundedRect(3.4f, 6.8f, 20.4f, 19.6f, 3.4f) }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            circle(16.4f, 13.2f, 1.35f)
        }
    }.build()

    /** Dompet solid monokrom dengan lapisan kartu atas abu-abu menengah & kancing (selected). */
    private fun buildWalletFilled(): ImageVector = iconBuilder("XenonNav.WalletFilled").apply {
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            roundedRect(5.2f, 3.6f, 18.4f, 9.6f, 2.4f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY, pathFillType = PathFillType.EvenOdd) {
            roundedRect(3.2f, 6.8f, 20.6f, 19.8f, 3.6f)
            roundedRect(14.5f, 11.1f, 20.6f, 15.5f, 2.2f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            circle(16.8f, 13.3f, 1.15f)
        }
    }.build()

    // -------------------------------------------------------------------------
    // Sidebar / Drawer Icons (Pure Flat 2D Monochrome Solid Layering)
    // -------------------------------------------------------------------------

    /** Palet warna membulat monokrom dengan 3 lubang cat & lubang jempol EvenOdd. */
    private fun buildAppearance(): ImageVector = iconBuilder("XenonNav.Appearance").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            circle(12f, 12f, 9.2f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY, pathFillType = PathFillType.EvenOdd) {
            moveTo(12f, 3.4f)
            curveTo(7.1f, 3.4f, 3.4f, 7.1f, 3.4f, 11.8f)
            curveTo(3.4f, 16.5f, 7f, 20.2f, 11.6f, 20.2f)
            curveTo(13.2f, 20.2f, 14.3f, 19.2f, 14.3f, 17.8f)
            curveTo(14.3f, 17.1f, 14f, 16.6f, 13.9f, 16.1f)
            curveTo(13.8f, 15.2f, 14.5f, 14.5f, 15.5f, 14.5f)
            horizontalLineTo(17.1f)
            curveTo(19.1f, 14.5f, 20.6f, 13.1f, 20.6f, 11.1f)
            curveTo(20.6f, 6.7f, 16.8f, 3.4f, 12f, 3.4f)
            close()
            circle(7.9f, 10.6f, 1.25f)
            circle(11.1f, 7.7f, 1.25f)
            circle(15.2f, 8.6f, 1.25f)
            circle(8.9f, 15.1f, 1.25f)
        }
    }.build()

    /** Perisai membulat solid dengan simbol gembok/kunci EvenOdd di tengah. */
    private fun buildSecurity(): ImageVector = iconBuilder("XenonNav.Security").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            moveTo(12f, 2.7f)
            lineTo(20.2f, 5.9f)
            verticalLineTo(11.8f)
            curveTo(20.2f, 16.9f, 16.6f, 20.2f, 12f, 21.8f)
            curveTo(7.4f, 20.2f, 3.8f, 16.9f, 3.8f, 11.8f)
            verticalLineTo(5.9f)
            close()
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY, pathFillType = PathFillType.EvenOdd) {
            moveTo(12f, 4.1f)
            lineTo(18.9f, 6.8f)
            verticalLineTo(11.7f)
            curveTo(18.9f, 16f, 15.8f, 18.8f, 12f, 20.2f)
            curveTo(8.2f, 18.8f, 5.1f, 16f, 5.1f, 11.7f)
            verticalLineTo(6.8f)
            close()
            // Lubang kunci bulat + slot pil membulat
            circle(12f, 10.6f, 1.75f)
            roundedRect(11.15f, 11.6f, 12.85f, 15.2f, 0.85f)
        }
    }.build()

    /** Trio bentuk geometris membulat (persegi, lingkaran, kapsul) berlapis abu-abu. */
    private fun buildCategories(): ImageVector = iconBuilder("XenonNav.Categories").apply {
        // Bentuk atas tengah (segitiga/atap membulat)
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            moveTo(10.6f, 4.6f)
            quadTo(12f, 2.6f, 13.4f, 4.6f)
            lineTo(16.6f, 9.4f)
            quadTo(17.5f, 10.8f, 15.8f, 10.8f)
            horizontalLineTo(8.2f)
            quadTo(6.5f, 10.8f, 7.4f, 9.4f)
            close()
        }
        // Persegi membulat kiri bawah (primer)
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            roundedRect(3.6f, 13.2f, 10.6f, 20.2f, 2.4f)
        }
        // Lingkaran kanan bawah (abu-abu menengah)
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            circle(16.7f, 16.7f, 3.6f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            circle(16.7f, 16.7f, 2.1f)
        }
    }.build()

    /** Latar squircle lembut dengan dua bintang 4-sudut membulat bertingkat. */
    private fun buildAssistant(): ImageVector = iconBuilder("XenonNav.Assistant").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            roundedRect(3.4f, 3.4f, 20.6f, 20.6f, 6.2f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            moveTo(10.7f, 6.2f)
            quadTo(10.7f, 11.4f, 15.9f, 11.4f)
            quadTo(10.7f, 11.4f, 10.7f, 16.6f)
            quadTo(10.7f, 11.4f, 5.5f, 11.4f)
            quadTo(10.7f, 11.4f, 10.7f, 6.2f)
            close()
        }
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            moveTo(16.5f, 13.2f)
            quadTo(16.5f, 15.9f, 19.2f, 15.9f)
            quadTo(16.5f, 15.9f, 16.5f, 18.6f)
            quadTo(16.5f, 15.9f, 13.8f, 15.9f)
            quadTo(16.5f, 15.9f, 16.5f, 13.2f)
            close()
        }
    }.build()

    /** Awan membulat monokrom dengan panah sinkronisasi/cadangan EvenOdd. */
    private fun buildDataBackup(): ImageVector = iconBuilder("XenonNav.DataBackup").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            roundedRect(4.5f, 13f, 19.5f, 19.8f, 3.4f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY, pathFillType = PathFillType.EvenOdd) {
            moveTo(7.3f, 18.8f)
            horizontalLineTo(17.1f)
            curveTo(19.6f, 18.8f, 21.2f, 17f, 21.2f, 14.8f)
            curveTo(21.2f, 12.7f, 19.7f, 11.1f, 17.8f, 10.8f)
            curveTo(17.3f, 7.6f, 14.7f, 5.4f, 11.6f, 5.4f)
            curveTo(8.3f, 5.4f, 5.7f, 7.9f, 5.5f, 11.1f)
            curveTo(3.9f, 11.7f, 2.8f, 13.2f, 2.8f, 15f)
            curveTo(2.8f, 17.2f, 4.8f, 18.8f, 7.3f, 18.8f)
            close()
            // Panah atas membulat di tengah awan
            moveTo(12f, 9.6f)
            lineTo(15.2f, 12.8f)
            horizontalLineTo(13.15f)
            verticalLineTo(16.1f)
            quadTo(13.15f, 16.8f, 12.45f, 16.8f)
            horizontalLineTo(11.55f)
            quadTo(10.85f, 16.8f, 10.85f, 16.1f)
            verticalLineTo(12.8f)
            horizontalLineTo(8.8f)
            close()
        }
    }.build()

    /** Dua jalur slider kapsul abu-abu lembut dengan dua knob lingkaran solid (ala One UI). */
    private fun buildSettings(): ImageVector = iconBuilder("XenonNav.Settings").apply {
        // Jalur atas
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            roundedRect(3.4f, 6.6f, 20.6f, 9.8f, 1.6f)
        }
        // Jalur bawah
        path(fill = Ink, fillAlpha = ALPHA_MID) {
            roundedRect(3.4f, 14.2f, 20.6f, 17.4f, 1.6f)
        }
        // Knob atas (kanan)
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            circle(15.8f, 8.2f, 3.2f)
        }
        // Knob bawah (kiri)
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY) {
            circle(8.2f, 15.8f, 3.2f)
        }
    }.build()

    /** Lingkaran informasi solid lembut dengan potongan huruf "i" membulat EvenOdd. */
    private fun buildAbout(): ImageVector = iconBuilder("XenonNav.About").apply {
        path(fill = Ink, fillAlpha = ALPHA_SOFT) {
            circle(12f, 12f, 10f)
        }
        path(fill = Ink, fillAlpha = ALPHA_PRIMARY, pathFillType = PathFillType.EvenOdd) {
            circle(12f, 12f, 8.6f)
            circle(12f, 8.3f, 1.15f)
            roundedRect(10.85f, 10.9f, 13.15f, 16.8f, 1.15f)
        }
    }.build()
}
