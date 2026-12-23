package com.example.solanceapp.utils

import com.example.solanceapp.utils.BankAmountParser.CODES
import com.example.solanceapp.utils.BankAmountParser.PREFIX
import com.example.solanceapp.utils.BankAmountParser.SYMBOLS
import java.text.Normalizer
import java.util.Locale

data class ParsedBankPurchase(val amount: Double, val currencyCode: String, val merchant: String, val cardLastDigits: String?,
    val installmentMonths: Int = 0)

/** Pure parser shared by notification ingestion and regression fixtures. Never saves a purchase. */
object BankPurchaseParser {
    private val marks = Regex("\\p{M}+")
    private fun normalized(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(marks, "").lowercase(Locale.ROOT)
    private val purchase = Regex("""\b(?:compra(?:ste|s)?|compraste|consumo|cargo|purchase|charged?|spent|gastaste|pagaste|usaste|utilizaste|pago\s+(?:aprobado|realizado|exitoso|con|por|de)|pagado\s+en|pago\s+(?:en|a\s+comercio)|transaccion\s+(?:aprobada|exitosa|realizada)|transaction\s+approved)\b""")
    private val rejected = Regex("""\b(?:(?:compra|cargo|pago|transaccion|operacion|purchase|transaction).{0,45}(?:rechazad[ao]|declinad[ao]|cancelad[ao]|reversad[ao]|no\s+(?:reconocid[ao]|autorizad[ao])|denied|declined|failed)|(?:rechazad[ao]|declinad[ao]|cancelad[ao]|reversad[ao]|refund|reembolso|devolucion|reversal)\b)""")
    // Las compras de débito no son compras de una tarjeta de crédito.
    private val nonPurchase = Regex("""\b(?:transferencia|transferiste|deposito|abono\s+(?:recibido|a\s+tu)|recibiste\s+(?:un\s+)?pago|pago\s+(?:recibido|de\s+tu\s+tarjeta|a\s+tu\s+tarjeta)|pagaste\s+tu\s+tarjeta|retiro\s+(?:de|por|en)|retiraste|disposicion\s+de\s+efectivo|cash\s+withdrawal|payment\s+received|tdd|tarjeta\s+de\s+debito|debit\s+card)\b""")
    private val promotional = Regex("""\b(?:podras|puedes|podrias|gana|gana?r?\s+cashback|obt[eé]n|recibe\s+(?:hasta|un)|aprovecha|promocion|descuento|bonificacion|compra\s+(?:y|ahora)|si\s+compras|por\s+cada\s+compra|hasta\s+\$|codigo\s+de\s+(?:seguridad|verificacion)|otp)\b""")
    /** Anuncios que se descubren después del importe: "Compra desde $500.00 y gana cashback". */
    private val conditional = Regex("""\bcompras?\s+(?:desde|minimas?|mayor(?:es)?|de\s+mas\s+de|superior(?:es)?)\b|\by\s+(?:gana|obten|recibe|llevate|participa|acumula|aprovecha|ahorra)\b|\$\s*[0-9.,]*[0-9]\s+o\s+mas\b""")
    /** El punto de los centavos corta la primera revisión: estas palabras se buscan también después del importe. */
    private val offer = Regex("""\b(?:obten|aprovecha|gana|recibes?\s+(?:hasta|un|el|\d)|si\s+compras|por\s+cada\s+compra|(?:proxima|siguiente)s?\s+compras?)\b""")
    private val sentenceEnd = Regex("""\.(?=\s|$)|\n""")
    // American Express muestra cinco cifras; en la app se guardan las últimas cuatro.
    private val cardPatterns = listOf(
        Regex("""(?:[*xX•·●]\s*){2,}([0-9]{4,5})(?![0-9])"""),
        Regex("""(?:terminaci[oó]n|terminada?\s+en|termina\s+en|ending\s+(?:in|with)|[uú]ltimos\s+(?:4\s+)?d[ií]gitos|last\s+(?:4\s+)?digits|tarjeta|card|TDC|TDD)\s*[:#.-]?\s*(?:[*xX•·●]\s*)*([0-9]{4,5})(?![0-9])""", RegexOption.IGNORE_CASE),
        Regex("""\*([0-9]{4,5})(?![0-9])"""),
    )
    private val merchant = listOf(
        Regex("""(?:comercio|merchant|establecimiento)\s*:\s*([^\n;]+)""", RegexOption.IGNORE_CASE),
        // Se miran todos los "en": "en tu Tarjeta American Express terminación 71234 en METROBUS".
        Regex("""(?:\ben\b|\bat\b)\s+(?=([^\n;]+))""", RegexOption.IGNORE_CASE),
        // "Pagaste $200.00 MXN a Spotify"
        Regex("""(?:$PREFIX[0-9.,]+\s*(?:$CODES)?|[0-9]\s*(?:$CODES))\s+(?:a|to)\s+([^\n;]+)""", RegexOption.IGNORE_CASE),
    )
    private val notMerchant = Regex("""^(?:tu\s+)?(?:tarjeta|cuenta|linea|efectivo)\b|^(?:tu|su|mi|la|el|your)$|^\d|^(?:$SYMBOLS)""", RegexOption.IGNORE_CASE)
    private val merchantEnd = Regex("""\s+(?:con\s+(?:tu\s+)?tarjeta|tarjeta|card|TDC|TDD|terminaci[oó]n|el\s+\d|on\s+\d|por\s+(?:$SYMBOLS|(?:$CODES)\b)|(?:$SYMBOLS)\s*\d|saldo|disponible|fecha|autorizaci[oó]n|referencia|\*\d|(?:$CODES)\b)|[.;]\s*(?:saldo|disponible|tarjeta|fecha)""", RegexOption.IGNORE_CASE)

    /** "a 6 MSI" describe la compra; "difiérela a 6 MSI" solo es una oferta. */
    private val installments = Regex("""\b(\d{1,2})\s*(?:msi\b|(?:meses|mensualidades|pagos)\s+sin\s+(?:intereses|interes)\b)""")
    private val installmentOffer = Regex("""\b(?:difier\w*|diferir\w*|puedes|podras|hasta|cambia\w*|convierte\w*|convertir\w*|pasala|aprovecha|disponible|elige)\b""")
    private val walletAmount = Regex("""^\s*(?:$PREFIX[0-9]|[0-9][0-9.,]*\s*(?:$CODES)\b)""", RegexOption.IGNORE_CASE)

    private fun installmentMonths(text: String): Int = installments.findAll(text).firstOrNull { match ->
        !installmentOffer.containsMatchIn(text.substring((match.range.first - 45).coerceAtLeast(0), match.range.first))
    }?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 2..60 } ?: 0

    private fun cardDigits(text: String): String? = cardPatterns.firstNotNullOfOrNull { it.find(text)?.groupValues?.get(1)?.takeLast(4) }

    /** Google Wallet y Samsung Wallet: el comercio va en el título y el texto empieza con el importe. */
    fun parseWallet(title: String, body: String): ParsedBankPurchase? {
        val text = normalized("$title\n$body")
        if (!walletAmount.containsMatchIn(body) || title.isBlank() || title.any { it == '$' } || title.length > 60) return parse(title, body)
        if (rejected.containsMatchIn(text) || nonPurchase.containsMatchIn(text) || promotional.containsMatchIn(text)) return null
        val amount = BankAmountParser.parse(body) ?: return null
        return ParsedBankPurchase(amount.amount, amount.currencyCode, title.trim(), cardDigits(body), installmentMonths(text))
    }

    fun parseNotification(title: String, text: String, bigText: String, lines: List<String>): List<ParsedBankPurchase> {
        val bodies = if (lines.any { it.isNotBlank() }) lines.filter { it.isNotBlank() } else listOf(bigText.ifBlank { text })
        return bodies.distinct().mapNotNull { parse(title, it) }.distinct()
    }

    fun parse(title: String, body: String): ParsedBankPurchase? {
        val full = listOf(title.trim(), body.trim()).filter { it.isNotBlank() }.distinct().joinToString("\n")
        val text = normalized(full)
        if (!purchase.containsMatchIn(text) || rejected.containsMatchIn(text) || nonPurchase.containsMatchIn(text)) return null
        // Informational/promotional footers are common; evaluate promotional intent before the purchase body.
        val firstClause = normalized(title + " " + body.substringBefore('.').substringBefore('\n'))
        val firstSentence = normalized(body.split(sentenceEnd, limit = 2).first())
        if (promotional.containsMatchIn(firstClause) || offer.containsMatchIn(firstSentence) || conditional.containsMatchIn(firstSentence)) return null
        val amount = BankAmountParser.parse(full) ?: return null
        val digits = cardDigits(full)
        val description = sequenceOf(body, title).flatMap { source -> merchant.asSequence().flatMap { it.findAll(source) } }.map { match ->
            match.groupValues[1].split(merchantEnd, limit=2).first().trim().trim('.', ',', ':', '-', ' ')
        }.firstOrNull { candidate ->
            candidate.length in 2..100 && !notMerchant.containsMatchIn(candidate)
        } ?: title.takeIf { it.length in 3..60 && !purchase.containsMatchIn(normalized(it)) } ?: "Compra detectada"
        return ParsedBankPurchase(amount.amount, amount.currencyCode, description, digits, installmentMonths(text))
    }
}
