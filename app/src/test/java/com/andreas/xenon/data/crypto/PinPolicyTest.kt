package com.andreas.xenon.data.crypto

import com.andreas.xenon.core.result.MsgKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinPolicyTest {

    @Test
    fun pinKosongDitolak() {
        val msg = PinPolicy.validate(charArrayOf())
        assertEquals(MsgKey.PIN_EMPTY, msg?.key)
    }

    @Test
    fun pinAngkaKurangDari6DigitDitolak() {
        val msg = PinPolicy.validate("12345".toCharArray())
        assertEquals(MsgKey.PIN_LENGTH, msg?.key)
    }

    @Test
    fun pinAngkaLebihDari12DigitDitolak() {
        val msg = PinPolicy.validate("1234567890123".toCharArray())
        assertEquals(MsgKey.PIN_LENGTH, msg?.key)
    }

    @Test
    fun pinAngkaBerulangDitolak() {
        // Hanya 1 atau 2 digit berbeda
        val msg1 = PinPolicy.validate("999999".toCharArray())
        // "999999" ada di commonPins atau PIN_REPEATED
        assertEquals(MsgKey.PIN_REPEATED, msg1?.key)

        val msg2 = PinPolicy.validate("121212".toCharArray())
        assertEquals(MsgKey.PIN_REPEATED, msg2?.key)
    }

    @Test
    fun pinAngkaBerurutanDitolak() {
        val msgAsc = PinPolicy.validate("234567".toCharArray())
        assertEquals(MsgKey.PIN_SEQUENCE, msgAsc?.key)

        val msgDesc = PinPolicy.validate("765432".toCharArray())
        assertEquals(MsgKey.PIN_SEQUENCE, msgDesc?.key)
    }

    @Test
    fun pinUmumDitolak() {
        val msgCommon = PinPolicy.validate("102030".toCharArray())
        assertEquals(MsgKey.PIN_COMMON, msgCommon?.key)

        val msgPassword = PinPolicy.validate("password".toCharArray())
        assertEquals(MsgKey.PIN_COMMON, msgPassword?.key)
    }

    @Test
    fun kataSandiTerlaluPendekDitolak() {
        val msg = PinPolicy.validate("abc12".toCharArray())
        assertEquals(MsgKey.PIN_PASSWORD_TOO_SHORT, msg?.key)
    }

    @Test
    fun pinDanKataSandiValidDiterima() {
        assertNull(PinPolicy.validate("492751".toCharArray()))
        assertNull(PinPolicy.validate("rahasia-super-kuat".toCharArray()))
    }
}
