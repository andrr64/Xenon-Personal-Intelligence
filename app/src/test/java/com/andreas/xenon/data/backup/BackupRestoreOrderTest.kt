package com.andreas.xenon.data.backup

import com.andreas.xenon.data.backup.BackupTable.CATEGORIES
import com.andreas.xenon.data.backup.BackupTable.DEBTS
import com.andreas.xenon.data.backup.BackupTable.DEBT_PAYMENTS
import com.andreas.xenon.data.backup.BackupTable.DEBT_PAYMENT_BATCHES
import com.andreas.xenon.data.backup.BackupTable.DEBT_PLANS
import com.andreas.xenon.data.backup.BackupTable.EXPENSE_PLANS
import com.andreas.xenon.data.backup.BackupTable.INCOME_PLANS
import com.andreas.xenon.data.backup.BackupTable.GOALS
import com.andreas.xenon.data.backup.BackupTable.MONTH_REDUCTIONS
import com.andreas.xenon.data.backup.BackupTable.RECURRING_POSTINGS
import com.andreas.xenon.data.backup.BackupTable.SPEND_LIMITS
import com.andreas.xenon.data.backup.BackupTable.RECURRING_RULES
import com.andreas.xenon.data.backup.BackupTable.TRANSACTIONS
import com.andreas.xenon.data.backup.BackupTable.TRANSACTION_ATTACHMENTS
import com.andreas.xenon.data.backup.BackupTable.TRANSACTION_CATEGORIES
import com.andreas.xenon.data.backup.BackupTable.WALLETS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestoreOrderTest {
    /** Kolom FK anak → induk di Entities.kt. Semuanya memakai RESTRICT, kecuali kejadian berulang yang CASCADE. */
    private val parentsOf = mapOf(
        TRANSACTIONS to setOf(WALLETS, CATEGORIES), // walletId, toWalletId, categoryId
        TRANSACTION_ATTACHMENTS to setOf(TRANSACTIONS), // transactionId
        TRANSACTION_CATEGORIES to setOf(TRANSACTIONS, CATEGORIES), // transactionId, categoryId
        DEBTS to setOf(DEBT_PLANS, TRANSACTIONS), // planId, paymentTransactionId (kolom lama, selalu null)
        DEBT_PAYMENTS to setOf(DEBTS, DEBT_PAYMENT_BATCHES, TRANSACTIONS), // debtId, batchId, transactionId
        RECURRING_POSTINGS to setOf(RECURRING_RULES), // ruleId
        SPEND_LIMITS to setOf(CATEGORIES), // categoryId
    )

    @Test
    fun `urutan isi ulang sesuai dokumen`() {
        assertEquals(
            listOf(
                WALLETS, CATEGORIES, SPEND_LIMITS, TRANSACTIONS, TRANSACTION_ATTACHMENTS, TRANSACTION_CATEGORIES,
                INCOME_PLANS, EXPENSE_PLANS, DEBT_PLANS, DEBTS, DEBT_PAYMENT_BATCHES, DEBT_PAYMENTS, GOALS,
                RECURRING_RULES, RECURRING_POSTINGS, MONTH_REDUCTIONS,
            ),
            RESTORE_INSERT_ORDER,
        )
    }

    @Test
    fun `setiap tabel muncul tepat sekali di urutan isi ulang`() {
        assertEquals(BackupTable.entries.size, RESTORE_INSERT_ORDER.size)
        assertEquals(BackupTable.entries.toSet(), RESTORE_INSERT_ORDER.toSet())
    }

    @Test
    fun `induk selalu diisi sebelum anak`() {
        parentsOf.forEach { (child, parents) ->
            parents.forEach { parent ->
                assertTrue("$parent harus diisi sebelum $child", RESTORE_INSERT_ORDER.indexOf(parent) < RESTORE_INSERT_ORDER.indexOf(child))
            }
        }
    }

    @Test
    fun `penghapusan dibalik dan anak selalu dihapus sebelum induk`() {
        assertEquals(RESTORE_INSERT_ORDER.reversed(), RESTORE_DELETE_ORDER)
        parentsOf.forEach { (child, parents) ->
            parents.forEach { parent ->
                assertTrue("$child harus dihapus sebelum $parent", RESTORE_DELETE_ORDER.indexOf(child) < RESTORE_DELETE_ORDER.indexOf(parent))
            }
        }
    }
}
