package com.example.solanceapp.widget

import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.os.Parcel
import android.util.SizeF
import android.widget.RemoteViews
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import android.widget.FrameLayout
import com.example.solanceapp.R
import com.example.solanceapp.ui.SampleData
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class SolanceWidgetTest {
    private val context = RuntimeEnvironment.getApplication()
    private val updater = WidgetUpdater(context, mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true))
    private fun state(hide: Boolean = false, locked: Boolean = false, toReview: Int = 2) =
        WidgetState.of(SampleData.cards, SampleData.transactions, SampleData.payments, toReview, hide, locked)

    private fun draw(state: WidgetState, widthDp: Int, heightDp: Int, name: String): View {
        val view = updater.views(state, widthDp, heightDp).apply(context, FrameLayout(context))
        view.measure(View.MeasureSpec.makeMeasureSpec(widthDp * 2, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(heightDp * 2, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(image))
        File(System.getenv("RENDER_DIR") ?: "build/renders").apply { mkdirs() }.resolve("$name.png").outputStream()
            .use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return view
    }

    private fun View.header() = findViewById<View>(R.id.widget_header).contentDescription.toString()
    private fun View.rows() = findViewById<ViewGroup>(R.id.widget_rows).children.filter { it.visibility == View.VISIBLE }.toList()
    private fun View.names() = rows().map { it.contentDescription.toString() }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xhdpi") fun `it shows the purchases still to pay and fills its height`() {
        val state = state(toReview = 0)
        val pending = state.purchases.takeWhile { !it.paid }
        assertTrue(pending.isNotEmpty() && state.purchases.drop(pending.size).all { it.paid })
        assertEquals(pending.map { it.date }.sortedDescending(), pending.map { it.date })
        val view = draw(state, 357, 296, "widget")
        assertTrue(view.header().startsWith("Debes en total, $"))
        assertEquals(state.purchases.take(4).map { it.name }, view.names().map { it.substringBefore(',') })
        val rows = view.findViewById<View>(R.id.widget_rows)
        assertTrue(view.rows().last().bottom >= rows.height - 4)
        // Nada queda encimado ni cortado: el nombre termina antes del monto.
        view.rows().forEach { row ->
            val name = row.findViewById<View>(R.id.widget_name); val value = row.findViewById<View>(R.id.widget_value)
            assertTrue((name.parent as View).left + name.right <= value.left && value.right <= row.width)
            assertTrue(row.height >= (name.parent as View).height)
        }
    }

    @Test fun `in light mode it also says what is left to review`() {
        assertTrue(draw(state(), 357, 296, "widget_light").header().endsWith("2 por revisar"))
    }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xhdpi") fun `hidden amounts never reach the home screen`() {
        val view = draw(state(hide = true), 340, 210, "widget_hidden")
        assertFalse((view.names() + view.header()).any { Regex("\\d[.,]\\d").containsMatchIn(it) })
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.widget_eye).visibility)
    }

    @Test fun `with the app lock neither the eye nor the shops show`() {
        val state = state(locked = true)
        assertTrue(state.hidden)
        val view = draw(state, 340, 210, "widget_locked")
        assertEquals(View.GONE, view.findViewById<View>(R.id.widget_eye).visibility)
        assertFalse(view.names().any { row -> SampleData.transactions.any { it.description in row } })
    }

    @Test fun `it adapts to its size and to how much there is to show`() {
        assertEquals(listOf(0, 0, 1, 4, 8), listOf(0, 100, 150, 296, 900).map(updater::rowsFor))
        assertEquals(0, draw(state(), 180, 90, "widget_small").rows().size)
        val narrow = draw(state(), 190, 200, "widget_tight")
        assertEquals(2, narrow.rows().size)
        assertEquals(View.GONE, narrow.findViewById<View>(R.id.widget_eye).visibility)
        val few = state().let { it.copy(purchases = it.purchases.take(1)) }
        assertEquals(1, draw(few, 340, 296, "widget_few").rows().size)
        assertTrue(draw(WidgetState.of(emptyList(), emptyList(), emptyList(), 0, false, false), 340, 200, "widget_empty").header().startsWith("Agrega tu primera tarjeta"))
    }

    @Test @Config(fontScale = 1.6f) fun `large text stays inside its row`() {
        draw(state(), 340, 260, "widget_large").rows().forEach { row ->
            val text = row.findViewById<View>(R.id.widget_name).parent as View
            assertTrue(text.height <= row.height)
        }
    }

    /** El teléfono pide una versión por tamaño y la recibe por un canal con límite: tiene que llegar entera. */
    @Test fun `every size the phone asks for can be sent`() {
        val sizes = arrayListOf(SizeF(357f, 296f), SizeF(640f, 200f))
        val options = Bundle().apply { putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, sizes) }
        listOf(options, Bundle()).forEach {
            val parcel = Parcel.obtain()
            updater.views(state(), it).writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            val view = RemoteViews(parcel).apply(context, FrameLayout(context))
            assertTrue(view.header().startsWith("Debes en total"))
            parcel.recycle()
        }
    }

    /** Android rechaza un widget cuyas imágenes pasen de seis bytes por punto de la pantalla, sumando todos sus tamaños. */
    @Test @Config(qualifiers = "w411dp-h891dp-xxxhdpi") fun `on the sharpest screen it stays far from the limit`() {
        val many = WidgetState.of(SampleData.cards, List(8) { i -> SampleData.transactions[i % 4].copy(id = 100L + i, description = "Restaurante número $i") }, emptyList(), 2, false, false)
        val sizes = arrayListOf(SizeF(357f, 500f), SizeF(640f, 480f), SizeF(300f, 490f), SizeF(500f, 520f))
        val views = updater.views(many, Bundle().apply { putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, sizes) })
        val used = RemoteViews::class.java.getMethod("estimateMemoryUsage").invoke(views) as Int
        val limit = 6 * context.resources.displayMetrics.run { widthPixels * heightPixels }
        println("WIDGET $used de $limit")
        assertTrue("$used de $limit", used in 1..limit / 5)
    }

    @Test fun `each purchase opens its own detail`() {
        val intents = state().purchases.map { com.example.solanceapp.navigation.AppLink.pendingIntent(context, com.example.solanceapp.navigation.AppLink.TRANSACTION, it.id, it.cardId) }
        assertEquals(intents.size, intents.distinct().size)
    }
}
