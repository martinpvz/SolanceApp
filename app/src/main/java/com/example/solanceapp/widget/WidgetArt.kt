package com.example.solanceapp.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import com.example.solanceapp.R
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.petalPath
import com.example.solanceapp.ui.components.visa
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolSun
import kotlin.math.ceil

/**
 * Dibuja lo que el widget no puede mostrar con vistas normales: la letra de la app, los iconos y los logotipos.
 * Los textos salen en blanco y el layout les pone el color, para que sigan al modo claro u oscuro del teléfono.
 */
internal class WidgetArt(private val context: Context) {
    private val metrics = context.resources.displayMetrics
    private val sans by lazy { context.resources.getFont(R.font.geist) }
    private val display by lazy { context.resources.getFont(R.font.big_shoulders) }

    fun dp(value: Float): Float = value * metrics.density
    // La letra grande del teléfono se respeta hasta donde cabe en una fila.
    private fun sp(value: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, metrics).coerceAtMost(dp(value) * 1.3f)

    private fun paint(size: Float, weight: Int, big: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = if (big) display else sans
        fontVariationSettings = "'wght' $weight"
        textSize = size
        color = AndroidColor.WHITE
    }

    private fun bitmap(width: Float, height: Float, content: (Canvas) -> Unit): Bitmap =
        Bitmap.createBitmap(ceil(width).toInt().coerceAtLeast(1), ceil(height).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
            it.density = metrics.densityDpi
            content(Canvas(it))
        }

    private fun fits(text: String, paint: TextPaint, width: Float) = paint.measureText(text) <= width

    /** Texto en una línea. Si no cabe se corta con puntos suspensivos. */
    fun text(value: String, size: Float, weight: Int, width: Float): Bitmap {
        val paint = paint(sp(size), weight)
        val shown = TextUtils.ellipsize(value, paint, width, TextUtils.TruncateAt.END).toString()
        return bitmap(paint.measureText(shown), paint.descent() - paint.ascent()) { it.drawText(shown, 0f, -paint.ascent(), paint) }
    }

    /** El primero de [options] que quepa entero; si ninguno cabe, el último cortado. */
    fun firstThatFits(options: List<String>, size: Float, weight: Int, width: Float): Bitmap =
        text(options.firstOrNull { fits(it, paint(sp(size), weight), width) } ?: options.last(), size, weight, width)

    /** Un monto con la letra de las cifras. Nunca se corta: si no cabe, se encoge. */
    fun amount(value: String, size: Float, width: Float): Bitmap {
        val paint = paint(sp(size), 900, big = true)
        paint.measureText(value).let { if (it > width) paint.textSize *= width / it }
        val bounds = android.graphics.Rect().also { paint.getTextBounds(value, 0, value.length, it) }
        return bitmap(paint.measureText(value), bounds.height() + 2f) { it.drawText(value, 0f, 1f - bounds.top, paint) }
    }

    /** Logotipo de la red y, después, la fecha y el estado. */
    fun detail(type: CardType, value: String, width: Float): Bitmap {
        val paint = paint(sp(13f), 500)
        val height = sp(9.5f)
        val amex = paint(height * 1.05f, 900)
        val mark = when (type) {
            CardType.VISA -> height * 2.58f
            CardType.MASTERCARD -> height * 1.58f
            CardType.AMERICAN_EXPRESS -> amex.measureText(AMEX)
        }
        val shown = TextUtils.ellipsize(" · $value", paint, (width - mark).coerceAtLeast(0f), TextUtils.TruncateAt.END).toString()
        val line = paint.descent() - paint.ascent()
        // Centro de las letras minúsculas y mayúsculas, no de la caja de la línea.
        val middle = -paint.ascent() - paint.textSize * .35f
        return bitmap(mark + paint.measureText(shown), line) { canvas ->
            when (type) {
                CardType.VISA -> canvas.drawIcon(visa, 0f, middle - height * .43f, mark, height * .86f, AndroidColor.WHITE)
                CardType.MASTERCARD -> {
                    val r = height / 2
                    val left = Path().apply { addCircle(r, middle, r, Path.Direction.CW) }
                    val right = Path().apply { addCircle(mark - r, middle, r, Path.Direction.CW) }
                    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
                    canvas.drawPath(Path().apply { op(left, right, Path.Op.INTERSECT) }, ink)
                    ink.alpha = 158
                    canvas.drawPath(Path().apply { op(left, right, Path.Op.XOR) }, ink)
                }
                CardType.AMERICAN_EXPRESS -> canvas.drawText(AMEX, 0f, middle + amex.textSize * .35f, amex)
            }
            canvas.drawText(shown, mark, -paint.ascent(), paint)
        }
    }

    /** Icono de la compra en un cuadro del color de su tarjeta. */
    fun tile(icon: ImageVector, fill: Color): Bitmap {
        val size = dp(38f)
        return bitmap(size, size) { canvas ->
            canvas.drawRoundRect(0f, 0f, size, size, size * .34f, size * .34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill.toArgb() })
            val box = size * .54f
            canvas.drawIcon(icon, (size - box) / 2, (size - box) / 2, box, box, CardTone.of(fill).ink.toArgb())
        }
    }

    /** El sol de la app con su «+». */
    fun sun(): Bitmap {
        val size = dp(56f)
        return bitmap(size, size) { canvas ->
            canvas.drawPath(petalPath(Offset(size / 2, size / 2), size / 2 / 1.13f).asAndroidPath(), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SolSun.toArgb() })
            val box = size * .42f
            canvas.drawIcon(SolIcons.Add, (size - box) / 2, (size - box) / 2, box, box, SolInk.toArgb())
        }
    }

    private fun Canvas.drawIcon(icon: ImageVector, x: Float, y: Float, width: Float, height: Float, ink: Int) {
        val base = Matrix().apply { setScale(width / icon.viewportWidth, height / icon.viewportHeight); postTranslate(x, y) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun draw(group: VectorGroup, matrix: Matrix) {
            group.forEach { node ->
                when (node) {
                    is VectorGroup -> draw(node, Matrix(matrix).apply { preTranslate(node.translationX, node.translationY) })
                    is VectorPath -> {
                        val path = node.pathData.toPath().asAndroidPath()
                        path.transform(matrix)
                        paint.color = ink
                        paint.alpha = (node.fillAlpha * 255).toInt()
                        drawPath(path, paint)
                    }
                }
            }
        }
        draw(icon.root, base)
    }

    private companion object { const val AMEX = "AMEX" }
}
