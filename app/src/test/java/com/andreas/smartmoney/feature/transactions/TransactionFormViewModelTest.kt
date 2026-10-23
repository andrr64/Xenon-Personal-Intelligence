package com.andreas.smartmoney.feature.transactions

import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.domain.assistant.FakeCategories
import com.andreas.smartmoney.domain.assistant.FakeTransactions
import com.andreas.smartmoney.domain.assistant.FakeWallets
import com.andreas.smartmoney.domain.assistant.testNow
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.model.Currency
import com.andreas.smartmoney.domain.model.ExchangeRate
import com.andreas.smartmoney.domain.model.RateSource
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.repository.ExchangeRateRepository
import java.math.BigDecimal
import java.time.LocalDate
import com.andreas.smartmoney.domain.speech.SpeechError
import com.andreas.smartmoney.domain.speech.SpeechToText
import com.andreas.smartmoney.domain.usecase.TransactionRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionFormViewModelTest {
    private val clock = object : AppClock {
        override fun nowMillis(): Long = testNow
    }

    private class FakeSpeech(private val available: Boolean = true) : SpeechToText {
        var listener: SpeechToText.Listener? = null

        override fun isAvailable(): Boolean = available
        override fun start(listener: SpeechToText.Listener) {
            this.listener = listener
        }
        override fun stop() = Unit
        override fun cancel() = Unit
        override fun release() = Unit
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vm(
        transactions: FakeTransactions = FakeTransactions(),
        speech: SpeechToText = FakeSpeech(),
    ) = TransactionFormViewModel(
        transactions = transactions,
        wallets = FakeWallets(),
        categories = FakeCategories(),
        fx = FakeFx(),
        clock = clock,
        speech = speech,
        txId = null,
        initialWalletId = null,
        initialType = TxType.EXPENSE,
    )

    /** Kurs tetap 16.250 rupiah per dolar, supaya tes tidak bergantung pada jaringan. */
    private class FakeFx : ExchangeRateRepository {
        override suspend fun rateOn(currency: Currency, date: LocalDate): ExchangeRate =
            ExchangeRate(currency, date, BigDecimal("16250"), date, RateSource.AUTO)
    }

    private fun file(name: String, size: Int) = AttachmentFile(name, "application/octet-stream", ByteArray(size))

    private fun localTime(millis: Long) = Instant.ofEpochMilli(millis).atZone(Periods.zone()).toLocalDateTime()

    @Test
    fun waktuBawakanAdalahSekarangDanShortcutMemindahkanJam() {
        val vm = vm()
        assertEquals(testNow, vm.ui.value.occurredAt)

        vm.onTimeOfDay(TransactionRules.MORNING.first, TransactionRules.MORNING.second)
        assertEquals(9, localTime(vm.ui.value.occurredAt).hour)
        assertEquals(0, localTime(vm.ui.value.occurredAt).minute)

        vm.onTimeOfDay(TransactionRules.EVENING.first, TransactionRules.EVENING.second)
        assertEquals(LocalDateTime.parse("2026-10-15T19:00"), localTime(vm.ui.value.occurredAt).withSecond(0).withNano(0))
    }

    @Test
    fun lampiranBaruIkutDisimpanDanYangDibuangTidakIkutTersimpan() {
        val transactions = FakeTransactions()
        val vm = vm(transactions)
        vm.onAmount("50000")
        vm.onCategory(10L)

        vm.onAttachmentsPicked(listOf(file("struk.pdf", 10), file("foto.jpg", 20)), unreadable = 0)
        assertEquals(2, vm.ui.value.pendingAttachments.size)
        vm.removePendingAttachment(0)
        vm.save()

        val saved = transactions.saved.single()
        assertEquals(listOf("foto.jpg"), saved.newAttachments.map { it.fileName })
    }

    @Test
    fun berkasTerlaluBesarDitolakDanTidakMasukDaftar() {
        val vm = vm()
        vm.onAttachmentsPicked(listOf(file("besar.zip", TransactionRules.MAX_ATTACHMENT_BYTES.toInt() + 1)), unreadable = 0)

        assertTrue(vm.ui.value.pendingAttachments.isEmpty())
        assertNotNull(vm.ui.value.error)
    }

    @Test
    fun hasilSuaraAkhirDitambahkanKeCatatanSatuPerSatu() {
        val speech = FakeSpeech()
        val vm = vm(speech = speech)
        vm.startSpeech()
        val listener = speech.listener!!

        listener.onListening()
        assertTrue(vm.ui.value.listening)
        listener.onPartial("makan")
        assertEquals("makan", vm.ui.value.partialSpeech)

        listener.onFinal("makan siang")
        listener.onFinal("bareng teman")
        assertEquals("makan siang bareng teman", vm.ui.value.note)
        assertFalse(vm.ui.value.listening)
        assertEquals("", vm.ui.value.partialSpeech)
    }

    @Test
    fun suaraTidakTersediaDisembunyikanDanIzinMikrofonDitolakTercatat() {
        val vm = vm(speech = FakeSpeech(available = false))
        assertFalse(vm.ui.value.speechAvailable)

        vm.onMicDenied()
        assertTrue(vm.ui.value.micDenied)
    }

    @Test
    fun galatPengenalSuaraDisimpanDiUi() {
        val speech = FakeSpeech()
        val vm = vm(speech = speech)
        vm.startSpeech()

        speech.listener!!.onError(SpeechError.NO_SPEECH)
        assertEquals(SpeechError.NO_SPEECH, vm.ui.value.speechError)
        assertEquals("", vm.ui.value.note)
    }
}
