package com.example.solanceapp.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankAmountParserTest {
    @Test fun `parses ungrouped amount`() {
        assertEquals(1000.0, BankAmountParser.parse("Compra por ${'$'}1000.00")!!.amount, 0.0)
    }

    @Test fun `parses mexican grouped amount`() {
        assertEquals(1234.56, BankAmountParser.parse("Cargo MXN 1,234.56")!!.amount, 0.0)
    }

    @Test fun `parses european separators and currency`() {
        val parsed = BankAmountParser.parse("Purchase 1.234,56 USD")!!
        assertEquals(1234.56, parsed.amount, 0.0)
        assertEquals("USD", parsed.currencyCode)
    }

    @Test fun `does not parse bare card digits`() {
        assertNull(BankAmountParser.parse("Compra aprobada tarjeta *1234"))
    }

    @Test fun `accepts legitimate sub peso verification charge`() {
        assertEquals(
            0.5,
            BankAmountParser.parse("Cargo por ${'$'}0.50 MXN. Saldo disponible ${'$'}1,000.00")!!.amount,
            0.0,
        )
    }

    @Test fun `currency belongs to selected amount rather than unrelated text`() {
        val parsed = BankAmountParser.parse("Saldo de recompensas USD. Compra MXN 1,234.56")!!
        assertEquals(1234.56, parsed.amount, 0.0)
        assertEquals("MXN", parsed.currencyCode)
    }

    @Test fun `a dot before three digits separates thousands`() {
        assertEquals(1_000.0, BankAmountParser.parse("Compra por $1.000 en OXXO")!!.amount, 0.0)
        assertEquals(12.5, BankAmountParser.parse("Compra por $12.5 en OXXO")!!.amount, 0.0)
        assertEquals(1_234.56, BankAmountParser.parse("Compra por $1,234.56 en OXXO")!!.amount, 0.0)
    }

    @Test fun `euros and balances written with accents are understood`() {
        assertEquals("EUR", BankAmountParser.parse("Compra de €20.00 en Madrid")!!.currencyCode)
        assertEquals(50.0, BankAmountParser.parse("Límite: MXN $9,000.00. Compra por $50.00 en OXXO")!!.amount, 0.0)
    }

    @Test fun `a labelled amount keeps its currency symbol`() {
        assertEquals("EUR", BankAmountParser.parse("Compra. Importe: 25.00 €")!!.currencyCode)
        assertEquals("MXN", BankAmountParser.parse("Compra. Importe: 25.00")!!.currencyCode)
    }
}
