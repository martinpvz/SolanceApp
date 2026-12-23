package com.example.solanceapp.data.model

import androidx.compose.ui.graphics.Color
import com.example.solanceapp.R

data class CardGradient(
    val id: String,
    val name: String,
    val primaryColor: Long,
    val secondaryColor: Long
)

object CardColorPalette {
    val gradients = listOf(
        // Holográficas: textura propia, ver [texture]
        CardGradient("holo_rose", "Holográfica rosa", 0xFFFF9BD8, 0xFFFF9BD8),
        CardGradient("holo_acid", "Holográfica menta", 0xFF7FEBC4, 0xFF7FEBC4),
        CardGradient("holo_gold", "Holográfica dorada", 0xFFFFC24A, 0xFFFFC24A),
        CardGradient("holo_chrome", "Cromo", 0xFFCDD0E6, 0xFFCDD0E6),

        // Sólidas
        CardGradient("solid_pink", "Rosa chicle", 0xFFFF9BD8, 0xFFFF9BD8),
        CardGradient("solid_orange", "Naranja", 0xFFFF4B2B, 0xFFFF4B2B),
        CardGradient("solid_lilac", "Lila", 0xFFC9C4FF, 0xFFC9C4FF),
        CardGradient("solid_sky", "Cielo", 0xFF7CC8FF, 0xFF7CC8FF),
        CardGradient("solid_mango", "Mango", 0xFFFFB02E, 0xFFFFB02E),
        CardGradient("solid_ink", "Tinta", 0xFF2A2650, 0xFF2A2650),

        // Blues
        CardGradient("blue_ocean", "Océano Azul", 0xFF0077B6, 0xFF023E8A),
        CardGradient("blue_sky", "Cielo Azul", 0xFF4A90E2, 0xFF1565C0),
        CardGradient("blue_electric", "Azul Eléctrico", 0xFF2196F3, 0xFF0D47A1),
        CardGradient("blue_aqua", "Azul Aqua", 0xFF00B4D8, 0xFF0077B6),
        CardGradient("blue_midnight", "Azul Medianoche", 0xFF1E3A8A, 0xFF0F172A),
        CardGradient("blue_steel", "Azul Acero", 0xFF607D8B, 0xFF37474F),
        
        // Purples & Violets
        CardGradient("purple_royal", "Púrpura Real", 0xFF6B46C1, 0xFF4C1D95),
        CardGradient("purple_lavender", "Lavanda", 0xFF9333EA, 0xFF6B21A8),
        CardGradient("purple_cosmic", "Púrpura Cósmico", 0xFF7E22CE, 0xFF581C87),
        CardGradient("purple_magenta", "Magenta", 0xFFD946EF, 0xFF9333EA),
        CardGradient("purple_grape", "Uva", 0xFF8B5CF6, 0xFF6D28D9),
        CardGradient("purple_neon", "Neón Púrpura", 0xFFBF40BF, 0xFF8B008B),
        
        // Reds & Pinks
        CardGradient("red_fire", "Fuego Rojo", 0xFFDC2626, 0xFF991B1B),
        CardGradient("red_ruby", "Rubí", 0xFFE11D48, 0xFF9F1239),
        CardGradient("red_crimson", "Carmesí", 0xFFEF4444, 0xFFB91C1C),
        CardGradient("pink_rose", "Rosa", 0xFFEC4899, 0xFFBE185D),
        CardGradient("pink_sunset", "Atardecer Rosa", 0xFFF472B6, 0xFFDB2777),
        CardGradient("pink_coral", "Coral", 0xFFFB7185, 0xFFE11D48),
        
        // Oranges & Yellows
        CardGradient("orange_flame", "Llama Naranja", 0xFFEA580C, 0xFFC2410C),
        CardGradient("orange_sunset", "Atardecer Naranja", 0xFFF97316, 0xFFEA580C),
        CardGradient("orange_tangerine", "Mandarina", 0xFFFB923C, 0xFFF97316),
        CardGradient("yellow_gold", "Oro", 0xFFF59E0B, 0xFFD97706),
        CardGradient("yellow_amber", "Ámbar", 0xFFFBBF24, 0xFFF59E0B),
        CardGradient("yellow_sun", "Sol", 0xFFFACC15, 0xFFEAB308),
        
        // Greens
        CardGradient("green_emerald", "Esmeralda", 0xFF10B981, 0xFF059669),
        CardGradient("green_forest", "Bosque", 0xFF22C55E, 0xFF16A34A),
        CardGradient("green_mint", "Menta", 0xFF34D399, 0xFF10B981),
        CardGradient("green_lime", "Lima", 0xFF84CC16, 0xFF65A30D),
        CardGradient("green_teal", "Verde Azulado", 0xFF14B8A6, 0xFF0F766E),
        CardGradient("green_sage", "Verde Salvia", 0xFF6EE7B7, 0xFF34D399),
        
        // Cyans & Teals
        CardGradient("cyan_ocean", "Cian Océano", 0xFF06B6D4, 0xFF0891B2),
        CardGradient("cyan_sky", "Cian Cielo", 0xFF22D3EE, 0xFF06B6D4),
        CardGradient("teal_tropical", "Teal Tropical", 0xFF14B8A6, 0xFF0D9488),
        CardGradient("teal_deep", "Teal Profundo", 0xFF2DD4BF, 0xFF14B8A6),
        
        // Browns & Warm Tones
        CardGradient("brown_chocolate", "Chocolate", 0xFF92400E, 0xFF78350F),
        CardGradient("brown_coffee", "Café", 0xFFA16207, 0xFF92400E),
        CardGradient("brown_copper", "Cobre", 0xFFEA580C, 0xFF9A3412),
        CardGradient("brown_caramel", "Caramelo", 0xFFF59E0B, 0xFFD97706),
        
        // Grays & Neutrals
        CardGradient("gray_slate", "Pizarra", 0xFF475569, 0xFF334155),
        CardGradient("gray_graphite", "Grafito", 0xFF6B7280, 0xFF4B5563),
        CardGradient("gray_silver", "Plata", 0xFF9CA3AF, 0xFF6B7280),
        CardGradient("gray_charcoal", "Carbón", 0xFF374151, 0xFF1F2937),
        CardGradient("black_carbon", "Carbono Negro", 0xFF1F2937, 0xFF111827),
        CardGradient("black_onyx", "Ónix", 0xFF18181B, 0xFF09090B),
        
        // Special Gradients (multi-tone)
        CardGradient("gradient_sunset", "Atardecer", 0xFFFF6B6B, 0xFFFFA500),
        CardGradient("gradient_rainbow", "Arcoíris", 0xFFE91E63, 0xFF9C27B0),
        CardGradient("gradient_ocean", "Océano Profundo", 0xFF006994, 0xFF00D4FF),
        CardGradient("gradient_aurora", "Aurora", 0xFF00FFA3, 0xFF00B8D4),
        CardGradient("gradient_volcano", "Volcán", 0xFFFF6B00, 0xFFFF0000),
        CardGradient("gradient_galaxy", "Galaxia", 0xFF4A00E0, 0xFF8E2DE2),
        CardGradient("gradient_forest", "Bosque Encantado", 0xFF134E5E, 0xFF71B280),
        CardGradient("gradient_candy", "Dulce", 0xFFFF0844, 0xFFFFB199),
        CardGradient("gradient_peachy", "Durazno", 0xFFED4264, 0xFFFFEDBC),
        CardGradient("gradient_mojito", "Mojito", 0xFF1D976C, 0xFF93F9B9),
        CardGradient("gradient_cherry", "Cereza", 0xFFEB3349, 0xFFF45C43),
        CardGradient("gradient_winter", "Invierno", 0xFFE0EAFC, 0xFFCFDEF3),
        CardGradient("gradient_premium", "Premium", 0xFFFFD700, 0xFFDAA520),
        CardGradient("gradient_platinum", "Platino", 0xFFE5E5E5, 0xFFB8B8B8),
    )
    
    /** Imagen de las tarjetas holográficas; nulo en las demás. */
    fun texture(id: String?): Int? = when (id) {
        "holo_rose" -> R.drawable.holo_rose
        "holo_acid" -> R.drawable.holo_acid
        "holo_gold" -> R.drawable.holo_gold
        "holo_chrome" -> R.drawable.holo_chrome
        else -> null
    }

    fun getGradientById(id: String?): CardGradient? {
        return gradients.find { it.id == id }
    }
}
