package com.example.solanceapp.utils

data class ParsedBankAmount(val amount: Double, val currencyCode: String)

/** Parses common Mexican-bank amount formats without treating card digits as money. */
object BankAmountParser {
    private const val FLEXIBLE_AMOUNT = "(?:[0-9]{1,3}(?:[.,][0-9]{3})+|[0-9]+)(?:[.,][0-9]{1,2})?"
    private val patterns = listOf(
        Regex("""(?:MXN|USD|EUR|CAD|US\$|\$|€)\s*($FLEXIBLE_AMOUNT)(?![0-9]|[.,][0-9])(?:\s*(?:MXN|USD|EUR|CAD))?""", RegexOption.IGNORE_CASE),
        Regex("""(?:importe|monto|amount)\s*[:=]\s*($FLEXIBLE_AMOUNT)(?![0-9]|[.,][0-9])(?:\s*(?:MXN|USD|EUR|CAD|US\$|€|euros?\b|dollars?\b))?""", RegexOption.IGNORE_CASE),
        Regex("""(?<![0-9.,])($FLEXIBLE_AMOUNT)\s*(?:MXN|USD|EUR|CAD|US\$|€|euros?|pesos?|dollars?)""", RegexOption.IGNORE_CASE),
    )
    private val balanceContext = Regex("""(?:saldo|disponible|l[ií]mite|cr[eé]dito\s+disponible|balance|available|recompensas)\s*(?:actual|restante|de)?\s*[:=]?\s*$""", RegexOption.IGNORE_CASE)
    private val currencyPattern = Regex("""\b(?:MXN|USD|EUR|CAD)\b""", RegexOption.IGNORE_CASE)
    private val usdPattern = Regex("""\bUSD\b|US\$|\bdollars?\b""", RegexOption.IGNORE_CASE)
    private val eurPattern = Regex("""€|\beuros?\b""", RegexOption.IGNORE_CASE)
    private val currencyTail = Regex("""(?:(?:MXN|MX|USD|EUR|CAD|US|\$|€)\s*)+$""", RegexOption.IGNORE_CASE)
    private val purchaseAnchor = Regex(
        """\b(?:compra|cargo|consumo|purchase|charge|transaction|transacci[oó]n)\b""",
        RegexOption.IGNORE_CASE,
    )

    private data class Candidate(
        val amount: Double,
        val currencyCode: String,
        val start: Int,
        val balance: Boolean,
    )

    fun parse(text: String): ParsedBankAmount? {
        val candidates = patterns.flatMap { regex ->
            regex.findAll(text).mapNotNull { match ->
                match.groupValues.getOrNull(1)?.let(::parseNumber)?.let { amount ->
                    Candidate(
                        amount = amount,
                        currencyCode = currencyPattern.find(match.value)?.value?.uppercase(java.util.Locale.ROOT) ?: when {
                            usdPattern.containsMatchIn(match.value) -> "USD"
                            eurPattern.containsMatchIn(match.value) -> "EUR"
                            else -> "MXN"
                        },
                        start = match.range.first,
                        balance = balanceContext.containsMatchIn(text.take(match.range.first).takeLast(55).replace(currencyTail, "")),
                    )
                }
            }.toList()
        }.filter { it.amount in 0.01..999_999_999.99 }

        val purchaseCandidates = candidates.filterNot { it.balance }
        if (purchaseCandidates.isEmpty()) return null
        val anchors = purchaseAnchor.findAll(text).map { it.range.first }.toList()
        val selected = if (anchors.isEmpty()) {
            purchaseCandidates.minBy { it.start }
        } else {
            purchaseCandidates.minWith(
                compareBy<Candidate> { candidate ->
                    anchors.minOf { anchor -> kotlin.math.abs(candidate.start - anchor) }
                }.thenBy { it.start }
            )
        }
        return ParsedBankAmount(
            amount = MoneyMath.normalize(selected.amount),
            currencyCode = selected.currencyCode,
        )
    }

    private fun parseNumber(raw: String): Double? {
        val value = raw.replace(Regex("[^0-9,\\.]"), "")
        if (value.isBlank()) return null
        val commaCount = value.count { it == ',' }
        val dotCount = value.count { it == '.' }
        val normalized = when {
            commaCount > 0 && dotCount > 0 -> {
                if (value.lastIndexOf(',') > value.lastIndexOf('.')) {
                    value.replace(".", "").replace(',', '.')
                } else {
                    value.replace(",", "")
                }
            }
            commaCount > 0 && value.substringAfterLast(',').length <= 2 ->
                value.replace(".", "").replace(',', '.')
            commaCount > 0 -> value.replace(",", "")
            // Ningún importe lleva tres decimales: "1.000" son mil.
            dotCount > 1 || dotCount == 1 && value.substringAfterLast('.').length == 3 -> value.replace(".", "")
            else -> value
        }
        return normalized.toDoubleOrNull()?.takeIf(Double::isFinite)
    }
}
