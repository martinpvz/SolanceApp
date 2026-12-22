package com.example.solanceapp.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.solanceapp.ui.theme.SolanceDesign

/**
 * Cada categoría conserva su color en listas y gráficas, y ningún color se repite. Con tantas
 * categorías el color no basta para distinguirlas: siempre va acompañado del icono y el nombre.
 */
private class CategoryStyle(val dark: Color, val light: Color, val icon: ImageVector)

private val styles = mapOf(
    "Comida y Bebidas" to CategoryStyle(Color(0xFFFF8357), Color(0xFFC2410C), Icons.Default.Restaurant),
    "Supermercado" to CategoryStyle(Color(0xFFF5B83D), Color(0xFF946200), Icons.Default.ShoppingCart),
    "Transporte" to CategoryStyle(Color(0xFF4FA8FF), Color(0xFF1665C1), Icons.Default.DirectionsCar),
    "Entretenimiento" to CategoryStyle(Color(0xFFA68CFF), Color(0xFF6D45D9), Icons.Default.MusicNote),
    "Salud" to CategoryStyle(Color(0xFF45D68B), Color(0xFF0B7A3E), Icons.Default.LocalHospital),
    "Ropa y Accesorios" to CategoryStyle(Color(0xFFFF6FAE), Color(0xFFBE185D), Icons.Default.Checkroom),
    "Servicios" to CategoryStyle(Color(0xFFB9D94A), Color(0xFF566B00), Icons.Default.Build),
    "Tecnología" to CategoryStyle(Color(0xFF3FD0E0), Color(0xFF0A7285), Icons.Default.PhoneIphone),
    "Viajes" to CategoryStyle(Color(0xFF7C93FF), Color(0xFF3B4FD0), Icons.Default.Flight),
    "Hogar" to CategoryStyle(Color(0xFFD9A07A), Color(0xFF85512B), Icons.Default.Home),
    "Educación" to CategoryStyle(Color(0xFFE58CF0), Color(0xFF9630A6), Icons.Default.School),
)

fun categoryAccent(category: String): Color =
    styles[category]?.let { if (SolanceDesign.isDark) it.dark else it.light } ?: SolanceDesign.textFaint

fun categoryIcon(category: String): ImageVector = styles[category]?.icon ?: Icons.Default.Sell
