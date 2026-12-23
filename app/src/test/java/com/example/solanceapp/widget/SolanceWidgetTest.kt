package com.example.solanceapp.widget

import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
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

    private fun draw(state: WidgetState, rows: Int, heightDp: Int, name: String): View {
        val view = updater.views(state, rows).apply(context, FrameLayout(context))
        view.measure(View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(heightDp * 2, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        Canvas(image).apply { drawColor(android.graphics.Color.GRAY) }.also(view::draw)
        File(System.getenv("RENDER_DIR") ?: "build/renders").apply { mkdirs() }.resolve("$name.png").outputStream()
            .use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return view
    }

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    @Test fun `it shows the debt and the next payments`() {
        val view = draw(state(), 3, 210, "widget")
        assertTrue(view.text(R.id.widget_total).startsWith("$"))
        assertTrue(view.text(R.id.widget_name1).startsWith("Oro diario"))
        assertEquals("2 por revisar", view.text(R.id.widget_review))
        assertEquals(View.GONE, view.findViewById<View>(R.id.widget_row3).visibility)
    }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xhdpi") fun `hidden amounts never reach the home screen`() {
        val view = draw(state(hide = true), 3, 210, "widget_hidden")
        val texts = listOf(R.id.widget_total, R.id.widget_used, R.id.widget_value1, R.id.widget_value2, R.id.widget_name1).map { view.text(it) }
        // Los días que faltan sí se ven; ningún importe ni porcentaje.
        assertFalse(texts.any { it.contains('%') || Regex("\\d[.,]\\d").containsMatchIn(it) })
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.widget_eye).visibility)
    }

    @Test fun `with the app lock the eye is gone`() {
        val state = state(locked = true)
        assertTrue(state.hidden)
        val view = draw(state, 0, 104, "widget_small")
        assertEquals(View.GONE, view.findViewById<View>(R.id.widget_eye).visibility)
    }

    @Test fun `the rows depend on the height`() {
        fun rows(height: Int) = updater.rowsFor(Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, height) })
        assertEquals(listOf(3, 0, 1, 4), listOf(rows(0), rows(100), rows(150), rows(400)))
        // Con un solo renglón manda lo que falta por revisar; sin nada por revisar, el próximo pago.
        val tight = draw(state(), 1, 140, "widget_tight")
        assertEquals(View.VISIBLE to View.GONE, tight.findViewById<View>(R.id.widget_review).visibility to tight.findViewById<View>(R.id.widget_row1).visibility)
        assertEquals(View.VISIBLE, draw(state(toReview = 0), 1, 140, "widget_tight_payment").findViewById<View>(R.id.widget_row1).visibility)
    }
}
