package com.example.solanceapp.data.model

/**
 * Lista de apps financieras conocidas en México y sus package names.
 * Usado como hint para identificar notificaciones bancarias, pero no como requisito estricto.
 */
object BankApps {
    val knownBankPackages = setOf(
        // BBVA
        "com.bancomer.mbanking",
        "com.bbva.bbvacontigo",
        "com.bbva.nxt_mexico",
        
        // American Express
        "com.americanexpress.android.acctsvcs.us",
        "com.amexmexico.android",
        
        // Santander
        "es.bancosantander.apps",
        "com.santander.app",
        
        // Banamex / Citibanamex
        "com.banamex.mobile",
        "com.banamex.mobileapp",
        
        // Banorte
        "com.banorte.mobile",
        "com.banorte.bum",
        
        // HSBC
        "mx.com.hsbc.hsbcmexico",
        
        // Scotiabank
        "com.scotiabank.mx.android",
        
        // Nu / Nubank
        "com.nu.production",
        
        // Inbursa
        "mx.com.inbursa.appinbursamx",
        
        // Hey Banco
        "com.heybanco",
        
        // Banregio
        "com.banregio.mobile",
        
        // Afirme
        "mx.com.afirme.afirmeMovil"
    )
    
    // Brand recognition complements known package IDs without guessing new IDs.
    private val brandPatterns = linkedMapOf(
        "Hey Banco" to "hey[ ._-]?(?:banco|bank)",
        "Banco Azteca" to "(?:banco[ ._-]?)?azteca",
        "American Express" to "american[ ._-]?express|amex",
        "Citibanamex" to "citi[ ._-]?banamex|banamex",
        "BBVA" to "bbva|bancomer",
        "Santander" to "santander",
        "Banorte" to "banorte",
        "HSBC" to "hsbc",
        "Scotiabank" to "scotia(?:bank)?",
        "Inbursa" to "inbursa",
        "Banregio" to "banregio",
        "Afirme" to "afirme",
        "Invex" to "invex",
        "Nu" to "nu|nubank",
        "Klar" to "klar",
        "Mifel" to "mifel",
        // Google Wallet la llama "Tarjeta de crédito Open".
        "Openbank" to "openbank|cr[eé]dito open",
        "Stori" to "stori",
        "Plata" to "plata(?:[ ._-]?card)?|platacard",
        "RappiCard" to "rappi[ ._-]?card",
        "Ualá" to "ual[aá]",
        "Mercado Pago" to "mercado[ ._-]?pago",
        // Al final: también son comercios, y "compra en DiDi con tu tarjeta Stori" es de Stori.
        "DiDi Card" to "didi",
        "Liverpool" to "liverpool",
        "Sears" to "sears",
    ).mapValues { (_, pattern) -> Regex("(?:^|[^a-z])(?:$pattern)(?:$|[^a-z])", RegexOption.IGNORE_CASE) }

    /** Carteras que avisan de compras hechas con tarjetas de otros bancos. */
    private val wallets = Regex("walletnfcrel|samsung\\.android\\.spay|google wallet|samsung wallet|cartera de google", RegexOption.IGNORE_CASE)

    /** Mensajes SMS: solo se leen si el remitente o el texto nombra a un banco conocido. */
    private val smsPackages = setOf(
        "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms",
        "com.android.messaging", "com.miui.mms", "com.motorola.messaging",
    )

    fun isWallet(packageName: String, appName: String = "") = wallets.containsMatchIn(packageName) || wallets.containsMatchIn(appName)

    fun isSms(packageName: String) = packageName in smsPackages

    /** Banco que se menciona en un texto, por ejemplo "con BBVA ••1234". */
    fun bankIn(text: String): String? = brandPatterns.entries.firstOrNull { it.value.containsMatchIn(text) }?.key

    /** Tarjeta de una tienda, cuya app avisa también de lo que vende. */
    fun isStore(bankName: String) = bankName == "DiDi Card" || bankName == "Liverpool" || bankName == "Sears"

    /** Cartera con saldo propio: avisa de muchos pagos que no se hacen con tarjeta de crédito. */
    fun hasOwnBalance(bankName: String) = bankName == "Mercado Pago"

    fun isKnownBank(name: String) = name in brandPatterns.keys

    private fun brand(packageName: String, appName: String): String? = brandPatterns.entries
        .firstOrNull { it.value.containsMatchIn(packageName) || it.value.containsMatchIn(appName) }?.key

    // Palabras y no trozos: "cardio" o "payments" sueltas dentro de otra app no la vuelven un banco.
    private val words = Regex("(?<![a-z])(?:banc|bank|credit|financ)|(?:banco|bank|pay|paypal|cards?|wallet)(?![a-z])", RegexOption.IGNORE_CASE)

    fun isBankApp(packageName: String, appName: String = ""): Boolean {
        if (packageName in knownBankPackages || brand(packageName, appName) != null) return true
        return words.containsMatchIn(packageName) || words.containsMatchIn(appName)
    }

    fun extractBankName(packageName: String, appName: String = ""): String =
        brand(packageName, appName) ?: appName.takeIf { it.isNotBlank() } ?: "Banco"
}
