package com.example.solanceapp.data.model

import com.example.solanceapp.R

data class CardGradient(
    val id: String,
    val name: String,
    /** Color pleno de la tarjeta: el de su placa, sus puntos y sus mosaicos. */
    val color: Long,
    /** Holográfica cuya textura lleva; las demás se dibujan en metal de su [color]. */
    val holo: String? = null,
)

object CardColorPalette {
    /** Colores que se ofrecen al crear o editar una tarjeta. */
    val gradients = listOf(
        CardGradient("holo_rose", "Holográfica rosa", 0xFFFF9BD8, "holo_rose"),
        CardGradient("holo_acid", "Holográfica menta", 0xFF7FEBC4, "holo_acid"),
        CardGradient("holo_gold", "Holográfica dorada", 0xFFFFC24A, "holo_gold"),
        CardGradient("holo_chrome", "Cromo", 0xFFCDD0E6, "holo_chrome"),
        CardGradient("solid_pink", "Rosa chicle", 0xFFFF9BD8),
        CardGradient("solid_orange", "Naranja", 0xFFFF4B2B),
        CardGradient("solid_lilac", "Lila", 0xFFC9C4FF),
        CardGradient("solid_sky", "Cielo", 0xFF7CC8FF),
        CardGradient("solid_mango", "Mango", 0xFFFFB02E),
        CardGradient("solid_mint", "Menta", 0xFF6FF0B8),
        CardGradient("solid_aqua", "Aqua", 0xFF5CE8F0),
        CardGradient("solid_melon", "Melón", 0xFFFF8F7A),
        CardGradient("solid_violet", "Violeta", 0xFFA98BFF),
        CardGradient("solid_lemon", "Limón", 0xFFFFE34A),
        CardGradient("solid_apple", "Manzana", 0xFF6EE86A),
        CardGradient("solid_ink", "Tinta", 0xFF2A2650),
    )

    /** Degradados de versiones anteriores: cada tarjeta guardada conserva su familia, ya en color vivo. */
    val legacy = listOf(
        CardGradient("blue_ocean", "Océano Azul", 0xFF4FB4FF),
        CardGradient("blue_sky", "Cielo Azul", 0xFF8FD0FF),
        CardGradient("blue_electric", "Azul Eléctrico", 0xFF6FA8FF),
        CardGradient("blue_aqua", "Azul Aqua", 0xFF55DDF0),
        CardGradient("blue_midnight", "Azul Medianoche", 0xFFA9B4FF),
        CardGradient("blue_steel", "Azul Acero", 0xFF9FD8E8),
        CardGradient("purple_royal", "Púrpura Real", 0xFFB79CFF),
        CardGradient("purple_lavender", "Lavanda", 0xFFD0A8FF),
        CardGradient("purple_cosmic", "Púrpura Cósmico", 0xFFC58BFF),
        CardGradient("purple_magenta", "Magenta", 0xFFF08CFF),
        CardGradient("purple_grape", "Uva", 0xFFBBAAFF),
        CardGradient("purple_neon", "Neón Púrpura", 0xFFFF8CF0),
        CardGradient("red_fire", "Fuego Rojo", 0xFFFF4B2B),
        CardGradient("red_ruby", "Rubí", 0xFFFF5C7A),
        CardGradient("red_crimson", "Carmesí", 0xFFFF6A5A),
        CardGradient("pink_rose", "Rosa", 0xFFFF8AC4),
        CardGradient("pink_sunset", "Atardecer Rosa", 0xFFFFA3D7),
        CardGradient("pink_coral", "Coral", 0xFFFF8F9C),
        CardGradient("orange_flame", "Llama Naranja", 0xFFFF6A1F),
        CardGradient("orange_sunset", "Atardecer Naranja", 0xFFFF8440),
        CardGradient("orange_tangerine", "Mandarina", 0xFFFFA24D),
        CardGradient("yellow_gold", "Oro", 0xFFFFB92E),
        CardGradient("yellow_amber", "Ámbar", 0xFFFFC93D),
        CardGradient("yellow_sun", "Sol", 0xFFFFE14A),
        CardGradient("green_emerald", "Esmeralda", 0xFF4FE6A2),
        CardGradient("green_forest", "Bosque", 0xFF6EE86A),
        CardGradient("green_mint", "Menta", 0xFF7FF0C8),
        CardGradient("green_lime", "Lima", 0xFFB9F23C),
        CardGradient("green_teal", "Verde Azulado", 0xFF4FE0CC),
        CardGradient("green_sage", "Verde Salvia", 0xFFA5F5C4),
        CardGradient("cyan_ocean", "Cian Océano", 0xFF46D9F2),
        CardGradient("cyan_sky", "Cian Cielo", 0xFF7DEBFF),
        CardGradient("teal_tropical", "Teal Tropical", 0xFF3FE0C0),
        CardGradient("teal_deep", "Teal Profundo", 0xFF74EBDD),
        CardGradient("brown_chocolate", "Chocolate", 0xFFFF9E6B),
        CardGradient("brown_coffee", "Café", 0xFFF2C15A),
        CardGradient("brown_copper", "Cobre", 0xFFFF8552),
        CardGradient("brown_caramel", "Caramelo", 0xFFFFC069),
        CardGradient("gray_slate", "Pizarra", 0xFFCDD0E6, "holo_chrome"),
        CardGradient("gray_graphite", "Grafito", 0xFFCDD0E6, "holo_chrome"),
        CardGradient("gray_silver", "Plata", 0xFFCDD0E6, "holo_chrome"),
        CardGradient("gray_charcoal", "Carbón", 0xFFCDD0E6, "holo_chrome"),
        CardGradient("black_carbon", "Carbono Negro", 0xFFCDD0E6, "holo_chrome"),
        CardGradient("black_onyx", "Ónix", 0xFFCDD0E6, "holo_chrome"),
        CardGradient("gradient_sunset", "Atardecer", 0xFFFFC24A, "holo_gold"),
        CardGradient("gradient_rainbow", "Arcoíris", 0xFFFF9BD8, "holo_rose"),
        CardGradient("gradient_ocean", "Océano Profundo", 0xFF7FEBC4, "holo_acid"),
        CardGradient("gradient_aurora", "Aurora", 0xFF7FEBC4, "holo_acid"),
        CardGradient("gradient_volcano", "Volcán", 0xFFFFC24A, "holo_gold"),
        CardGradient("gradient_galaxy", "Galaxia", 0xFFFF9BD8, "holo_rose"),
        CardGradient("gradient_forest", "Bosque Encantado", 0xFF7FEBC4, "holo_acid"),
        CardGradient("gradient_candy", "Dulce", 0xFFFF9BD8, "holo_rose"),
        CardGradient("gradient_peachy", "Durazno", 0xFFFFC24A, "holo_gold"),
        CardGradient("gradient_mojito", "Mojito", 0xFF7FEBC4, "holo_acid"),
        CardGradient("gradient_cherry", "Cereza", 0xFFFF9BD8, "holo_rose"),
        CardGradient("gradient_winter", "Invierno", 0xFFCDD0E6, "holo_chrome"),
        CardGradient("gradient_premium", "Premium", 0xFFFFC24A, "holo_gold"),
        CardGradient("gradient_platinum", "Platino", 0xFFCDD0E6, "holo_chrome"),
    )

    private val byId = (gradients + legacy).associateBy { it.id }

    /** Imagen de las tarjetas holográficas; nulo en las demás. */
    fun texture(id: String?): Int? = when (byId[id]?.holo) {
        "holo_rose" -> R.drawable.holo_rose
        "holo_acid" -> R.drawable.holo_acid
        "holo_gold" -> R.drawable.holo_gold
        "holo_chrome" -> R.drawable.holo_chrome
        else -> null
    }

    fun getGradientById(id: String?): CardGradient? = byId[id]
}
