package com.example.solanceapp.utils

import org.junit.Assert.assertNotNull
import com.example.solanceapp.data.model.BankApps
import org.junit.Assert.*
import org.junit.Test

/** Synthetic format fixtures: these are not claimed to be captured bank messages. */
class BankPurchaseParserTest {
    @Test fun `all supported bank brands are accepted without generic bank words`() {
        val names = listOf("BBVA","Citibanamex","Santander","Banorte","HSBC","Scotiabank","Inbursa","Banco Azteca","Banregio","Afirme","Invex","Nu","Hey Banco","Klar","American Express","DiDi Card","Mifel","Openbank","Liverpool","Sears","Stori")
        names.forEach { assertTrue(it,BankApps.isBankApp("example.mobile",it)) }
        assertFalse(BankApps.isBankApp("com.example.reader","Lectura"))
        assertEquals("Nu",BankApps.extractBankName("com.nu.production","Nu"))
        assertEquals("Klar",BankApps.extractBankName("example.mobile","Klar"))
    }
    @Test fun `varied purchase wording and masked endings are recognized`() {
        val messages = listOf(
            "Compra aprobada por $1,234.56 en AMAZON con tu tarjeta **1234",
            "Pagaste $1,234.56 en AMAZON tarjeta •• 1234",
            "Gastaste 1.234,56 MXN en AMAZON terminación: 1234",
            "Consumo por MXN 1234.56 en AMAZON tarjeta terminada en 1234",
            "Purchase $1,234.56 at AMAZON card ending in 1234",
            "Pago aprobado por $1,234.56 en AMAZON TDC 1234",
            "Usaste tu tarjeta 1234. Importe: 1234.56 MXN. Comercio: AMAZON")
        messages.forEach { message ->
            val result = BankPurchaseParser.parse("Movimiento",message)
            assertNotNull(message,result)
            assertEquals(message,1234.56,result!!.amount,0.001)
            assertEquals(message,"1234",result.cardLastDigits)
            assertEquals(message,"AMAZON",result.merchant)
        }
    }
    @Test fun `merchant substrings and informational balances do not erase valid purchases`() {
        val result = BankPurchaseParser.parse("Compra", "Saldo disponible $8,000.00 MXN. Compra de $200.00 en CASH CONVERTERS tarjeta *0000")!!
        assertEquals(200.0,result.amount,0.001)
        assertEquals("CASH CONVERTERS",result.merchant)
        assertEquals("0000",result.cardLastDigits)
        assertNotNull(BankPurchaseParser.parse("Cargo aprobado", "$500.00 en TRANSFER EXPRESS tarjeta *1234"))
    }
    @Test fun `payments declines marketing and withdrawals do not become purchases`() {
        listOf(
            "Compra rechazada por $500.00 en AMAZON",
            "Reembolso de compra por $500.00",
            "Recibiste un pago de $500.00 a tu tarjeta. Compra cuando quieras",
            "Pagaste tu tarjeta por $500.00",
            "Retiro de $500.00 con tu tarjeta. Transacción aprobada",
            "Compra ahora y recibe $500.00 de descuento",
            "Por cada compra gana $500.00",
            "Tu crédito fue aprobado por $5,000.00",
            "Código de verificación para compra $500.00: 123456",
            "Compra aprobada tarjeta 1234. Saldo disponible $8,000.00 MXN"
        ).forEach { assertNull(it,BankPurchaseParser.parse("Aviso",it)) }
    }
    @Test fun `foreign currency remains attached to amount`() {
        assertEquals("USD",BankPurchaseParser.parse("Compra", "$12.50 USD en AMAZON tarjeta *1234")!!.currencyCode)
        assertEquals("EUR",BankPurchaseParser.parse("Compra", "12,50 EUR en AMAZON tarjeta *1234")!!.currencyCode)
    }
    @Test fun `card selection does not confuse matching endings across banks or duplicate cards`() {
        val card = com.example.solanceapp.data.model.CreditCard(1,"Principal",com.example.solanceapp.data.model.CardType.VISA,
            com.example.solanceapp.data.model.BankType.BBVA,"1234",10000.0,15,5)
        val second = card.copy(id=2,bankType=com.example.solanceapp.data.model.BankType.NU)
        assertEquals(second,DetectedCardMatcher.match(listOf(card,second),"1234","Nu"))
        assertNull(DetectedCardMatcher.match(listOf(card,card.copy(id=3)),"1234","BBVA"))
        assertEquals(second,DetectedCardMatcher.match(listOf(card,second),null,"Nu"))
        assertNull(DetectedCardMatcher.match(listOf(card,second),"9999","Nu"))
        assertNull(DetectedCardMatcher.match(listOf(card),"1234","Nu"))
    }

    @Test fun `expanded and inbox notifications preserve purchase amount card pairs`() {
        val one = "Compra $100.00 en AMAZON tarjeta *1234"
        val two = "Compra $200.00 en OXXO tarjeta *5678"
        assertEquals(100.0,BankPurchaseParser.parseNotification("Compra","Compra...",one,emptyList()).single().amount,0.0)
        val inbox = BankPurchaseParser.parseNotification("Compras", "2 compras", "", listOf(one,two,one))
        assertEquals(listOf(100.0,200.0),inbox.map { it.amount })
        assertEquals(listOf("1234","5678"),inbox.map { it.cardLastDigits })
    }

    @Test fun `purchases in other currencies keep their store`() {
        val wallet = BankPurchaseParser.parseWallet("Harrods", "£50.00 con Visa ••1234")!!
        assertEquals(listOf(50.0, "GBP", "Harrods", "1234"), listOf(wallet.amount, wallet.currencyCode, wallet.merchant, wallet.cardLastDigits))
        assertEquals("JPY", BankPurchaseParser.parseWallet("Lawson", "5,000 JPY con Visa ••1234")!!.currencyCode)
        assertEquals("Spotify", BankPurchaseParser.parse("Compra", "Pagaste £9.99 GBP a Spotify con tu tarjeta 1234")!!.merchant)
        assertEquals("Lawson", BankPurchaseParser.parse("Compra", "Compra en Lawson ¥5,000 tarjeta *1234")!!.merchant)
    }

    @Test fun `an offer after the cents is still an offer`() {
        listOf("En tu próxima compra de $500.00 obtén 10% de descuento", "Con tu compra de $500.00 recibes un regalo").forEach {
            assertNull(it, BankPurchaseParser.parse("Aviso", it))
        }
        assertNotNull(BankPurchaseParser.parse("Compra aprobada", "Compra por $500.00 en OXXO tarjeta *1234, puedes diferirla a 6 MSI"))
    }
}
