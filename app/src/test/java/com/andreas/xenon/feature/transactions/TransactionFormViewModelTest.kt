package com.andreas.xenon.feature.transactions

import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.domain.assistant.FakeCategories
import com.andreas.xenon.domain.assistant.FakeTransactions
import com.andreas.xenon.domain.assistant.FakeWallets
import com.andreas.xenon.domain.assistant.testNow
import com.andreas.xenon.domain.model.AttachmentFile
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.ExchangeRate
import com.andreas.xenon.domain.model.RateSource
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.repository.ExchangeRateRepository
import java.math.BigDecimal
import java.time.LocalDate
import com.andreas.xenon.domain.speech.SpeechError
import com.andreas.xenon.domain.speech.SpeechToText
import com.andreas.xenon.domain.usecase.TransactionRules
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

    @Test
    fun modeDeltaPengeluaranMenghitungSelisihDanMenolakBilaSaldoAkhirLebihBesar() {
        val vm = vm()
        vm.onAmountMode(AmountEntryMode.DELTA)
        assertEquals(AmountEntryMode.DELTA, vm.ui.value.amountMode)

        // Valid: saldo sekarang 100.000, saldo akhir 90.000 -> pengeluaran 10.000
        vm.onTargetBalance("90000")
        assertEquals("10000", vm.ui.value.amountDigits)
        assertEquals(null, vm.ui.value.deltaError)

        // Invalid: saldo akhir 100.000 (sama dengan saldo sekarang) -> ditolak
        vm.onTargetBalance("100000")
        assertEquals("", vm.ui.value.amountDigits)
        assertNotNull(vm.ui.value.deltaError)

        // Invalid: saldo akhir 150.000 (lebih besar dari saldo sekarang) -> ditolak
        vm.onTargetBalance("150000")
        assertEquals("", vm.ui.value.amountDigits)
        assertNotNull(vm.ui.value.deltaError)
    }

    @Test
    fun modeDeltaPemasukanMenghitungSelisihDanMenolakBilaSaldoAkhirLebihKecil() {
        val vm = vm()
        vm.onType(TxType.INCOME)
        vm.onAmountMode(AmountEntryMode.DELTA)

        // Valid: saldo sekarang 100.000, saldo akhir 150.000 -> pemasukan 50.000
        vm.onTargetBalance("150000")
        assertEquals("50000", vm.ui.value.amountDigits)
        assertEquals(null, vm.ui.value.deltaError)

        // Invalid: saldo akhir 100.000 (sama dengan saldo sekarang) -> ditolak
        vm.onTargetBalance("100000")
        assertEquals("", vm.ui.value.amountDigits)
        assertNotNull(vm.ui.value.deltaError)

        // Invalid: saldo akhir 80.000 (lebih kecil dari saldo sekarang) -> ditolak
        vm.onTargetBalance("80000")
        assertEquals("", vm.ui.value.amountDigits)
        assertNotNull(vm.ui.value.deltaError)
    }

    @Test
    fun gantiDompetPadaModeDeltaMenghitungUlangSelisih() {
        val vm = vm()
        vm.onAmountMode(AmountEntryMode.DELTA)
        vm.onTargetBalance("80000")
        assertEquals("20000", vm.ui.value.amountDigits)

        // Ganti ke wallet 2L (bca: 900_000)
        vm.onWallet(2L)
        // 900_000 - 80_000 = 820_000
        assertEquals("820000", vm.ui.value.amountDigits)
    }

    @Test
    fun simpanDitolakBilaModeDeltaKosongAtauGalat() {
        val vm = vm()
        vm.onAmountMode(AmountEntryMode.DELTA)
        // Kosong
        vm.save()
        assertNotNull(vm.ui.value.error)
        assertFalse(vm.ui.value.done)

        // Galat validasi
        vm.onTargetBalance("200000")
        vm.save()
        assertNotNull(vm.ui.value.error)
        assertFalse(vm.ui.value.done)
    }

    @Test
    fun multiCategoryToggleDanAutoBagiRata() {
        val vm = vm()
        vm.onAmount("100000")
        vm.onCategoryToggle(10L)
        assertEquals(listOf(10L), vm.ui.value.selectedCategoryIds)
        assertEquals("100000", vm.ui.value.categoryAllocations[10L])
        assertTrue(vm.ui.value.isSplitBalanced)

        // Tambah kategori kedua -> otomatis terbagi 50.000 & 50.000
        vm.onCategoryToggle(11L)
        assertEquals(listOf(10L, 11L), vm.ui.value.selectedCategoryIds)
        assertEquals("50000", vm.ui.value.categoryAllocations[10L])
        assertEquals("50000", vm.ui.value.categoryAllocations[11L])
        assertTrue(vm.ui.value.isSplitBalanced)
        assertEquals(0L, vm.ui.value.splitDifferenceMinor)
    }

    @Test
    fun splitEvenlyMembagiNominalRataDenganSisa() {
        val vm = vm()
        vm.onAmount("100000")
        vm.onCategoryToggle(10L)
        vm.onCategoryToggle(11L)
        vm.onCategoryToggle(13L)
        vm.splitEvenly()

        val sum = vm.ui.value.selectedCategoryIds.sumOf {
            vm.ui.value.categoryAllocations[it]?.toLong() ?: 0L
        }
        assertEquals(100_000L, sum)
        assertTrue(vm.ui.value.isSplitBalanced)
    }

    @Test
    fun manualAllocationChangeDanValidasiKeseimbangan() {
        val transactions = FakeTransactions()
        val vm = vm(transactions = transactions)
        vm.onAmount("100000")
        vm.onCategoryToggle(10L)
        vm.onCategoryToggle(11L)

        // Ubah manual: 70k dan 20k -> selisih 10k
        vm.onSplitAllocationChange(10L, "70000")
        vm.onSplitAllocationChange(11L, "20000")
        assertFalse(vm.ui.value.isSplitBalanced)
        assertEquals(10_000L, vm.ui.value.splitDifferenceMinor)

        // Simpan ditolak bila tidak seimbang
        vm.save()
        assertNotNull(vm.ui.value.error)
        assertFalse(vm.ui.value.done)

        // Buat pas: 70k dan 30k -> pas
        vm.onSplitAllocationChange(11L, "30000")
        assertTrue(vm.ui.value.isSplitBalanced)
        assertEquals(0L, vm.ui.value.splitDifferenceMinor)

        vm.save()
        assertTrue(vm.ui.value.done)
        val saved = transactions.saved.single()
        assertEquals(2, saved.splits.size)
        assertEquals(70_000L, saved.splits[0].amount.minor)
        assertEquals(30_000L, saved.splits[1].amount.minor)
    }

    @Test
    fun tambahKategoriLangsungOtomatisTerpilih() {
        val vm = vm()
        vm.onAmount("50000")
        var done = false
        vm.createCategory("Camilan", com.andreas.xenon.domain.model.CategoryKind.EXPENSE, "food", "#ff0000") {
            done = true
        }
        assertTrue(done)
        assertTrue(vm.ui.value.selectedCategoryIds.isNotEmpty())
        assertEquals("50000", vm.ui.value.categoryAllocations[vm.ui.value.selectedCategoryIds.first()])
    }
}
