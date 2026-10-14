package com.andreas.smartmoney.core.ui.labels

import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.CredentialStatus
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.WalletType

/**
 * Nama tampilan untuk enum domain. Teks ini sengaja tidak tinggal di domain (domain tidak memuat
 * kalimat untuk pengguna), tetapi di core supaya lapisan data tetap bisa menyusun pesan yang
 * menyebut nama penyedia atau jenis wallet. Dokumen 11 mengarahkan teks UI ke strings.xml.
 */
val WalletType.label: String
    get() = when (this) {
        WalletType.CASH -> "Tunai"
        WalletType.BANK -> "Rekening bank"
        WalletType.EWALLET -> "E-wallet"
        WalletType.SAVINGS -> "Tabungan"
        WalletType.OTHER -> "Lainnya"
    }

val TxType.label: String
    get() = when (this) {
        TxType.INCOME -> "Pemasukan"
        TxType.EXPENSE -> "Pengeluaran"
        TxType.TRANSFER -> "Transfer"
    }

val AiProviderId.label: String
    get() = when (this) {
        AiProviderId.OPENAI -> "OpenAI"
        AiProviderId.GEMINI -> "Google Gemini"
        AiProviderId.CLAUDE -> "Anthropic Claude"
        AiProviderId.OPENROUTER -> "OpenRouter"
        AiProviderId.CUSTOM_OPENAI -> "Kustom (kompatibel OpenAI)"
    }

val CredentialStatus.label: String
    get() = when (this) {
        CredentialStatus.ACTIVE -> "Aktif"
        CredentialStatus.COOLING_DOWN -> "Cooldown"
        CredentialStatus.EXHAUSTED -> "Kuota habis"
        CredentialStatus.INVALID -> "Tidak valid"
    }
