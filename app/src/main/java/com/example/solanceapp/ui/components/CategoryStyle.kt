package com.example.solanceapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.utils.MerchantCatalog

/**
 * Cada categoría conserva su color en listas y gráficas, y ningún color se repite. Con tantas
 * categorías el color no basta para distinguirlas: siempre va acompañado del icono y el nombre.
 */
private class CategoryStyle(val dark: Color, val light: Color, icon: () -> ImageVector) {
    val icon by lazy(icon)
}

private val styles = mapOf(
    "Comida y Bebidas" to CategoryStyle(Color(0xFFFF8357), Color(0xFFC2410C)) { SolIcons.Food },
    "Supermercado" to CategoryStyle(Color(0xFFF5B83D), Color(0xFF946200)) { SolIcons.Market },
    "Transporte" to CategoryStyle(Color(0xFF4FA8FF), Color(0xFF1665C1)) { SolIcons.Transport },
    "Gasolina" to CategoryStyle(Color(0xFFFF6B6B), Color(0xFFB3261E)) { SolIcons.Fuel },
    "Entretenimiento" to CategoryStyle(Color(0xFFA68CFF), Color(0xFF6D45D9)) { SolIcons.Fun },
    "Suscripciones" to CategoryStyle(Color(0xFFD77BFF), Color(0xFF8B2FC9)) { SolIcons.Streaming },
    "Salud" to CategoryStyle(Color(0xFF45D68B), Color(0xFF0B7A3E)) { SolIcons.Health },
    "Ropa y Accesorios" to CategoryStyle(Color(0xFFFF6FAE), Color(0xFFBE185D)) { SolIcons.Clothes },
    "Servicios" to CategoryStyle(Color(0xFFB9D94A), Color(0xFF566B00)) { SolIcons.Services },
    "Tecnología" to CategoryStyle(Color(0xFF3FD0E0), Color(0xFF0A7285)) { SolIcons.Tech },
    "Viajes" to CategoryStyle(Color(0xFF7C93FF), Color(0xFF3B4FD0)) { SolIcons.Travel },
    "Hogar" to CategoryStyle(Color(0xFFD9A07A), Color(0xFF85512B)) { SolIcons.Furniture },
    "Educación" to CategoryStyle(Color(0xFFE5C07B), Color(0xFF7A5B12)) { SolIcons.School },
    "Belleza" to CategoryStyle(Color(0xFFFF9EC7), Color(0xFFA83268)) { SolIcons.Beauty },
    "Deporte" to CategoryStyle(Color(0xFF2FE0B0), Color(0xFF00705A)) { SolIcons.Sport },
    "Mascotas" to CategoryStyle(Color(0xFFC9A6FF), Color(0xFF6B4BA3)) { SolIcons.Pets },
    "Regalos" to CategoryStyle(Color(0xFFFF7FD1), Color(0xFFA3278A)) { SolIcons.Gift },
)

fun categoryAccent(category: String): Color =
    styles[category]?.let { if (SolanceDesign.isDark) it.dark else it.light } ?: SolanceDesign.textFaint

/** Color fijo de la categoría, para lo que no sigue el tema de la app (notificaciones). */
internal fun categoryFill(category: String): Color = styles[category]?.light ?: Color(0xFF515965)

fun categoryIcon(category: String): ImageVector = styles[category]?.icon ?: SolIcons.General

internal fun badgeShape(size: Dp) = RoundedCornerShape(size * 0.32f)

/** Icono de categoría en una placa redondeada, con una luz suave desde arriba. */
@Composable
fun CategoryBadge(category: String, modifier: Modifier = Modifier, size: Dp = 44.dp, solid: Boolean = false) {
    IconBadge(categoryIcon(category), categoryAccent(category), modifier, size, solid)
}

/** Placa de icono que usan listas, ajustes y accesos: misma forma y proporción en toda la app. */
@Composable
fun IconBadge(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 44.dp, solid: Boolean = false) {
    val shape = badgeShape(size)
    val dark = SolanceDesign.isDark
    val fill = if (solid) Brush.linearGradient(listOf(lerp(color, Color.White, .14f), color))
    else Brush.linearGradient(listOf(color.copy(alpha = if (dark) .26f else .18f), color.copy(alpha = if (dark) .10f else .08f)))
    Box(
        modifier.size(size).clip(shape).background(fill)
            .border(1.dp, color.copy(alpha = if (solid) 0f else if (dark) .16f else .10f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * 0.52f), tint = if (solid) SolanceDesign.onColor(color) else color)
    }
}

/**
 * Placa de una compra: el logotipo del comercio si se reconoce, y si no el icono de su
 * categoría. Un comercio conocido sin logotipo libre lleva su inicial sobre su color.
 */
@Composable
fun MerchantBadge(description: String, category: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val known = remember(description) { MerchantCatalog.find(description) }
    if (known == null) {
        CategoryBadge(category, modifier, size)
        return
    }
    val color = Color(known.color)
    val shape = badgeShape(size)
    Box(
        modifier.size(size).clip(shape)
            .background(Brush.linearGradient(listOf(lerp(color, Color.White, .16f), color)))
            .border(1.dp, Color.White.copy(alpha = if (SolanceDesign.isDark) .14f else .0f), shape)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        // Sobre amarillos y verdes claros, lo blanco no se lee.
        val ink = SolanceDesign.onColor(color)
        val glyph = known.glyph?.let(BrandGlyphs::get)
        if (glyph != null) Icon(glyph, null, Modifier.size(size * 0.5f), tint = ink)
        else Text(brandInitials(known.name), color = ink,
            style = TextStyle(fontSize = (size.value * if (brandInitials(known.name).length > 1) .34f else .46f).sp, fontWeight = FontWeight.ExtraBold))
    }
}

/** "OXXO" → "O", "7-Eleven" → "7", "Home Depot" → "HD". */
internal fun brandInitials(name: String): String {
    val words = name.removePrefix("The ").split(' ', '-').filter { it.isNotEmpty() && it.lowercase() !in setOf("del", "de", "la") }
    return words.take(2).joinToString("") { it.first(Char::isLetterOrDigit).uppercase() }
        .let { if (words.size > 1 && words.first().first().isDigit()) it.take(1) else it }
}
