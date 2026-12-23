package com.example.solanceapp.utils

import java.text.Normalizer
import java.util.Locale

/** Comercio reconocido. [glyph] es el nombre de su logotipo en BrandGlyphs, si existe. */
class KnownMerchant(val name: String, val category: String, val color: Long, val glyph: String?, vararg val keywords: String)

/** Comercio de un cargo, con nombre legible. */
data class ResolvedMerchant(val name: String, val category: String?, val known: KnownMerchant?)

/**
 * Traduce el texto con que un banco describe un comercio ("MERPAGO*SPOTIFY 23 MEX") a un
 * nombre legible y una categoría sugerida. Es una lista local: no consulta ningún servicio.
 */
object MerchantCatalog {
    private const val FOOD = "Comida y Bebidas"
    private const val MARKET = "Supermercado"
    private const val TRANSPORT = "Transporte"
    private const val FUEL = "Gasolina"
    private const val FUN = "Entretenimiento"
    private const val SERVICES = "Servicios"
    private const val SUBS = "Suscripciones"
    private const val HEALTH = "Salud"
    private const val CLOTHES = "Ropa y Accesorios"
    private const val SCHOOL = "Educación"
    private const val TECH = "Tecnología"
    private const val TRAVEL = "Viajes"
    private const val HOME = "Hogar"
    private const val BEAUTY = "Belleza"
    private const val SPORT = "Deporte"
    private const val PETS = "Mascotas"
    private const val GENERAL = "General"

    private fun m(name: String, category: String, color: Long, glyph: String?, vararg keywords: String) =
        KnownMerchant(name, category, color, glyph, *keywords)

    val merchants: List<KnownMerchant> = listOf(
        // Tiendas y supermercados
        m("OXXO Gas", FUEL, 0xFFE4002B, null, "oxxo gas"),
        m("OXXO", MARKET, 0xFFE4002B, null, "oxxo"),
        m("7-Eleven", MARKET, 0xFF00704A, null, "7 eleven", "seven eleven", "7eleven"),
        m("Walmart", MARKET, 0xFF0053E2, null, "walmart", "wal mart", "walmex"),
        m("Bodega Aurrera", MARKET, 0xFF00843D, null, "bodega aurrera", "aurrera"),
        m("Soriana", MARKET, 0xFFD52B1E, null, "soriana"),
        m("Chedraui", MARKET, 0xFFF36F21, null, "chedraui"),
        m("La Comer", MARKET, 0xFFE4002B, null, "la comer", "fresko", "city market"),
        m("Costco", MARKET, 0xFFE31837, null, "costco"),
        m("Sam's Club", MARKET, 0xFF0060A9, null, "sams club", "sam s club", "sams"),
        m("H-E-B", MARKET, 0xFFDC1E35, null, "heb", "h e b"),
        m("S-Mart", MARKET, 0xFFE4002B, null, "s mart"),
        m("Circle K", MARKET, 0xFFDA291C, null, "circle k"),
        m("Tiendas 3B", MARKET, 0xFFD71920, null, "tiendas 3b", "tienda 3b", "3b"),
        // Comida
        m("Uber Eats", FOOD, 0xFF06C167, "ubereats", "uber eats", "ubereats"),
        m("DiDi Food", FOOD, 0xFFFF6B35, null, "didi food", "didifood"),
        m("Rappi", FOOD, 0xFFFF441F, null, "rappi"),
        m("Starbucks", FOOD, 0xFF006241, "starbucks", "starbucks", "sbux"),
        m("McDonald's", FOOD, 0xFFDA291C, "mcdonalds", "mcdonald", "mcdonalds", "arcos dorados"),
        m("Burger King", FOOD, 0xFFD62300, "burgerking", "burger king"),
        m("KFC", FOOD, 0xFFE4002B, "kfc", "kfc", "kentucky"),
        m("Domino's", FOOD, 0xFF006491, null, "domino s", "dominos"),
        m("Little Caesars", FOOD, 0xFFFF6000, null, "little caesar", "little caesars"),
        m("Pizza Hut", FOOD, 0xFFEE3A43, null, "pizza hut"),
        m("Subway", FOOD, 0xFF008C15, null, "subway"),
        m("Carl's Jr.", FOOD, 0xFFE4002B, null, "carl s jr", "carls jr"),
        m("Vips", FOOD, 0xFFE4002B, null, "vips"),
        m("Toks", FOOD, 0xFFB5121B, null, "toks"),
        m("Sanborns", FOOD, 0xFFB5121B, null, "sanborns"),
        m("Krispy Kreme", FOOD, 0xFF00704A, null, "krispy kreme"),
        m("El Globo", FOOD, 0xFF6B3A1E, null, "el globo"),
        // Transporte y gasolina
        m("Uber", TRANSPORT, 0xFF000000, "uber", "uber", "uber trip"),
        m("DiDi", TRANSPORT, 0xFFFF6B35, null, "didi", "ridedidi"),
        m("Metrobús", TRANSPORT, 0xFFC8102E, null, "metrobus"),
        m("Cabify", TRANSPORT, 0xFF7145D6, null, "cabify"),
        m("inDrive", TRANSPORT, 0xFF7BA800, null, "indrive", "in drive"),
        m("ADO", TRAVEL, 0xFFC8102E, null, "ado", "mobility ado"),
        m("Pase", TRANSPORT, 0xFF0F5CA8, null, "telepeaje", "televia", "tag pase"),
        m("Pemex", FUEL, 0xFF006847, null, "pemex"),
        m("BP", FUEL, 0xFF007F3B, null, "bp"),
        m("Shell", FUEL, 0xFFDD1D21, "shell", "shell"),
        m("Mobil", FUEL, 0xFF0C479D, null, "mobil"),
        // Suscripciones
        m("Netflix", SUBS, 0xFFE50914, "netflix", "netflix"),
        m("Spotify", SUBS, 0xFF1DB954, "spotify", "spotify"),
        m("YouTube", SUBS, 0xFFFF0000, "youtube", "youtube", "youtubepremium", "google youtube"),
        m("Disney+", SUBS, 0xFF113CCF, null, "disney", "disneyplus", "disney plus"),
        m("Max", SUBS, 0xFF002BE7, "hbomax", "hbo max", "hbomax", "help max com", "max com"),
        m("Prime Video", SUBS, 0xFF1A98FF, null, "prime video", "primevideo", "amazon prime", "amazonprime"),
        m("Paramount+", SUBS, 0xFF0064FF, "paramountplus", "paramount"),
        m("Crunchyroll", SUBS, 0xFFFF5E00, "crunchyroll", "crunchyroll"),
        m("ViX", SUBS, 0xFFFF5A00, null, "vix"),
        m("Apple Music", SUBS, 0xFFFA243C, "applemusic", "apple music"),
        m("Apple", SUBS, 0xFF1D1D1F, "apple", "apple com bill", "itunes", "apple"),
        m("iCloud", SUBS, 0xFF3693F3, "icloud", "icloud"),
        m("Google", SUBS, 0xFF4285F4, "google", "google", "google one", "google storage"),
        m("ChatGPT", SUBS, 0xFF10A37F, null, "openai", "chatgpt"),
        m("Claude", SUBS, 0xFFD97757, "claude", "claude ai", "anthropic"),
        m("Canva", SUBS, 0xFF00A5AF, null, "canva"),
        m("Notion", SUBS, 0xFF1F1F1F, "notion", "notion"),
        m("Figma", SUBS, 0xFFF24E1E, "figma", "figma"),
        m("GitHub", SUBS, 0xFF181717, "github", "github"),
        m("Adobe", SUBS, 0xFFED2224, null, "adobe"),
        m("Microsoft", SUBS, 0xFF0067B8, null, "microsoft", "msft"),
        m("Dropbox", SUBS, 0xFF0061FF, "dropbox", "dropbox"),
        m("Zoom", SUBS, 0xFF0B5CFF, "zoom", "zoom us", "zoom"),
        m("Patreon", SUBS, 0xFF1A1A1A, "patreon", "patreon"),
        m("Audible", SUBS, 0xFFF8991C, "audible", "audible"),
        m("Deezer", SUBS, 0xFFA238FF, "deezer", "deezer"),
        m("Tidal", SUBS, 0xFF1A1A1A, "tidal", "tidal"),
        m("NordVPN", SUBS, 0xFF4687FF, "nordvpn", "nordvpn"),
        m("Discord", SUBS, 0xFF5865F2, "discord", "discord"),
        m("Telegram", SUBS, 0xFF26A5E4, "telegram", "telegram"),
        m("X", SUBS, 0xFF1A1A1A, "x", "x corp", "twitter"),
        // Entretenimiento
        m("Cinépolis", FUN, 0xFF0B4EA2, null, "cinepolis"),
        m("Cinemex", FUN, 0xFFB5121B, null, "cinemex"),
        m("Ticketmaster", FUN, 0xFF026CDF, null, "ticketmaster"),
        m("PlayStation", FUN, 0xFF0070D1, "playstation", "playstation", "sony interactive"),
        m("Xbox", FUN, 0xFF107C10, null, "xbox"),
        m("Nintendo", FUN, 0xFFE60012, null, "nintendo"),
        m("Steam", FUN, 0xFF1B2838, "steam", "steam", "steamgames"),
        m("Epic Games", FUN, 0xFF2A2A2A, "epicgames", "epic games"),
        m("Twitch", FUN, 0xFF9146FF, "twitch", "twitch"),
        // Servicios
        m("CFE", SERVICES, 0xFF00843D, null, "cfe", "comision federal"),
        m("Telmex", SERVICES, 0xFF0057B8, null, "telmex"),
        m("Telcel", SERVICES, 0xFF002B7F, null, "telcel"),
        m("AT&T", SERVICES, 0xFF0082C4, null, "at t", "att"),
        m("Movistar", SERVICES, 0xFF0B9BD7, "movistar", "movistar"),
        m("izzi", SERVICES, 0xFFE6007E, null, "izzi"),
        m("Totalplay", SERVICES, 0xFF5B2D8E, null, "totalplay", "total play"),
        m("Megacable", SERVICES, 0xFF0065B3, null, "megacable"),
        m("Naturgy", SERVICES, 0xFFE57200, null, "naturgy"),
        // Compras
        m("Amazon", TECH, 0xFF232F3E, null, "amazon", "amzn", "amz"),
        m("Mercado Libre", GENERAL, 0xFF2D3277, null, "mercado libre", "mercadolibre"),
        m("Liverpool", CLOTHES, 0xFFE10098, null, "liverpool"),
        m("Palacio de Hierro", CLOTHES, 0xFFB8860B, null, "palacio de hierro", "palacio hierro"),
        m("Coppel", HOME, 0xFF0A4DA2, null, "coppel"),
        m("Elektra", HOME, 0xFFE4002B, null, "elektra"),
        m("Sears", CLOTHES, 0xFF006FB9, null, "sears"),
        m("Suburbia", CLOTHES, 0xFF8E2A8B, null, "suburbia"),
        m("Zara", CLOTHES, 0xFF1A1A1A, "zara", "zara"),
        m("H&M", CLOTHES, 0xFFE50010, null, "h m", "hm com"),
        m("Bershka", CLOTHES, 0xFF1A1A1A, null, "bershka"),
        m("Pull&Bear", CLOTHES, 0xFF1A1A1A, null, "pull bear", "pull and bear"),
        m("C&A", CLOTHES, 0xFF004B93, null, "c a"),
        m("Shein", CLOTHES, 0xFF1A1A1A, null, "shein"),
        m("Temu", GENERAL, 0xFFFB7701, null, "temu"),
        m("AliExpress", GENERAL, 0xFFFF4747, "aliexpress", "aliexpress"),
        m("eBay", GENERAL, 0xFFE53238, "ebay", "ebay"),
        m("Nike", SPORT, 0xFF1A1A1A, "nike", "nike"),
        m("Adidas", SPORT, 0xFF1A1A1A, "adidas", "adidas"),
        m("Puma", SPORT, 0xFF1A1A1A, "puma", "puma"),
        m("Decathlon", SPORT, 0xFF3643BA, null, "decathlon"),
        m("Martí", SPORT, 0xFFE4002B, null, "deportes marti", "marti autentica"),
        m("Smart Fit", SPORT, 0xFFD99A00, null, "smart fit", "smartfit"),
        m("Sports World", SPORT, 0xFFD52B1E, null, "sports world"),
        m("Samsung", TECH, 0xFF1428A0, "samsung", "samsung"),
        m("Best Buy", TECH, 0xFF0046BE, null, "best buy"),
        m("Steren", TECH, 0xFF0065B3, null, "steren"),
        m("RadioShack", TECH, 0xFFE4002B, null, "radioshack", "radio shack"),
        m("The Home Depot", HOME, 0xFFF96302, null, "home depot"),
        m("IKEA", HOME, 0xFF0058A3, "ikea", "ikea"),
        m("Sodimac", HOME, 0xFF0072CE, null, "sodimac"),
        m("Miniso", GENERAL, 0xFFE4002B, null, "miniso"),
        m("Office Depot", SCHOOL, 0xFFCC0000, null, "office depot"),
        m("Gandhi", SCHOOL, 0xFFB88A00, null, "gandhi", "librerias gandhi"),
        m("Platzi", SCHOOL, 0xFF0A8F4D, "platzi", "platzi"),
        m("Udemy", SCHOOL, 0xFFA435F0, "udemy", "udemy"),
        m("Coursera", SCHOOL, 0xFF0056D2, "coursera", "coursera"),
        m("Duolingo", SCHOOL, 0xFF3DA700, "duolingo", "duolingo"),
        // Salud, belleza y mascotas
        m("Farmacias Guadalajara", HEALTH, 0xFFD52B1E, null, "farmacias guadalajara", "farmacia guadalajara", "farm guadalajara"),
        m("Farmacias del Ahorro", HEALTH, 0xFF0057B8, null, "farmacias del ahorro", "farmacia del ahorro", "fahorro"),
        m("Farmacias Similares", HEALTH, 0xFF0072CE, null, "farmacias similares", "similares"),
        m("Benavides", HEALTH, 0xFF0057B8, null, "benavides"),
        m("San Pablo", HEALTH, 0xFF00843D, null, "farmacia san pablo", "farmacias san pablo"),
        m("Sephora", BEAUTY, 0xFF1A1A1A, null, "sephora"),
        m("Petco", PETS, 0xFF00558C, null, "petco"),
        m("+KOTA", PETS, 0xFFE4002B, null, "maskota", "mas kota"),
        // Viajes
        m("Aeroméxico", TRAVEL, 0xFF0B2343, "aeromexico", "aeromexico"),
        m("Volaris", TRAVEL, 0xFFA12885, null, "volaris"),
        m("Viva", TRAVEL, 0xFF00843D, null, "viva aerobus", "vivaaerobus"),
        m("American Airlines", TRAVEL, 0xFF0078D2, "americanairlines", "american airlines"),
        m("United", TRAVEL, 0xFF002244, "unitedairlines", "united airlines"),
        m("Delta", TRAVEL, 0xFF003366, "delta", "delta air"),
        m("Airbnb", TRAVEL, 0xFFFF5A5F, "airbnb", "airbnb"),
        m("Booking.com", TRAVEL, 0xFF003580, "bookingdotcom", "booking com", "booking"),
        m("Expedia", TRAVEL, 0xFF1E243A, "expedia", "expedia"),
        // Envíos y pagos
        m("DHL", SERVICES, 0xFFD40511, "dhl", "dhl"),
        m("FedEx", SERVICES, 0xFF4D148C, "fedex", "fedex"),
        m("Estafeta", SERVICES, 0xFFE4002B, null, "estafeta"),
    )

    /** Palabras sueltas que delatan la categoría cuando el comercio no está en la lista. */
    private val hints: List<Pair<String, List<String>>> = listOf(
        FUEL to listOf("gasolina", "gasolinera", "gasolineria", "gasolineras", "combustible", "combustibles"),
        PETS to listOf("veterinaria", "veterinario", "mascota", "mascotas", "pet", "vet"),
        HEALTH to listOf("farmacia", "farmacias", "hospital", "clinica", "dental", "dentista", "laboratorio", "laboratorios", "optica", "medico", "doctor", "consultorio"),
        BEAUTY to listOf("estetica", "barberia", "barber", "salon", "spa", "nails", "unas", "belleza", "cosmeticos"),
        SPORT to listOf("gym", "gimnasio", "fitness", "crossfit", "deportes", "deportivo", "yoga"),
        SCHOOL to listOf("universidad", "colegio", "escuela", "instituto", "libreria", "librerias", "papeleria", "colegiatura"),
        TRAVEL to listOf("hotel", "hostal", "vuelo", "aerolinea", "aerolineas", "airlines", "resort", "viajes"),
        TRANSPORT to listOf("taxi", "estacionamiento", "parking", "parquimetro", "caseta", "peaje", "autobuses", "metro", "metrobus"),
        FOOD to listOf("restaurante", "restaurant", "rest", "taqueria", "tacos", "cafe", "cafeteria", "coffee", "pizza", "pizzeria", "sushi", "burger", "hamburguesas", "bar", "cantina", "mariscos", "panaderia", "pasteleria", "antojitos", "comida", "cena", "desayuno", "helados", "nieves", "alitas", "pollo", "fonda", "cocina"),
        MARKET to listOf("super", "supermercado", "abarrotes", "minisuper", "mercado", "carniceria", "fruteria", "tortilleria"),
        CLOTHES to listOf("ropa", "zapatos", "zapateria", "calzado", "boutique", "joyeria", "moda", "tenis"),
        HOME to listOf("ferreteria", "muebles", "muebleria", "tlapaleria", "ferre", "renta", "decoracion", "pinturas"),
        FUN to listOf("cine", "teatro", "concierto", "boletos", "museo", "billar", "boliche", "karaoke", "videojuegos"),
        SERVICES to listOf("luz", "agua", "gas", "internet", "telefonia", "telefono", "lavanderia", "tintoreria", "seguro", "seguros", "paqueteria"),
        TECH to listOf("computadora", "laptop", "celular", "audifonos", "electronica", "computo"),
        "Regalos" to listOf("regalo", "regalos", "floreria", "flores", "jugueteria"),
    )

    private val marks = Regex("\\p{M}+")
    private val separators = Regex("[^a-z0-9]+")

    /** "Café & Té" → "cafe te": sin acentos, signos ni mayúsculas. */
    fun key(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "")
        .lowercase(Locale.ROOT).replace(separators, " ").trim()

    // La frase más larga gana: "uber eats" antes que "uber".
    private val index: List<Pair<String, KnownMerchant>> =
        merchants.flatMap { merchant -> merchant.keywords.map { it to merchant } }.sortedByDescending { it.first.length }
    private val hintIndex: Map<String, String> = hints.flatMap { (category, words) -> words.map { it to category } }.toMap()

    // Se consulta por cada fila que se dibuja: el resultado se recuerda.
    private val cache = object : LinkedHashMap<String, KnownMerchant?>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, KnownMerchant?>?) = size > 400
    }

    fun find(description: String): KnownMerchant? = synchronized(cache) {
        if (description in cache) return cache[description]
        val padded = " ${key(description)} "
        val match = index.firstOrNull { (keyword, _) -> padded.contains(" $keyword ") } ?: glued(key(description.replace(processors, "")))
        match?.second.also { cache[description] = it }
    }

    /** "METROBUSL1NTAPAMEX": el banco pegó todo. Solo con nombres largos, que no se confunden con otra palabra. */
    private fun glued(text: String) = index.firstOrNull { (keyword, _) -> keyword.length >= 8 && text.startsWith(keyword) }

    fun suggestCategory(description: String): String? {
        find(description)?.let { known -> return known.category.takeIf { it != GENERAL } }
        return key(description).split(' ').firstNotNullOfOrNull(hintIndex::get)
    }

    private val processors = Regex(
        """^(?:merpago|mercado\s?pago|mercpago|mp|clip\s*mx|clip|paypal|pay\s?pal|sq|sumup|conekta|openpay|stripe|izettle|zettle|getnet|billpocket|payu|dlo|ebanx|rest|toka|kushki|[a-z]{2,3})\s*[*]\s*(?:pp(?=[a-z]{5}))?""",
        RegexOption.IGNORE_CASE,
    )
    private val tail = Regex(
        """(?:\s+(?:suc(?:ursal)?\.?\s*\d*|tda\.?\s*\d+|no\.?\s*\d+|#\s*\d+|\d{3,}|mex(?:ico)?|mx|cdmx|s\.?\s*a\.?\s*(?:p\.?\s*i\.?\s*)?(?:de\s*c\.?\s*v\.?)?|s\.?\s*de\s*r\.?\s*l\.?.*|de\s*c\.?\s*v\.?))+\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val small = setOf("de", "del", "la", "las", "el", "los", "y", "en", "a", "e", "o")

    /** Nombre presentable y categoría de un cargo tal como lo escribe el banco. */
    fun resolve(raw: String): ResolvedMerchant {
        val known = find(raw)
        val name = known?.name ?: prettify(raw)
        return ResolvedMerchant(name, suggestCategory(raw) ?: known?.category?.takeIf { it != GENERAL }, known)
    }

    private fun prettify(raw: String): String {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        val body = trimmed.replace(processors, "").replace(tail, "").trim(' ', '*', '-', ',', '.').ifBlank { trimmed }
        // Quien ya escribió con minúsculas eligió su forma; solo se corrige el texto en mayúsculas.
        if (body.any(Char::isLowerCase)) return body
        return body.lowercase(FormatUtils.mexicanLocale).split(' ').mapIndexed { index, word ->
            if (index > 0 && word in small) word else word.replaceFirstChar { it.titlecase(FormatUtils.mexicanLocale) }
        }.joinToString(" ")
    }

    /** Dos avisos hablan del mismo comercio aunque lo abrevien distinto. */
    fun similar(a: String, b: String): Boolean {
        val first = find(a)
        val second = find(b)
        if (first != null && second != null) return first === second
        val x = key(prettify(a))
        val y = key(prettify(b))
        if (x.isEmpty() || y.isEmpty()) return false
        if (x == y || " $x ".contains(" $y ") && distinctive(y).isNotEmpty() || " $y ".contains(" $x ") && distinctive(x).isNotEmpty()) return true
        // El banco pega o recorta los nombres: basta con que uno empiece como el otro.
        val (short, long) = listOf(x.replace(" ", ""), y.replace(" ", "")).sortedBy { it.length }
        if (short.length >= 6 && long.startsWith(short) && distinctive(if (x.length <= y.length) x else y).isNotEmpty()) return true
        // "Tacos El Paisa" y "Tacos Don Pepe" solo comparten el giro: cuentan las palabras propias.
        val own = distinctive(x)
        val other = distinctive(y)
        val shared = own.count { it in other }
        return shared > 0 && shared * 2 >= minOf(own.size, other.size)
    }

    /** Palabras que dicen de qué es el comercio y no cuál es. */
    private val generic = setOf(
        "pago", "pagos", "compra", "compras", "cargo", "servicio", "servicios", "comercio", "tienda", "tiendas", "super", "supermercado", "mercado",
        "farmacia", "farmacias", "tacos", "taqueria", "pizza", "pizzas", "pizzeria", "sushi", "burger", "hamburguesas", "mariscos", "pollo", "pollos", "carnitas",
        "restaurante", "restaurant", "cafe", "cafeteria", "coffee", "panaderia", "pasteleria", "carniceria", "cocina", "comida", "bar", "cantina",
        "gasolinera", "gasolineria", "estacionamiento", "parking", "hotel", "hospital", "clinica", "consultorio", "laboratorio", "dental", "doctor",
        "papeleria", "ferreteria", "tortilleria", "abarrotes", "miscelanea", "lavanderia", "estetica", "barberia", "salon", "gimnasio", "gym", "libreria",
        "plaza", "centro", "sucursal", "grupo", "casa", "mexico", "mexicana", "online", "shop", "store", "market", "detectada", "suscripcion", "mensualidad",
    )

    private fun distinctive(key: String): Set<String> = key.split(' ').filterTo(HashSet()) { it.length >= 3 && it !in generic && it !in small }

    /** Los dos se reconocen y no tienen que ver. "Uber" y "Uber Eats" sí: el banco suele abreviar. */
    fun differ(a: String, b: String): Boolean {
        val first = find(a) ?: return false
        val second = find(b) ?: return false
        return !first.name.startsWith(second.name) && !second.name.startsWith(first.name)
    }
}
