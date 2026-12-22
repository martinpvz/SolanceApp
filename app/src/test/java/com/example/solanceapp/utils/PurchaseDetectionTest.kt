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
        val text = "Gastaste MX\$6.00 en tu Tarjeta American Express terminación 71008 en METROBUSL1NTAPAMEX."
        val read = NoticeReader.read(notice("app.desconocida", "Amex MX", text, app = "Amex MX")).single()
        assertEquals(6.0, read.amount, 0.0)
        assertEquals("MXN", read.currencyCode)
        assertEquals("American Express", read.bankName)
        assertEquals("1008", read.cardLastDigits)
        val merchant = MerchantCatalog.resolve(read.merchant)
        assertEquals("Metrobús", merchant.name)
        assertEquals("Transporte", merchant.category)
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
}
