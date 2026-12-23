package com.andreas.xenon.domain.usecase.debt

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.domain.model.ClassicDebtDraft
import com.andreas.xenon.domain.model.CustomInstallmentEntry
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.InstallmentCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DebtJsonImportTest {
    private fun ok(raw: String): List<DebtJsonImport.Item> {
        val result = DebtJsonImport.parse(raw)
        assertTrue("harus sah, dapat: $result", result is DebtJsonImport.ParseResult.Ok)
        return (result as DebtJsonImport.ParseResult.Ok).items
    }

    private fun invalid(raw: String): List<DebtJsonImport.Problem> {
        val result = DebtJsonImport.parse(raw)
        assertTrue("harus ditolak, dapat: $result", result is DebtJsonImport.ParseResult.Invalid)
        return (result as DebtJsonImport.ParseResult.Invalid).problems
    }

    @Test
    fun sekali_dengan_kolom_wajib_memakai_nilai_bawaan() {
        val items = ok("""[{"judul":"Pinjaman ke Budi","kreditur":"Budi","jumlah":500000,"jatuh_tempo":"2026-11-20"}]""")
        assertEquals(
            listOf(
                DebtJsonImport.Item.Classic(
                    ClassicDebtDraft(
                        title = "Pinjaman ke Budi",
                        description = "",
                        creditor = "Budi",
                        urgency = DebtUrgency.PRIMER,
                        amount = Money(500_000),
                        dueDate = LocalDate.of(2026, 11, 20),
                        alreadyPaid = false,
                    ),
                ),
            ),
            items,
        )
    }

    @Test
    fun objek_hutang_dan_pagar_markdown_diterima() {
        val raw = "```json\n" +
            """{"hutang":[{"jenis":"sekali","judul":"A","kreditur":"B","jumlah":"1000","jatuh_tempo":"2026-01-01","sudah_lunas":true}]}""" +
            "\n```"
        val item = ok(raw).single() as DebtJsonImport.Item.Classic
        assertEquals(Money(1_000), item.draft.amount)
        assertTrue(item.draft.alreadyPaid)
    }

    @Test
    fun cicilan_dengan_persen_menjadi_basis_poin() {
        val raw = """{"hutang":[{"jenis":"cicilan","judul":"Kredit motor","kreditur":"Adira","kategori":"kredit",""" +
            """"pokok":10000000,"bunga_persen_per_bulan":2.5,"tenor":12,"cicilan_pertama":"2026-11-05","jumlah_lunas":2}]}"""
        val plan = ok(raw).single() as DebtJsonImport.Item.Plan
        assertEquals(250, plan.draft.interestBps)
        assertEquals(12, plan.draft.tenor)
        assertEquals(2, plan.draft.paidCount)
        assertEquals(InstallmentCategory.KREDIT, plan.draft.category)
        assertEquals(LocalDate.of(2026, 11, 5), plan.draft.firstDueDate)
    }

    @Test
    fun cicilan_per_bulan_dihitung_menjadi_bunga() {
        // Total bayar 12 x 120.000 = 1.440.000, bunga 200.000 atas pokok 1.000.000 selama 10 bulan: 2% per bulan.
        val raw = """[{"jenis":"cicilan","judul":"Paket","kreditur":"Toko","pokok":1000000,"tenor":10,""" +
            """"cicilan_per_bulan":120000,"cicilan_pertama":"2026-01-10"}]"""
        val plan = ok(raw).single() as DebtJsonImport.Item.Plan
        assertEquals(200, plan.draft.interestBps)
    }

    @Test
    fun bunga_persen_dan_cicilan_per_bulan_tidak_boleh_bersamaan() {
        val raw = """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":1000000,"tenor":10,"bunga_persen_per_bulan":2,""" +
            """"cicilan_per_bulan":120000,"cicilan_pertama":"2026-01-10"}]"""
        val problem = invalid(raw).single()
        assertEquals(1, problem.index)
        assertEquals(MsgKey.DEBT_INTEREST_INVALID, problem.msg.key)
    }

    @Test
    fun jumlah_dengan_titik_ditolak_karena_bisa_salah_baca() {
        val problem = invalid("""[{"judul":"A","kreditur":"B","jumlah":"500.000","jatuh_tempo":"2026-11-20"}]""").single()
        assertEquals(1, problem.index)
        assertEquals(MsgKey.DEBT_JSON_FIELD_INVALID, problem.msg.key)
        assertEquals(listOf<Any>("jumlah"), problem.msg.args)
    }

    @Test
    fun kolom_wajib_yang_hilang_dilaporkan_dengan_namanya() {
        val problem = invalid("""[{"judul":"A","kreditur":"B","jatuh_tempo":"2026-11-20"}]""").single()
        assertEquals(MsgKey.DEBT_JSON_FIELD_MISSING, problem.msg.key)
        assertEquals(listOf<Any>("jumlah"), problem.msg.args)
    }

    @Test
    fun aturan_hutang_dipakai_ulang_untuk_judul_kosong() {
        val problem = invalid("""[{"judul":"  ","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""").single()
        assertEquals(MsgKey.DEBT_TITLE_INVALID, problem.msg.key)
    }

    @Test
    fun satu_hutang_tidak_sah_membuat_seluruh_impor_ditolak() {
        val raw = """[{"judul":"A","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20"},""" +
            """{"judul":"C","kreditur":"D","jumlah":1000,"jatuh_tempo":"20-11-2026"}]"""
        val problems = invalid(raw)
        assertEquals(1, problems.size)
        assertEquals(2, problems.single().index)
        assertEquals(listOf<Any>("jatuh_tempo"), problems.single().msg.args)
    }

    @Test
    fun galat_struktur_JSON_tidak_punya_nomor_hutang() {
        assertEquals(MsgKey.DEBT_JSON_EMPTY, invalid("   ").single().msg.key)
        assertEquals(MsgKey.DEBT_JSON_INVALID, invalid("bukan json").single().msg.key)
        assertEquals(MsgKey.DEBT_JSON_NO_ITEMS, invalid("[]").single().msg.key)
        assertEquals(MsgKey.DEBT_JSON_NO_ITEMS, invalid("""{"lain":[]}""").single().msg.key)
        assertEquals(null, invalid("""{"lain":[]}""").single().index)
    }

    @Test
    fun urgensi_di_luar_daftar_ditolak() {
        val problem = invalid("""[{"judul":"A","kreditur":"B","urgensi":"X","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""").single()
        assertEquals(MsgKey.DEBT_JSON_FIELD_INVALID, problem.msg.key)
        assertEquals(listOf<Any>("urgensi"), problem.msg.args)
    }

    @Test
    fun jenis_kategori_dan_urgensi_tidak_peka_huruf_besar_kecil() {
        val plan = ok(
            """[{"jenis":"CICILAN","judul":"A","kreditur":"B","kategori":"pinjol","urgensi":"tersier",""" +
                """"pokok":600000,"cicilan_per_bulan":100000,"tenor":6,"cicilan_pertama":"2026-01-05"}]""",
        ).single() as DebtJsonImport.Item.Plan
        assertEquals(InstallmentCategory.PINJOL, plan.draft.category)
        assertEquals(DebtUrgency.TERSIER, plan.draft.urgency)
        assertEquals(0, plan.draft.interestBps)
    }

    @Test
    fun urgensi_dan_kategori_null_memakai_nilai_bawaan() {
        val classic = ok("""[{"judul":"A","kreditur":"B","urgensi":null,"jumlah":1000,"jatuh_tempo":"2026-11-20"}]""")
            .single() as DebtJsonImport.Item.Classic
        val plan = ok(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","kategori":null,"pokok":600000,"tenor":6,""" +
                """"cicilan_pertama":"2026-01-05"}]""",
        ).single() as DebtJsonImport.Item.Plan
        assertEquals(DebtUrgency.PRIMER, classic.draft.urgency)
        assertEquals(InstallmentCategory.KREDIT, plan.draft.category)
    }

    @Test
    fun jenis_dan_kategori_yang_tidak_dikenal_ditolak() {
        val jenis = invalid("""[{"jenis":"lain","judul":"A","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""").single()
        val kategori = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","kategori":"XYZ","pokok":600000,"tenor":6,""" +
                """"cicilan_pertama":"2026-01-05"}]""",
        ).single()
        assertEquals(listOf<Any>("jenis"), jenis.msg.args)
        assertEquals(listOf<Any>("kategori"), kategori.msg.args)
    }

    @Test
    fun cicilan_per_bulan_lebih_kecil_dari_pokok_ditolak_karena_bunga_negatif() {
        val problem = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":600000,"tenor":6,""" +
                """"cicilan_per_bulan":50000,"cicilan_pertama":"2026-01-05"}]""",
        ).single()
        assertEquals(MsgKey.DEBT_INSTALLMENT_INVALID, problem.msg.key)
    }

    @Test
    fun cicilan_per_bulan_dengan_tenor_di_luar_batas_menunjuk_tenor() {
        val problem = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":600000,"tenor":0,""" +
                """"cicilan_per_bulan":100000,"cicilan_pertama":"2026-01-05"}]""",
        ).single()
        assertEquals(MsgKey.DEBT_TENOR_INVALID, problem.msg.key)
    }

    @Test
    fun cicilan_per_bulan_memakai_pemisah_titik_ditolak() {
        val problem = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":600000,"tenor":6,""" +
                """"cicilan_per_bulan":"100.000","cicilan_pertama":"2026-01-05"}]""",
        ).single()
        assertEquals(listOf<Any>("cicilan_per_bulan"), problem.msg.args)
    }

    @Test
    fun cicilan_tanpa_bunga_menghasilkan_nol_persen() {
        val plan = ok(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":600000,"tenor":6,""" +
                """"cicilan_per_bulan":100000,"cicilan_pertama":"2026-01-05"}]""",
        ).single() as DebtJsonImport.Item.Plan
        assertEquals(0, plan.draft.interestBps)
    }

    @Test
    fun tenor_nol_dan_pokok_lebih_kecil_dari_tenor_ditolak() {
        val tenorNol = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":600000,"tenor":0,"cicilan_pertama":"2026-01-05"}]""",
        ).single()
        val pokokKecil = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":5,"tenor":6,"cicilan_pertama":"2026-01-05"}]""",
        ).single()
        assertEquals(MsgKey.DEBT_TENOR_INVALID, tenorNol.msg.key)
        assertEquals(MsgKey.DEBT_TENOR_INVALID, pokokKecil.msg.key)
    }

    @Test
    fun tenor_yang_bukan_angka_dilaporkan_dengan_nama_kolom() {
        val problem = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":600000,"tenor":"dua belas",""" +
                """"cicilan_pertama":"2026-01-05"}]""",
        ).single()
        assertEquals(MsgKey.DEBT_JSON_FIELD_INVALID, problem.msg.key)
        assertEquals(listOf<Any>("tenor"), problem.msg.args)
    }

    @Test
    fun bunga_di_luar_0_sampai_100_atau_bukan_angka_ditolak() {
        val tinggi = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":600000,"tenor":6,""" +
                """"bunga_persen_per_bulan":150,"cicilan_pertama":"2026-01-05"}]""",
        ).single()
        val bukanAngka = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":600000,"tenor":6,""" +
                """"bunga_persen_per_bulan":"banyak","cicilan_pertama":"2026-01-05"}]""",
        ).single()
        assertEquals(MsgKey.DEBT_INTEREST_INVALID, tinggi.msg.key)
        assertEquals(MsgKey.DEBT_INTEREST_INVALID, bukanAngka.msg.key)
    }

    @Test
    fun bunga_dengan_koma_diterima_dan_bunga_null_dianggap_nol() {
        val koma = ok(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":600000,"tenor":6,""" +
                """"bunga_persen_per_bulan":"2,5","cicilan_pertama":"2026-01-05"}]""",
        ).single() as DebtJsonImport.Item.Plan
        val kosong = ok(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":600000,"tenor":6,""" +
                """"bunga_persen_per_bulan":null,"cicilan_pertama":"2026-01-05"}]""",
        ).single() as DebtJsonImport.Item.Plan
        assertEquals(250, koma.draft.interestBps)
        assertEquals(0, kosong.draft.interestBps)
    }

    @Test
    fun jumlah_lunas_melebihi_tenor_ditolak() {
        val problem = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":600000,"tenor":6,"jumlah_lunas":7,""" +
                """"cicilan_pertama":"2026-01-05"}]""",
        ).single()
        assertEquals(MsgKey.DEBT_PAID_COUNT_INVALID, problem.msg.key)
    }

    @Test
    fun sudah_lunas_bukan_boolean_dan_tanggal_salah_ditolak() {
        val flag = invalid("""[{"judul":"A","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20","sudah_lunas":"ya"}]""").single()
        val tanggal = invalid("""[{"judul":"A","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-13-01"}]""").single()
        assertEquals(listOf<Any>("sudah_lunas"), flag.msg.args)
        assertEquals(listOf<Any>("jatuh_tempo"), tanggal.msg.args)
    }

    @Test
    fun jumlah_negatif_dan_desimal_ditolak_per_hutang() {
        val problems = invalid(
            """[{"judul":"A","kreditur":"B","jumlah":"-5","jatuh_tempo":"2026-11-20"},""" +
                """{"judul":"C","kreditur":"D","jumlah":5.5,"jatuh_tempo":"2026-11-20"}]""",
        )
        assertEquals(listOf(1, 2), problems.map { it.index })
        assertTrue(problems.all { it.msg.key == MsgKey.DEBT_JSON_FIELD_INVALID && it.msg.args == listOf<Any>("jumlah") })
    }

    @Test
    fun jumlah_nol_dan_terlalu_besar_ditolak_dengan_aturan_hutang() {
        val nol = invalid("""[{"judul":"A","kreditur":"B","jumlah":0,"jatuh_tempo":"2026-11-20"}]""").single()
        val besar = invalid("""[{"judul":"A","kreditur":"B","jumlah":1000000000001,"jatuh_tempo":"2026-11-20"}]""").single()
        assertEquals(MsgKey.AMOUNT_NOT_POSITIVE, nol.msg.key)
        assertEquals(MsgKey.AMOUNT_TOO_LARGE, besar.msg.key)
    }

    @Test
    fun batas_judul_deskripsi_dan_kreditur_mengikuti_aturan_hutang() {
        val judulPanjang = "x".repeat(61)
        val deskripsiPanjang = "y".repeat(201)
        val judul = invalid("""[{"judul":"$judulPanjang","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""").single()
        val deskripsi = invalid(
            """[{"judul":"A","kreditur":"B","deskripsi":"$deskripsiPanjang","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""",
        ).single()
        val kreditur = invalid("""[{"judul":"A","kreditur":"  ","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""").single()
        assertEquals(MsgKey.DEBT_TITLE_INVALID, judul.msg.key)
        assertEquals(MsgKey.DEBT_DESCRIPTION_TOO_LONG, deskripsi.msg.key)
        assertEquals(MsgKey.DEBT_CREDITOR_INVALID, kreditur.msg.key)
    }

    @Test
    fun judul_dan_kreditur_yang_hilang_dilaporkan_dengan_namanya() {
        val tanpaJudul = invalid("""[{"kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""").single()
        val tanpaKreditur = invalid("""[{"judul":"A","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""").single()
        assertEquals(listOf<Any>("judul"), tanpaJudul.msg.args)
        assertEquals(listOf<Any>("kreditur"), tanpaKreditur.msg.args)
    }

    @Test
    fun pagar_markdown_tanpa_baris_baru_dan_pagar_kosong() {
        val sebaris = ok(
            """```[{"judul":"A","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20"}]```""",
        )
        assertEquals(1, sebaris.size)
        assertEquals(MsgKey.DEBT_JSON_EMPTY, invalid("```\n```").single().msg.key)
    }

    @Test
    fun akar_json_selain_daftar_atau_objek_hutang_ditolak() {
        assertEquals(MsgKey.DEBT_JSON_INVALID, invalid("\"teks\"").single().msg.key)
        assertEquals(MsgKey.DEBT_JSON_INVALID, invalid("123").single().msg.key)
        assertEquals(MsgKey.DEBT_JSON_NO_ITEMS, invalid("""{"hutang":"bukan daftar"}""").single().msg.key)
    }

    @Test
    fun item_yang_bukan_objek_ditandai_dengan_nomornya() {
        val problems = invalid("""[1,{"judul":"A","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""")
        assertEquals(listOf(1), problems.map { it.index })
        assertEquals(MsgKey.DEBT_JSON_ITEM_NOT_OBJECT, problems.single().msg.key)
    }

    @Test
    fun galat_setiap_hutang_dilaporkan_dan_urutan_hutang_sah_terjaga() {
        val problems = invalid(
            """[{"judul":"A","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20"},""" +
                """{"judul":"","kreditur":"D","jumlah":1000,"jatuh_tempo":"2026-11-20"},""" +
                """{"judul":"E","kreditur":"F","jumlah":1000,"jatuh_tempo":"2026-11-20"},""" +
                """{"kreditur":"H","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""",
        )
        assertEquals(listOf(2, 4), problems.map { it.index })
        assertEquals(MsgKey.DEBT_TITLE_INVALID, problems[0].msg.key)
        assertEquals(MsgKey.DEBT_JSON_FIELD_MISSING, problems[1].msg.key)

        val sah = ok(
            """[{"judul":"A","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20"},""" +
                """{"judul":"C","kreditur":"D","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""",
        )
        assertEquals(listOf("A", "C"), sah.map { (it as DebtJsonImport.Item.Classic).draft.title })
    }

    @Test
    fun cicilan_jadwal_variabel_spreadsheet_diterima_dan_diurutkan_kronologis() {
        val raw = """
            Berikut hasil JSON dari spreadsheet kamu:
            ```json
            {
              "hutang": [
                {
                  "jenis": "cicilan",
                  "judul": "Tagihan Akulaku",
                  "provider": "Akulaku",
                  "kategori": "PAYLATER",
                  "urgensi": "PRIMER",
                  "jadwal": [
                    {"jatuh_tempo": "2027-03-01", "jumlah": 820000},
                    {"jatuh_tempo": "2027-01-01", "jumlah": 1061075, "sudah_lunas": true},
                    {"jatuh_tempo": "2027-02-01", "jumlah": 820000}
                  ]
                },
                {
                  "jenis": "cicilan_variabel",
                  "judul": "Tagihan SPayLater",
                  "kreditur": "SPayLater",
                  "kategori": "BNPL",
                  "jadwal": [
                    {"jatuh_tempo": "2027-01-01", "jumlah": 456000},
                    {"jatuh_tempo": "2027-02-01", "jumlah": 188800},
                    {"jatuh_tempo": "2027-03-01", "jumlah": 149000}
                  ]
                }
              ]
            }
            ```
            Semoga membantu!
        """.trimIndent()
        val items = ok(raw)
        assertEquals(2, items.size)
        val akulaku = items[0] as DebtJsonImport.Item.CustomPlan
        assertEquals("Akulaku", akulaku.draft.creditor)
        assertEquals(InstallmentCategory.BNPL, akulaku.draft.category)
        assertEquals(
            listOf(
                CustomInstallmentEntry(Money(1_061_075), LocalDate.of(2027, 1, 1), alreadyPaid = true),
                CustomInstallmentEntry(Money(820_000), LocalDate.of(2027, 2, 1), alreadyPaid = false),
                CustomInstallmentEntry(Money(820_000), LocalDate.of(2027, 3, 1), alreadyPaid = false),
            ),
            akulaku.draft.entries,
        )
        val spay = items[1] as DebtJsonImport.Item.CustomPlan
        assertEquals(listOf(456_000L, 188_800L, 149_000L), spay.draft.entries.map { it.amount.minor })
    }

    @Test
    fun alias_sekali_bayar_provider_dan_kategori_diterima() {
        val raw = """
            [
              {"jenis":"sekali_bayar","judul":"Tagihan CC","provider":"BCA","kategori":"CC","jumlah":500000,"jatuh_tempo":"2027-01-10"},
              {"jenis":"cicilan","judul":"SPinjam","provider":"SPinjam","kategori":"pinjaman_online","pokok":4000000,"tenor":4,"cicilan_per_bulan":1097353,"cicilan_pertama":"2027-01-10"}
            ]
        """.trimIndent()
        val items = ok(raw)
        val classic = items[0] as DebtJsonImport.Item.Classic
        assertEquals("BCA", classic.draft.creditor)
        val plan = items[1] as DebtJsonImport.Item.Plan
        assertEquals("SPinjam", plan.draft.creditor)
        assertEquals(InstallmentCategory.PINJOL, plan.draft.category)
    }

    @Test
    fun jadwal_campur_field_flat_atau_kosong_ditolak() {
        val mixed = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","pokok":1000000,"jadwal":[{"jatuh_tempo":"2027-01-01","jumlah":500000}]}]""",
        ).single()
        assertEquals(MsgKey.DEBT_JSON_FIELD_INVALID, mixed.msg.key)
        assertEquals(listOf<Any>("jadwal"), mixed.msg.args)

        val empty = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","jadwal":[]}]""",
        ).single()
        assertEquals(MsgKey.DEBT_JSON_FIELD_INVALID, empty.msg.key)
        assertEquals(listOf<Any>("jadwal"), empty.msg.args)

        val missing = invalid(
            """[{"jenis":"cicilan_variabel","judul":"A","kreditur":"B"}]""",
        ).single()
        assertEquals(MsgKey.DEBT_JSON_FIELD_MISSING, missing.msg.key)
        assertEquals(listOf<Any>("jadwal"), missing.msg.args)
    }

    @Test
    fun jadwal_nominal_dan_total_melebihi_batas_ditolak() {
        val badEntry = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","jadwal":[{"jatuh_tempo":"2027-01-01","jumlah":0}]}]""",
        ).single()
        assertEquals(MsgKey.AMOUNT_NOT_POSITIVE, badEntry.msg.key)

        val overMax = invalid(
            """[{"jenis":"cicilan","judul":"A","kreditur":"B","jadwal":[""" +
                """{"jatuh_tempo":"2027-01-01","jumlah":600000000000},""" +
                """{"jatuh_tempo":"2027-02-01","jumlah":600000000000}]}]""",
        ).single()
        assertEquals(MsgKey.AMOUNT_TOO_LARGE, overMax.msg.key)
    }

    @Test
    fun batas_jumlah_item_dan_baris_impor_ditegakkan() {
        val tooManyItems = (1..201).joinToString(",") {
            """{"judul":"H$it","kreditur":"B","jumlah":1000,"jatuh_tempo":"2027-01-01"}"""
        }
        assertEquals(MsgKey.DEBT_JSON_INVALID, invalid("[$tooManyItems]").single().msg.key)

        // 10 rencana cicilan masing-masing tenor 101 = 1010 baris (> MAX_TOTAL_ROWS 1000).
        val tooManyRows = (1..10).joinToString(",") {
            """{"jenis":"cicilan","judul":"P$it","kreditur":"B","pokok":101000,"tenor":101,"cicilan_pertama":"2027-01-01"}"""
        }
        assertEquals(MsgKey.DEBT_JSON_INVALID, invalid("[$tooManyRows]").single().msg.key)
    }
}
