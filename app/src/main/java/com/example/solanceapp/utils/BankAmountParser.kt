package com.example.solanceapp.utils

data class ParsedBankAmount(val amount: Double, val currencyCode: String)

/** Parses common Mexican-bank amount formats without treating card digits as money. */
object BankAmountParser {
    private const val FLEXIBLE_AMOUNT = "(?:[0-9]{1,3}(?:[.,][0-9]{3})+|[0-9]+)(?:[.,][0-9]{2})?"
    private val patterns = listOf(
        Regex("""(?:MXN|USD|US\$|\$)\s*($FLEXIBLE_AMOUNT)""", RegexOption.IGNORE_CASE),
        Regex("""($FLEXIBLE_AMOUNT)\s*(?:MXN|USD|US\$|pesos?|dollars?)""", RegexOption.IGNORE_CASE),
    )
    private val usdPattern = Regex("""\bUSD\b|US\$|\bdollars?\b""", RegexOption.IGNORE_CASE)
    private val purchaseAnchor = Regex(
        """\b(?:compra|cargo|consumo|purchase|charge|transaction|transacci[oó]n)\b""",
        RegexOption.IGNORE_CASE,
    )

    private data class Candidate(
        val amount: Double,
        val currencyCode: String,
        val start: Int,
    )

    fun parse(text: String): ParsedBankAmount? {
        val candidates = patterns.flatMap { regex ->
            regex.findAll(text).mapNotNull { match ->
                match.groupValues.getOrNull(1)?.let(::parseNumber)?.let { amount ->
                    Candidate(
                        amount = amount,
                        currencyCode = if (usdPattern.containsMatchIn(match.value)) "USD" else "MXN",
                        start = match.range.first,
                    )
                }
            }.toList()
        }.filter { it.amount in 0.01..999_999_999.99 }

        if (candidates.isEmpty()) return null
        val anchors = purchaseAnchor.findAll(text).map { it.range.first }.toList()
        val selected = if (anchors.isEmpty()) {
            candidates.minBy { it.start }
        } else {
            candidates.minWith(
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
            commaCount > 0 && value.substringAfterLast(',').length == 2 ->
                value.replace(".", "").replace(',', '.')
            commaCount > 0 -> value.replace(",", "")
            dotCount > 1 -> value.replace(".", "")
            else -> value
        }
        return normalized.toDoubleOrNull()?.takeIf(Double::isFinite)
    }
}
