package com.example.solanceapp.ui

import androidx.compose.runtime.snapshots.Snapshot
import com.example.solanceapp.ui.components.MoneyDisplay
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntSize
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import com.example.solanceapp.ui.components.CreditCardView
import com.example.solanceapp.viewmodel.CardWithStats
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
        // El sol regresa a su lugar antes de aceptar otra confirmación.
        compose.mainClock.advanceTimeBy(1_000)
        slide.performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals("Con lector de pantalla basta activarlo", 2, confirmed)
    }

    @Test fun slidingAgainWhileItConfirmsDoesNothing() {
        var confirmed = 0
        compose.setContent { SolanceAppTheme(darkTheme = true) { SlideToConfirm("Desliza para registrar", "Registrar pago", { confirmed++ }, Modifier.width(360.dp)) } }
        val slide = compose.onNodeWithContentDescription("Registrar pago")
        fun drag() = slide.performTouchInput { down(Offset(60f, centerY)); repeat(10) { moveBy(Offset(62f, 0f)) }; up() }
        compose.mainClock.autoAdvance = false
        drag(); compose.mainClock.advanceTimeBy(200)
        drag(); slide.performSemanticsAction(SemanticsActions.OnClick); compose.mainClock.advanceTimeBy(200)
        assertEquals("El pago se registra una sola vez", 1, confirmed)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        drag(); compose.waitForIdle()
        assertEquals("Después vuelve a responder", 2, confirmed)
    }

    /** Las marcas de arriba se leen sobre cualquier zona de la textura, y no solo sobre su color promedio. */
    @Test fun theMarksOfEveryCardStandOut() {
        var id by mutableStateOf<String?>(null)
        compose.setContent {
            SolanceAppTheme(darkTheme = true) {
                CreditCardView(CardWithStats(SampleData.cards[0].copy(customGradientId = id), 0.0, 0.0, 0f), Modifier.width(360.dp).testTag("card"))
            }
        }
        fills.forEach { (gradient, fill) ->
            id = gradient
            compose.waitForIdle()
            val root = compose.onNodeWithTag("card").fetchSemanticsNode().root as ViewRootForTest
            val image = compose.runOnIdle { Bitmap.createBitmap(root.view.width, root.view.height, Bitmap.Config.ARGB_8888).also { root.view.draw(Canvas(it)) } }
            val ink = if (fill.luminance() > .2f) SolInk else Color.White
            // La franja entre el sol y la marca de la red, a la misma altura que ellos: ahí solo hay textura.
            val zone = buildList { for (x in (image.width * .1f).toInt() until 600 step 3) for (y in 40 until 145 step 3) if (x in 180..480) add(Color(image.getPixel(x, y))) }
            val contrasts = zone.map { SolanceDesign.contrast(ink, it) }.sorted()
            assertTrue("$gradient: ${contrasts[contrasts.size / 20]}", contrasts[contrasts.size / 20] >= 3f)
        }
    }

    /** Al entrar y al cambiar sus cifras, el monto no cambia de tamaño: lo de abajo no brinca. */
    @Test fun anAmountNeverMovesWhatIsAroundIt() {
        val sizes = mutableSetOf<IntSize>()
        var amount by mutableStateOf(9_746.0)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SolanceAppTheme(darkTheme = true) { Box(Modifier.width(300.dp)) { MoneyDisplay(amount, Modifier.onSizeChanged { sizes += it }, size = 200.sp) } }
        }
        repeat(60) { compose.mainClock.advanceTimeByFrame() }
        assertEquals("$sizes", 1, sizes.size)
        sizes.clear()
        compose.runOnUiThread { amount = 9_446.0; Snapshot.sendApplyNotifications() }
        repeat(60) { compose.mainClock.advanceTimeByFrame() }
        assertTrue("$sizes", sizes.size <= 1)
        compose.onNodeWithContentDescription("$9,446.00").assertExists()
    }

    /** Android lee mal un arco con las banderas pegadas ("0 01-1.8") y el logotipo sale deforme. */
    @Test fun logosHaveNoCompactArcs() {
        val number = Regex("[+-]?(?:\\d+\\.?\\d*|\\.\\d+)(?:e[+-]?\\d+)?")
        val sources = listOf("BrandGlyphs.kt", "NetworkMark.kt").map { java.io.File("src/main/java/com/example/solanceapp/ui/components/$it").readText() }
        val arcs = sources.flatMap { Regex("\"([Mm][^\"]{20,})\"").findAll(it).map { path -> path.groupValues[1] } }
            .flatMap { path -> Regex("[aA]([^a-zA-Z]*)").findAll(path).map { it.groupValues[1] } }
        assertTrue(arcs.isNotEmpty())
        arcs.forEach { arc ->
            val values = number.findAll(arc).map { it.value }.toList()
            assertEquals(arc, 0, values.size % 7)
            values.chunked(7).forEach { assertTrue(arc, it[3] in setOf("0", "1") && it[4] in setOf("0", "1")) }
        }
    }
}
