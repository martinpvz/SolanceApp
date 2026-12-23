package com.example.solanceapp.notification

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import com.example.solanceapp.ui.components.BrandGlyphs
import com.example.solanceapp.ui.components.brandInitials
import com.example.solanceapp.ui.components.categoryFill
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.ui.components.resolveCardGradient
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.utils.MerchantCatalog

/** Dibuja para las notificaciones las mismas placas que se ven en la app. */
internal object NotificationArt {
    private const val SIZE = 144

    fun merchant(description: String, category: String): Bitmap {
        val known = MerchantCatalog.find(description) ?: return badge(categoryFill(category), categoryIcon(category))
        val glyph = known.glyph?.let(BrandGlyphs::get)
        return if (glyph != null) badge(Color(known.color), glyph) else badge(Color(known.color)) { canvas ->
            val text = brandInitials(known.name)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SolanceDesign.onColor(Color(known.color)).toArgb()
                textSize = SIZE * if (text.length > 1) .40f else .52f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(text, SIZE / 2f, SIZE / 2f - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }

    fun badge(color: Color, icon: ImageVector): Bitmap = badge(color) { canvas ->
        val box = SIZE * .56f
        val matrix = Matrix().apply {
            setScale(box / icon.viewportWidth, box / icon.viewportHeight)
            postTranslate((SIZE - box) / 2, (SIZE - box) / 2)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val ink = SolanceDesign.onColor(color).toArgb()
        icon.root.forEach { node ->
            if (node !is VectorPath) return@forEach
            val path = PathParser().addPathNodes(node.pathData).toPath().asAndroidPath()
            path.transform(matrix)
            paint.color = ink
            paint.alpha = (node.fillAlpha * 255).toInt()
            canvas.drawPath(path, paint)
        }
    }

    private fun badge(color: Color, content: (Canvas) -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawRoundRect(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), SIZE * .32f, SIZE * .32f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, SIZE.toFloat(), SIZE.toFloat(),
                lerp(color, Color.White, .18f).toArgb(), color.toArgb(), Shader.TileMode.CLAMP)
        })
        content(canvas)
        return bitmap
    }

    /** Miniatura de la tarjeta con sus colores. */
    fun card(gradientId: String?): Bitmap {
        val width = 138
        val height = 90
        val colors = resolveCardGradient(gradientId)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), colors.first().toArgb(), colors.last().toArgb(), Shader.TileMode.CLAMP)
        })
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(110, 255, 255, 255) }
        canvas.drawRoundRect(16f, 22f, 44f, 44f, 6f, 6f, ink)
        canvas.drawRect(16f, 62f, 76f, 70f, ink)
        canvas.drawCircle(108f, 64f, 13f, ink)
        canvas.drawCircle(118f, 64f, 13f, ink)
        return bitmap
    }

    fun cardColor(gradientId: String?): Int = resolveCardGradient(gradientId).first().toArgb()
}
