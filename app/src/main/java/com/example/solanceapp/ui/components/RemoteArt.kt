package com.example.solanceapp.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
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
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolSun
import kotlin.math.ceil

/**
 * Dibuja lo que el widget y las notificaciones no pueden mostrar con vistas normales: la letra de la app, los iconos y
 * los logotipos. De los textos solo se guarda la forma y quien los muestra les pone el color, para que sigan al modo
 * claro u oscuro del teléfono. Android limita cuánta memoria puede mandar un widget: la forma ocupa la cuarta parte que
 * una imagen a color, y lo que se repite entre los tamaños de un mismo widget se dibuja y se manda una sola vez.
 */
internal class RemoteArt(private val context: Context) {
    private val made = HashMap<Any, Bitmap>()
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
        color = SHAPE
    }

    private fun bitmap(key: Any, width: Float, height: Float, colors: Boolean = false, content: (Canvas) -> Unit): Bitmap = made.getOrPut(key) {
        Bitmap.createBitmap(ceil(width).toInt().coerceAtLeast(1), ceil(height).toInt().coerceAtLeast(1), if (colors) Bitmap.Config.ARGB_8888 else Bitmap.Config.ALPHA_8).also {
            it.density = metrics.densityDpi
            content(Canvas(it))
        }
    }

    private fun fits(text: String, paint: TextPaint, width: Float) = paint.measureText(text) <= width

    /** Texto en una línea. Si no cabe se corta con puntos suspensivos. */
    fun text(value: String, size: Float, weight: Int, width: Float): Bitmap {
        val paint = paint(sp(size), weight)
        val shown = TextUtils.ellipsize(value, paint, width, TextUtils.TruncateAt.END).toString()
        return bitmap(listOf(shown, size, weight), paint.measureText(shown), paint.descent() - paint.ascent()) { it.drawText(shown, 0f, -paint.ascent(), paint) }
    }

    /** El primero de [options] que quepa entero; si ninguno cabe, el último cortado. */
    fun firstThatFits(options: List<String>, size: Float, weight: Int, width: Float): Bitmap =
        text(options.firstOrNull { fits(it, paint(sp(size), weight), width) } ?: options.last(), size, weight, width)

    /** Un monto con la letra de las cifras. Nunca se corta: si no cabe, se encoge. */
    fun amount(value: String, size: Float, width: Float): Bitmap {
        val paint = paint(sp(size), 900, big = true)
        paint.measureText(value).let { if (it > width) paint.textSize *= width / it }
        val bounds = android.graphics.Rect().also { paint.getTextBounds(value, 0, value.length, it) }
        return bitmap(listOf("amount", value, paint.textSize), paint.measureText(value), bounds.height() + 2f) { it.drawText(value, 0f, 1f - bounds.top, paint) }
    }

    /** Logotipo de la red y, después, lo que se quiera decir. Sin tarjeta conocida, solo el texto. */
    fun detail(type: CardType?, value: String, width: Float): Bitmap {
        if (type == null) return text(value, 13f, 500, width)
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
        return bitmap(type to shown, mark + paint.measureText(shown), line) { canvas ->
            when (type) {
                CardType.VISA -> canvas.drawIcon(visa, 0f, middle - height * .43f, mark, height * .86f, SHAPE)
                CardType.MASTERCARD -> {
                    val r = height / 2
                    val left = Path().apply { addCircle(r, middle, r, Path.Direction.CW) }
                    val right = Path().apply { addCircle(mark - r, middle, r, Path.Direction.CW) }
                    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SHAPE }
                    canvas.drawPath(Path().apply { op(left, right, Path.Op.INTERSECT) }, fill)
                    fill.alpha = 158
                    canvas.drawPath(Path().apply { op(left, right, Path.Op.XOR) }, fill)
                }
                CardType.AMERICAN_EXPRESS -> canvas.drawText(AMEX, 0f, middle + amex.textSize * .35f, amex)
            }
            canvas.drawText(shown, mark, -paint.ascent(), paint)
        }
    }

    /** La inicial de una persona calada en un círculo y, después, lo que se quiera decir. */
    fun person(name: String, value: String, width: Float): Bitmap {
        val paint = paint(sp(13f), 500)
        val side = sp(18f)
        val gap = dp(6f)
        val initial = paint(side * .56f, 700).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR); textAlign = Paint.Align.CENTER }
        val shown = TextUtils.ellipsize(value, paint, (width - side - gap).coerceAtLeast(0f), TextUtils.TruncateAt.END).toString()
        val height = maxOf(side, paint.descent() - paint.ascent())
        return bitmap(listOf("person", name, shown), side + gap + paint.measureText(shown), height) { canvas ->
            canvas.drawCircle(side / 2, height / 2, side / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SHAPE })
            canvas.drawText(name.take(1).uppercase(), side / 2, height / 2 + initial.textSize * .36f, initial)
            canvas.drawText(shown, side + gap, height / 2 - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }

    /** Icono de la compra en un cuadro del color de su tarjeta. */
    fun tile(icon: ImageVector, fill: Color, side: Float = 38f): Bitmap {
        val size = dp(side)
        return bitmap(Triple(icon, fill, side), size, size, colors = true) { canvas ->
            canvas.drawRoundRect(0f, 0f, size, size, size * .34f, size * .34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill.toArgb() })
            val box = size * .54f
            canvas.drawIcon(icon, (size - box) / 2, (size - box) / 2, box, box, CardTone.of(fill).ink.toArgb())
        }
    }

    /** El icono suelto. */
    fun icon(icon: ImageVector, side: Float): Bitmap = dp(side).let { size -> bitmap(icon to side, size, size) { it.drawIcon(icon, 0f, 0f, size, size, SHAPE) } }

    /** El sol de la app con su «+». */
    fun sun(): Bitmap {
        val size = dp(56f)
        return bitmap("sun", size, size, colors = true) { canvas ->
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

    private companion object {
        const val AMEX = "AMEX"
        const val SHAPE = AndroidColor.WHITE
    }
}
