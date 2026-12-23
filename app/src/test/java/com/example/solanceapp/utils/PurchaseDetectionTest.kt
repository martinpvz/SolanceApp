package com.example.solanceapp.utils

import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.PurchaseReport
import com.example.solanceapp.data.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BBVA = "com.bancomer.mbanking"
private const val WALLET = "com.google.android.apps.walletnfcrel"
private const val SMS = "com.google.android.apps.messaging"
private const val MINUTE = 60_000L
private const val T0 = 1_780_000_000_000L

class PurchaseDetectionTest {
    private fun notice(pkg: String, title: String, text: String, app: String = "", at: Long = T0, lines: List<String> = emptyList(), key: String = "k") =
        Notice(pkg, app, key, at, title, text, lines = lines)

    private fun DetectedPurchase.next(report: PurchaseReport) = PurchaseMatcher.match(report, listOf(this))

    private fun detected(report: PurchaseReport) = DetectedPurchase(
        id = 1, amount = report.amount, currencyCode = report.currencyCode, merchant = report.merchant, cardLastDigits = report.cardLastDigits,
        bankName = report.bankName, postedAt = report.postedAt, reports = PurchaseMatcher.encode(report),
    )

    private fun report(source: String, merchant: String = "Starbucks", amount: Double = 89.0, digits: String? = "4821", at: Long = T0,
        key: String = source, wallet: Boolean = source == WALLET, digest: Boolean = false) =
        PurchaseReport(source, key, at, amount, "MXN", merchant, digits, "BBVA", isWallet = wallet, isDigest = digest)

    // --- Lectura de avisos

    @Test fun `reads a Google Wallet notice where the title is the merchant`() {
        val read = NoticeReader.read(notice(WALLET, "Starbucks", "MXN 89.00 con BBVA ••4821", app = "Google Wallet")).single()
        assertEquals("Starbucks", read.merchant)
        assertEquals(89.0, read.amount, 0.0)
        assertEquals("4821", read.cardLastDigits)
        assertEquals("BBVA", read.bankName)
        assertTrue(read.isWallet)
    }

    @Test fun `reads a bank purchase with interest free months`() {
        val read = NoticeReader.read(notice(BBVA, "BBVA", "Compra por \$3,499.00 en LIVERPOOL a 6 meses sin intereses con tu tarjeta terminada en 4821")).single()
        assertEquals(3_499.0, read.amount, 0.0)
        assertEquals(6, read.installmentMonths)
        assertEquals("4821", read.cardLastDigits)
    }

    /** Aviso real de Amex México, diciembre de 2026: terminación de cinco cifras y comercio sin espacios. */
    @Test fun `reads a real Amex Mexico notice`() {
        val text = "Gastaste MX\$6.00 en tu Tarjeta American Express terminación 71234 en METROBUSL1NTAPAMEX."
        val read = NoticeReader.read(notice("app.desconocida", "Amex MX", text, app = "Amex MX")).single()
        assertEquals(6.0, read.amount, 0.0)
        assertEquals("MXN", read.currencyCode)
        assertEquals("American Express", read.bankName)
        assertEquals("1234", read.cardLastDigits)
        val merchant = MerchantCatalog.resolve(read.merchant)
        assertEquals("Metrobús", merchant.name)
        assertEquals("Transporte", merchant.category)
    }

    /** Avisos reales de diciembre de 2026, con otra terminación. */
    @Test fun `reads real notices from Openbank, BBVA, Nu, Amex and Google Wallet`() {
        class Case(val app: String, val title: String, val text: String, val amount: Double, val digits: String?, val bank: String, val merchant: String, val category: String?)
        listOf(
            Case("Openbank MX", "Compra exitosa ✅", "Hiciste una compra en Mobimatter con tu tarjeta terminación ****5678 por \$301.19. Si no la reconoces, llámanos a la Línea Open.",
                301.19, "5678", "Openbank", "Mobimatter", null),
            Case("Openbank MX", "Compra exitosa ✅", "Hiciste una compra en PAYPAL *PPCINEPOLIS con tu tarjeta terminación ****5678 por \$590.01. Si no la reconoces, llámanos a la Línea Open.",
                590.01, "5678", "Openbank", "Cinépolis", "Entretenimiento"),
            Case("BBVA México", "Compra con TDC", "COMPRA TDC EN SUPER RIDEDIDI \$318.50 18 diciembre 08:49h", 318.5, null, "BBVA", "DiDi", "Transporte"),
            Case("Amex MX", "Amex MX", "Gastaste MX\$173.00 en tu Tarjeta American Express terminación 71234 en STARBUCKS MIYANA.",
                173.0, "1234", "American Express", "Starbucks", "Comida y Bebidas"),
            Case("Nu", "Compra aprobada por \$372.00", "Compraste en BZI*CUPONOPOLIS con tu tarjeta con terminación 4321 por \$372.00.", 372.0, "4321", "Nu", "Cuponopolis", null),
            Case("Nu", "Compra aprobada por \$113.00", "Compraste en SUPER RAPPI con tu tarjeta con terminación 4321 por \$113.00.", 113.0, "4321", "Nu", "Rappi", "Comida y Bebidas"),
            Case("Google Wallet", "MERCADOPAGO *ELNAHUAL", "MX\$345.00 with Tarjeta de crédito Open ••5678", 345.0, "5678", "Openbank", "Elnahual", null),
        ).forEach {
            val read = NoticeReader.read(notice("app.desconocida", it.title, it.text, app = it.app)).singleOrNull()
            val merchant = read?.let { found -> MerchantCatalog.resolve(found.merchant) }
            assertEquals(listOf(it.amount, "MXN", it.digits, it.bank, it.merchant, it.category),
                listOf(read?.amount, read?.currencyCode, read?.cardLastDigits, read?.bankName, merchant?.name, merchant?.category))
        }
        assertTrue(NoticeReader.read(notice("app.desconocida", "¡Recibiste una transferencia!", "Recibiste \$300.00 en tu Cuenta Nu.", app = "Nu")).isEmpty())
    }

    @Test fun `debit card purchases stay out of a credit card app`() {
        assertTrue(NoticeReader.read(notice(BBVA, "Compra con TDD", "COMPRA TDD EN OXXO \$50.00 18 diciembre 08:49h")).isEmpty())
        assertTrue(NoticeReader.read(notice(WALLET, "Oxxo", "MX\$50.00 with Tarjeta de débito ••1111", app = "Google Wallet")).isEmpty())
    }

    @Test fun `Openbank and Google Wallet reporting one purchase are merged`() {
        val bank = NoticeReader.read(notice("openbank", "Compra exitosa ✅",
            "Hiciste una compra en MERCADOPAGO *ELNAHUAL con tu tarjeta terminación ****5678 por \$345.00.", app = "Openbank MX")).single()
        val wallet = NoticeReader.read(notice(WALLET, "MERCADOPAGO *ELNAHUAL", "MX\$345.00 with Tarjeta de crédito Open ••5678",
            app = "Google Wallet", at = T0 + MINUTE)).single()
        assertTrue(detected(bank).next(wallet) is PurchaseMatcher.Match.SamePurchase)
    }

    @Test fun `an SMS counts only when a bank is involved`() {
        val text = "Compra por \$250.00 en OXXO con tarjeta terminada en 4821"
        assertEquals("BBVA", NoticeReader.read(notice(SMS, "BBVA", text)).single().bankName)
        assertEquals("Santander", NoticeReader.read(notice(SMS, "26262", "Santander: $text")).single().bankName)
        assertTrue(NoticeReader.read(notice(SMS, "Mamá", "Compra leche, son \$50 en la tienda")).isEmpty())
        assertTrue(NoticeReader.read(notice(SMS, "26262", "Santander: compra por \$250.00 en OXXO")).isEmpty())
    }

    @Test fun `declines, refunds and promotions are not purchases`() {
        listOf(
            "Tu compra por \$250.00 en OXXO fue rechazada", "Recibiste un abono de \$500.00", "Devolución de \$250.00 de AMAZON",
            "Compra a meses sin intereses y recibe \$500 de descuento",
        ).forEach { assertTrue(it, NoticeReader.read(notice(BBVA, "BBVA", it)).isEmpty()) }
        assertFalse(NoticeReader.accepts("com.whatsapp", "WhatsApp"))
        assertTrue(NoticeReader.read(notice("com.whatsapp", "BBVA", "Compra por \$250.00 en OXXO", app = "WhatsApp")).isEmpty())
    }

    // --- Un solo registro por compra

    @Test fun `bank and wallet reporting the same purchase are one`() {
        val bank = detected(report(BBVA, "STARBUCKS COFFEE 3321"))
        val match = bank.next(report(WALLET, "Starbucks", at = T0 + 2 * MINUTE))
        assertTrue(match is PurchaseMatcher.Match.SamePurchase)
        val merged = PurchaseMatcher.merge(bank, report(WALLET, "Starbucks", digits = "9999", at = T0 + 2 * MINUTE))
        assertEquals("Starbucks", merged.merchant)
        assertEquals("La terminación del banco manda sobre la virtual de la cartera", "4821", merged.cardLastDigits)
        assertTrue(merged.next(report(WALLET, "Starbucks", at = T0 + 2 * MINUTE)) is PurchaseMatcher.Match.Repeated)
    }

    @Test fun `two equal purchases from the same bank stay separate`() {
        assertTrue(detected(report(BBVA)).next(report(BBVA, at = T0 + 5 * MINUTE, key = "otra")) is PurchaseMatcher.Match.New)
    }

    @Test fun `an updated notice is not a new purchase`() {
        assertTrue(detected(report(BBVA)).next(report(BBVA, at = T0 + 30_000)) is PurchaseMatcher.Match.Repeated)
    }

    @Test fun `different cards or distant times are different purchases`() {
        val bank = detected(report(BBVA))
        assertTrue(bank.next(report("com.nu.production", digits = "1111")) is PurchaseMatcher.Match.New)
        assertTrue(bank.next(report(WALLET, at = T0 + 40 * MINUTE)) is PurchaseMatcher.Match.New)
        assertTrue(bank.next(report(WALLET, amount = 90.0)) is PurchaseMatcher.Match.New)
    }

    @Test fun `a virtual wallet number still matches when the merchant is the same`() {
        val bank = detected(report(BBVA))
        assertTrue(bank.next(report(WALLET, digits = "7777", at = T0 + MINUTE)) is PurchaseMatcher.Match.SamePurchase)
        assertTrue(bank.next(report(WALLET, "Oxxo", digits = "7777", at = T0 + MINUTE)) is PurchaseMatcher.Match.New)
    }

    @Test fun `a purchase typed by hand the same day is flagged as a possible duplicate`() {
        val purchase = detected(report(BBVA)).copy(cardId = 1)
        val typed = Transaction(5, 1, "café", 89.0, date = T0 - 60 * MINUTE)
        assertNotNull(PurchaseMatcher.alreadyRegistered(purchase, listOf(typed)))
        assertNull(PurchaseMatcher.alreadyRegistered(purchase, listOf(typed.copy(cardId = 2))))
        assertNull(PurchaseMatcher.alreadyRegistered(purchase, listOf(typed.copy(date = T0 - 48 * 60 * MINUTE))))
    }

    // --- Comercios

    @Test fun `bank spelling becomes a readable merchant with its category`() {
        mapOf(
            "MERPAGO*NETFLIX" to ("Netflix" to "Suscripciones"), "UBER EATS MX" to ("Uber Eats" to "Comida y Bebidas"),
            "OXXO SUC 1234" to ("OXXO" to null), "FARMACIA GUADALAJARA 221" to ("Farmacias Guadalajara" to "Salud"),
            "CLIP MX*TACOS EL GUERO" to ("Tacos el Guero" to "Comida y Bebidas"),
        ).forEach { (raw, expected) ->
            val resolved = MerchantCatalog.resolve(raw)
            assertEquals(raw, expected.first.lowercase(), resolved.name.lowercase())
            if (expected.second != null) assertEquals(raw, expected.second, resolved.category)
        }
    }

    @Test fun `a merchant is recognised by whole words only`() {
        assertEquals("Metrobús", MerchantCatalog.find("METROBUSL1NTAPAMEX")?.name)
        assertNull("Un nombre corto pegado no basta", MerchantCatalog.find("CINEMEXICANA"))
        assertEquals("Uber", MerchantCatalog.find("UBER TRIP")?.name)
        assertNull("Maximiliano no es Max", MerchantCatalog.find("Tienda Maximiliano"))
        assertFalse(MerchantCatalog.similar("Uber", "Uber Eats"))
        assertTrue(MerchantCatalog.similar("Tacos El Güero", "TACOS EL GUERO SUC 2"))
    }

    // --- Auditoría 2.1.2

    @Test fun `the wallet and the bank are merged whichever comes first`() {
        val bank = report(BBVA, "STARBUCKS CENTRO", digits = "4821")
        val wallet = report(WALLET, "Starbucks", digits = "0077", at = T0 + MINUTE)
        assertTrue(detected(bank).next(wallet) !is PurchaseMatcher.Match.New)
        assertTrue(detected(wallet).next(bank) !is PurchaseMatcher.Match.New)
    }

    @Test fun `two known merchants with the same amount are two purchases`() {
        assertTrue(detected(report(BBVA, "OXXO")).next(report(WALLET, "Starbucks", at = T0 + MINUTE)) is PurchaseMatcher.Match.New)
        assertTrue("El banco abrevia Uber Eats", detected(report(WALLET, "Uber Eats")).next(report(BBVA, "UBER", at = T0 + MINUTE)) !is PurchaseMatcher.Match.New)
    }

    @Test fun `sharing only the trade does not make two merchants the same`() {
        assertFalse(MerchantCatalog.similar("Tacos El Paisa", "Tacos Don Pepe"))
        assertFalse(MerchantCatalog.similar("Farmacia San Juan", "Farmacia Guadalupe"))
        assertTrue(MerchantCatalog.similar("Tacos El Paisa", "TACOS EL PAISA SUC CENTRO"))
        assertTrue(MerchantCatalog.similar("METROBUSL1NTAPAMEX", "Metrobus"))
    }

    @Test fun `an amount in another currency is never a duplicate of one in pesos`() {
        val purchase = detected(report(BBVA, "Steam", 200.0)).copy(currencyCode = "USD")
        val typed = Transaction(1, 1, "Steam", 200.0, date = T0)
        assertNull(PurchaseMatcher.alreadyRegistered(purchase, listOf(typed), emptyList()))
        assertNotNull(PurchaseMatcher.alreadyRegistered(purchase.copy(currencyCode = "MXN"), listOf(typed), emptyList()))
    }

    @Test fun `an advertisement that mentions a purchase is not one`() {
        listOf("Compra desde \$500.00 en Liverpool y gana cashback con tu tarjeta", "Compras mayores a \$1,000.00 en Amazon a meses sin intereses")
            .forEach { assertTrue(it, NoticeReader.read(notice(BBVA, "BBVA", it)).isEmpty()) }
    }

    @Test fun `a store app only counts when it names the card`() {
        val store = "com.didiglobal.passenger"
        val ride = NoticeReader.read(notice(store, "DiDi", "Pagaste \$85.00 en tu viaje", app = "DiDi"))
        assertTrue(ride.isEmpty())
        val card = NoticeReader.read(notice(store, "DiDi Card", "Compra por \$85.00 en OXXO con tu tarjeta terminada en 4821", app = "DiDi"))
        assertEquals("4821", card.single().cardLastDigits)
    }

    @Test fun `offers after the amount are ads but a finished purchase is not`() {
        listOf("Compra \$500.00 y aprovecha 20% de descuento", "Compra \$500.00 o más en Liverpool con tu tarjeta")
            .forEach { assertTrue(it, NoticeReader.read(notice(BBVA, "BBVA", it)).isEmpty()) }
        val real = "Compra por \$1,234.50 en OXXO con tu tarjeta terminada en 4821, puedes diferirla a 6 meses sin intereses"
        assertEquals(1_234.5, NoticeReader.read(notice(BBVA, "BBVA", real)).single().amount, 0.0)
    }

    @Test fun `Mercado Pago counts only what was paid with a card`() {
        fun read(text: String) = NoticeReader.read(notice("com.mercadopago.wallet", "Mercado Pago", text, app = "Mercado Pago"))
        assertTrue(read("Pagaste \$120.00 a Tacos El Paisa").isEmpty())
        assertEquals(120.0, read("Pagaste \$120.00 en OXXO con tu tarjeta de crédito").single().amount, 0.0)
    }

    @Test fun `an app is not a bank because of a few letters`() {
        listOf("com.fit.cardio" to "Cardio", "com.acme.cardgames" to "Solitario", "com.acme.paydayz" to "Paydayz")
            .forEach { (id, name) -> assertFalse(name, NoticeReader.accepts(id, name)) }
        listOf("mx.consubanco.app" to "Consubanco", "com.paypal.android" to "PayPal", "mx.acme" to "Banco del Sur", "com.kueski" to "Kueski Pay")
            .forEach { (id, name) -> assertTrue(name, NoticeReader.accepts(id, name)) }
    }
}
