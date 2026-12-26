package com.example.solanceapp.utils

import com.example.solanceapp.data.model.BankApps
import com.example.solanceapp.data.model.CreditCard

/** Preselect only an unambiguous card. Virtual card endings can require manual selection. */
object DetectedCardMatcher {
    fun match(cards: List<CreditCard>, digits: String?, bankName: String): CreditCard? {
        val bank = BankApps.extractBankName("", bankName)
        val byBank = cards.filter { BankApps.extractBankName("", it.bankType.getDisplayName()).equals(bank,ignoreCase=true) }
        if (digits == null) return byBank.singleOrNull()
        val exact = byBank.filter { it.hasEnding(digits) }
        if (exact.isNotEmpty()) return exact.singleOrNull()
        val byDigits = cards.filter { it.hasEnding(digits) }
        return byDigits.singleOrNull()?.takeIf { byBank.isEmpty() &&
            (it.bankType == com.example.solanceapp.data.model.BankType.OTRO || !BankApps.isKnownBank(bank)) }
    }

    /** Quién trae la tarjeta adicional con esa terminación; nulo si es la tuya. */
    fun holder(card: CreditCard?, digits: String?): String? =
        card?.takeIf { it.lastFourDigits != digits }?.additionalCards?.firstOrNull { it.digits == digits }?.name
}
