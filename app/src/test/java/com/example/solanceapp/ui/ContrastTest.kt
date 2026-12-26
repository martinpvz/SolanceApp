package com.example.solanceapp.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.example.solanceapp.data.model.CardColorPalette
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.legibleUnder
import com.example.solanceapp.ui.theme.SolDarkPalette
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolanceDesign
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lo que se escribe encima de cada color de tarjeta se puede leer. */
class ContrastTest {
    private val fills = (CardColorPalette.gradients + CardColorPalette.legacy).map { Color(it.color) }

    @Test fun `secondary text reads on the slab and inside its panels`() {
        (fills.map(CardTone::of) + fills.map { CardTone.dimmed(it, SolDarkPalette.bg) }).forEach { tone ->
            listOf(tone.fill, tone.panel).forEach { back ->
                val contrast = SolanceDesign.contrast(tone.soft.compositeOver(back), back)
                assertTrue("$tone: $contrast", contrast >= 4.5f)
            }
        }
    }

    @Test fun `the text of a bar reads on any card`() = fills.forEach { fill ->
        listOf(SolInk, Color.White).forEach { ink -> assertTrue(SolanceDesign.contrast(ink, legibleUnder(ink, fill)) >= 4.5f) }
    }
}
