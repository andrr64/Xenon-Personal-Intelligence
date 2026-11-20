package com.andreas.xenon.data.backup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Berkas lama tidak memuat impian dan batas pengeluaran. Tabel itu tidak boleh dikosongkan saat dipulihkan,
 * sedangkan tabel lain selalu ikut.
 */
class BackupCarriesTest {
    private val withoutNewTables = BackupData(wallets = emptyList(), categories = emptyList(), transactions = emptyList())
    private val withNewTables = withoutNewTables.copy(goals = emptyList(), spendLimits = emptyList())

    @Test
    fun berkasLamaTidakMemuatImpianDanBatas() {
        assertFalse(withoutNewTables.carries(BackupTable.GOALS))
        assertFalse(withoutNewTables.carries(BackupTable.SPEND_LIMITS))
    }

    @Test
    fun berkasBaruMemuatImpianDanBatas() {
        assertTrue(withNewTables.carries(BackupTable.GOALS))
        assertTrue(withNewTables.carries(BackupTable.SPEND_LIMITS))
    }

    @Test
    fun tabelLainSelaluIkut() {
        assertTrue(withoutNewTables.carries(BackupTable.WALLETS))
        assertTrue(withoutNewTables.carries(BackupTable.TRANSACTIONS))
        assertTrue(withoutNewTables.carries(BackupTable.TRANSACTION_CATEGORIES))
    }
}
