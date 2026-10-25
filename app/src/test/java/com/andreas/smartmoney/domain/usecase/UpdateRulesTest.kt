package com.andreas.smartmoney.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesTest {
    @Test
    fun `versi lebih baru dikenali dan versi sama atau lebih lama tidak`() {
        assertTrue(UpdateRules.isNewer("1.4.0", "1.3.1"))
        assertFalse(UpdateRules.isNewer("1.3.1", "1.3.1"))
        assertFalse(UpdateRules.isNewer("1.3.0", "1.3.1"))
    }

    @Test
    fun `perbandingan memakai angka sehingga 1 10 0 lebih baru dari 1 9 0`() {
        assertTrue(UpdateRules.isNewer("1.10.0", "1.9.0"))
        assertTrue(UpdateRules.isNewer("2.0", "1.9.9"))
    }

    @Test
    fun `awalan v pada tag diabaikan`() {
        assertEquals("1.4.0", UpdateRules.versionOf("v1.4.0"))
        assertTrue(UpdateRules.isNewer("v1.4.0", "1.3.1"))
    }

    @Test
    fun `versi yang tidak bisa dibaca tidak dianggap lebih baru`() {
        assertFalse(UpdateRules.isNewer("1.4.0-beta", "1.3.1"))
        assertFalse(UpdateRules.isNewer("", "1.3.1"))
        assertFalse(UpdateRules.isNewer("1.4.0", "tidak-valid"))
    }
}
