package com.example.solanceapp.utils

import com.example.solanceapp.data.model.BankApps
import com.example.solanceapp.data.model.PurchaseReport

/** Lo que interesa de una notificación ajena, sin depender de Android. */
data class Notice(
    val packageName: String,
    val appName: String,
    val key: String,
    val postedAt: Long,
    val title: String = "",
    val text: String = "",
    val bigText: String = "",
    val lines: List<String> = emptyList(),
)

/** Convierte un aviso de banco, cartera o SMS en las compras que describe. */
object NoticeReader {
    private val creditCard = Regex("tarjeta|cr[eé]dito", RegexOption.IGNORE_CASE)

    fun accepts(packageName: String, appName: String): Boolean =
        BankApps.isSms(packageName) || BankApps.isWallet(packageName, appName) || BankApps.isBankApp(packageName, appName)

    fun read(notice: Notice): List<PurchaseReport> = when {
        BankApps.isSms(notice.packageName) -> sms(notice)
        BankApps.isWallet(notice.packageName, notice.appName) -> wallet(notice)
        BankApps.isBankApp(notice.packageName, notice.appName) -> bank(notice)
        else -> emptyList()
    }

    private fun bank(notice: Notice): List<PurchaseReport> {
        val bank = BankApps.extractBankName(notice.packageName, notice.appName)
        val digest = notice.lines.count { it.isNotBlank() } > 0
        // Cada renglón de un resumen es otra compra: nunca se mezclan sus importes ni terminaciones.
        return BankPurchaseParser.parseNotification(notice.title, notice.text, notice.bigText, notice.lines)
            // DiDi, Liverpool y Sears también son tiendas: su app avisa de viajes y pedidos que no son de su tarjeta.
            .filter { it.cardLastDigits != null || !BankApps.isStore(bank) }
            .filter { it.cardLastDigits != null || !BankApps.hasOwnBalance(bank) || creditCard.containsMatchIn("${notice.title} ${notice.text} ${notice.bigText}") }
            .map { report(notice, it, source = notice.packageName, bank = bank, digest = digest) }
    }

    private fun wallet(notice: Notice): List<PurchaseReport> {
        // El texto corto puede venir recortado ("MX$1,2…"): si el largo dice lo mismo completo, se usa ese.
        val short = notice.text.trim().trimEnd('…', '.')
        val body = notice.bigText.takeIf { it.isNotBlank() && it.trim().startsWith(short) } ?: notice.text
        val parsed = BankPurchaseParser.parseWallet(notice.title, body) ?: return emptyList()
        val bank = BankApps.bankIn("${notice.text} ${notice.bigText}") ?: notice.appName.ifBlank { "Google Wallet" }
        return listOf(report(notice, parsed, source = notice.packageName, bank = bank, wallet = true))
    }

    /** Un mensaje cuenta si lo manda un banco, o si nombra a uno y trae la terminación de la tarjeta. */
    private fun sms(notice: Notice): List<PurchaseReport> {
        val body = notice.bigText.ifBlank { notice.text }
        val sender = BankApps.bankIn(notice.title)
        val bank = sender ?: BankApps.bankIn(body) ?: return emptyList()
        // El remitente no es el comercio: se deja fuera para que no se confunda con él.
        val parsed = BankPurchaseParser.parse("", body) ?: return emptyList()
        if (sender == null && parsed.cardLastDigits == null) return emptyList()
        return listOf(report(notice, parsed, source = notice.packageName, bank = bank))
    }

    private fun report(notice: Notice, parsed: ParsedBankPurchase, source: String, bank: String, wallet: Boolean = false, digest: Boolean = false) =
        PurchaseReport(
            source = source, notificationKey = notice.key, postedAt = notice.postedAt,
            amount = parsed.amount, currencyCode = parsed.currencyCode, merchant = parsed.merchant,
            cardLastDigits = parsed.cardLastDigits, bankName = bank, installmentMonths = parsed.installmentMonths,
            isWallet = wallet, isDigest = digest,
        )
}
