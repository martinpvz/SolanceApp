package com.example.solanceapp.ui

import com.example.solanceapp.ui.theme.SolSun
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolSky
import com.example.solanceapp.ui.theme.SolMint
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.SolLime
import com.example.solanceapp.ui.theme.SolPink
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.example.solanceapp.data.model.CardColorPalette
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.SlideToConfirm
import com.example.solanceapp.ui.components.cardFills
import com.example.solanceapp.ui.components.cardColor
import com.example.solanceapp.ui.theme.SolBrands
import com.example.solanceapp.ui.theme.SolDarkPalette
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolanceAppTheme
import com.example.solanceapp.ui.theme.SolanceDesign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Los colores fuertes solo sirven si se pueden leer: aquí se comprueba cada combinación. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class BrandTest {
    @get:Rule val compose = createComposeRule()

    private val fills = (listOf(null) + (CardColorPalette.gradients + CardColorPalette.legacy).map { it.id }.distinct()).map { it to cardColor(it) }

    private fun assertReadable(what: String, a: Color, b: Color, min: Float = 4.5f) {
        val contrast = SolanceDesign.contrast(a, b)
        assertTrue("$what: contraste $contrast", contrast >= min)
    }

    @Test fun everyPairIsReadable() = SolBrands.forEach {
        assertReadable("${it.label}, monto sobre el fondo", it.pop, it.field)
        assertReadable("${it.label}, blanco sobre el fondo", Color.White, it.field)
        assertReadable("${it.label}, blanco sobre el riel", Color.White, it.deep)
        assertReadable("${it.label}, tinta sobre el botón", SolInk, it.pop)
        assertReadable("${it.label}, monto en oscuro", it.pop, SolDarkPalette.bg)
    }

    @Test fun everyCardToneIsReadable() = fills.forEach { (id, fill) ->
        val tone = CardTone.of(fill)
        assertReadable("$id encendida", tone.ink, tone.fill)
        assertReadable("$id, campos", tone.ink, tone.panel)
        listOf(.14f, .18f, .28f, .38f, .48f, .55f).forEach { assertReadable("$id, mosaico $it", tone.ink, tone.pale(it)) }
        val low = CardTone.dimmed(fill, SolDarkPalette.bg)
        assertReadable("$id apagada", low.ink, low.fill)
    }

    @Test fun everyTileIsReadable() = listOf(SolPink, SolLime, SolOrange, SolMint, SolSky, SolLilac, SolSun).forEach { fill ->
        listOf(CardTone.of(fill), CardTone.dimmed(fill, SolDarkPalette.bg)).forEach { tone ->
            assertReadable("$fill", tone.ink, tone.fill)
            assertReadable("$fill, panel", tone.ink, tone.panel)
            assertReadable("$fill, parte vacía", tone.ink, tone.pale(.55f))
        }
    }

    @Test fun cardsWithTheSameColorAreToldApart() {
        fun distance(a: Color, b: Color): Float {
            val x = a.convert(ColorSpaces.Oklab); val y = b.convert(ColorSpaces.Oklab)
            return kotlin.math.sqrt((x.red - y.red).let { it * it } + (x.green - y.green).let { it * it } + (x.blue - y.blue).let { it * it })
        }
        val backgrounds = SolBrands.map { it.field } + SolDarkPalette.bg
        fills.forEach { (id, _) ->
            val cards = (1L..4L).map { SampleData.cards[0].copy(id = it, customGradientId = id) }
            backgrounds.forEach { background ->
                val shown = cardFills(cards, background).values + background
                shown.forEachIndexed { i, a -> shown.drop(i + 1).forEach { b -> assertTrue("$id sobre $background", distance(a, b) > .05f) } }
            }
        }
        // Agregar otra tarjeta no le cambia el color a las que ya estaban.
        val before = cardFills(SampleData.cards, backgrounds[0])
        val after = cardFills(SampleData.cards + SampleData.cards[0].copy(id = 99), backgrounds[0])
        assertEquals(before, after - 99L)
    }

    @Test fun aPaymentNeedsTheWholeSlide() {
        var confirmed = 0
        compose.setContent { SolanceAppTheme(darkTheme = true) { SlideToConfirm("Desliza para registrar", "Registrar pago", { confirmed++ }, Modifier.width(360.dp)) } }
        val slide = compose.onNodeWithContentDescription("Registrar pago")
        fun drag(dx: Float) { slide.performTouchInput { down(Offset(60f, centerY)); repeat(10) { moveBy(Offset(dx / 10, 0f)) }; up() }; compose.waitForIdle() }

        slide.performTouchInput { down(Offset(60f, centerY)); up() }
        compose.waitForIdle()
        assertEquals("Un toque no registra", 0, confirmed)
        drag(260f)
        assertEquals("A medio camino tampoco", 0, confirmed)
        drag(620f)
        assertEquals(1, confirmed)
        slide.performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals("Con lector de pantalla basta activarlo", 2, confirmed)
    }
}
