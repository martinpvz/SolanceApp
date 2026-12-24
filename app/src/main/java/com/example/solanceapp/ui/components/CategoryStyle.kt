package com.example.solanceapp.ui.components

import com.example.solanceapp.ui.theme.SolLilac
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.solanceapp.utils.MerchantCatalog

/**
 * Cada categoría conserva su color en listas y gráficas, y ningún color se repite. Con tantas
 * categorías el color no basta para distinguirlas: siempre va acompañado del icono y el nombre.
 */
private class CategoryStyle(val color: Color, icon: () -> ImageVector) {
    val icon by lazy(icon)
}

private val styles = mapOf(
    "Comida y Bebidas" to CategoryStyle(Color(0xFFFF8357)) { SolIcons.Food },
    "Supermercado" to CategoryStyle(Color(0xFFF5B83D)) { SolIcons.Market },
    "Transporte" to CategoryStyle(Color(0xFF4FA8FF)) { SolIcons.Transport },
    "Gasolina" to CategoryStyle(Color(0xFFFF6B6B)) { SolIcons.Fuel },
    "Entretenimiento" to CategoryStyle(Color(0xFFA68CFF)) { SolIcons.Fun },
    "Suscripciones" to CategoryStyle(Color(0xFFD77BFF)) { SolIcons.Streaming },
    "Salud" to CategoryStyle(Color(0xFF45D68B)) { SolIcons.Health },
    "Ropa y Accesorios" to CategoryStyle(Color(0xFFFF6FAE)) { SolIcons.Clothes },
    "Servicios" to CategoryStyle(Color(0xFFB9D94A)) { SolIcons.Services },
    "Tecnología" to CategoryStyle(Color(0xFF3FD0E0)) { SolIcons.Tech },
    "Viajes" to CategoryStyle(Color(0xFF7C93FF)) { SolIcons.Travel },
    "Hogar" to CategoryStyle(Color(0xFFD9A07A)) { SolIcons.Furniture },
    "Educación" to CategoryStyle(Color(0xFFE5C07B)) { SolIcons.School },
    "Belleza" to CategoryStyle(Color(0xFFFF9EC7)) { SolIcons.Beauty },
    "Deporte" to CategoryStyle(Color(0xFF2FE0B0)) { SolIcons.Sport },
    "Mascotas" to CategoryStyle(Color(0xFFC9A6FF)) { SolIcons.Pets },
    "Regalos" to CategoryStyle(Color(0xFFFF7FD1)) { SolIcons.Gift },
)

fun categoryIcon(category: String): ImageVector = styles[category]?.icon ?: SolIcons.General

internal fun badgeShape(size: Dp) = RoundedCornerShape(size * .34f)

/** Color pleno de la categoría, igual en claro y en oscuro: va detrás de un icono en tinta. */
fun categoryVivid(category: String): Color = styles[category]?.color ?: SolLilac

/** Icono de categoría sobre su color pleno. */
@Composable
fun CategoryBadge(category: String, modifier: Modifier = Modifier, size: Dp = 50.dp, fill: Color = categoryVivid(category)) =
    IconBadge(categoryIcon(category), fill, modifier, size)

/** Icono relleno en tinta sobre un color pleno: misma forma y proporción en toda la app. */
@Composable
fun IconBadge(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 50.dp) {
    val tone = litTone(color)
    Box(modifier.size(size).clip(badgeShape(size)).background(tone.fill), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * .54f), tint = tone.ink)
    }
}

/** Icono de una compra: el logotipo del comercio si se reconoce, y si no el de su categoría. Siempre en tinta sobre [fill]. */
@Composable
fun MerchantBadge(description: String, category: String, modifier: Modifier = Modifier, size: Dp = 50.dp, fill: Color = categoryVivid(category)) {
    IconBadge(merchantIcon(description, category), fill, modifier, size)
}

@Composable
internal fun merchantIcon(description: String, category: String): ImageVector =
    remember(description, category) { purchaseIcon(description, category) }

/** El mismo icono fuera de Compose, para el widget. */
internal fun purchaseIcon(description: String, category: String): ImageVector =
    MerchantCatalog.find(description)?.glyph?.let(BrandGlyphs::get) ?: categoryIcon(category)

/** "OXXO" → "O", "7-Eleven" → "7", "Home Depot" → "HD". */
internal fun brandInitials(name: String): String {
    val words = name.removePrefix("The ").split(' ', '-').filter { it.isNotEmpty() && it.lowercase() !in setOf("del", "de", "la") }
    return words.take(2).joinToString("") { it.first(Char::isLetterOrDigit).uppercase() }
        .let { if (words.size > 1 && words.first().first().isDigit()) it.take(1) else it }
}
