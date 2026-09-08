package com.example.solanceapp.data.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class DetectedTransaction(
    val amount: Double,
    val description: String,
    val cardLastDigits: String?,
    val timestamp: Long,
    val bankName: String,
    val currencyCode: String = "MXN",
    val notificationId: Int = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
) : Parcelable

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
        "DiDi Card" to "didi",
        "Mifel" to "mifel",
        "Openbank" to "openbank",
        "Liverpool" to "liverpool",
        "Sears" to "sears",
        "Stori" to "stori",
    ).mapValues { (_, pattern) -> Regex("(?:^|[^a-z])(?:$pattern)(?:$|[^a-z])", RegexOption.IGNORE_CASE) }

    private fun brand(packageName: String, appName: String): String? = brandPatterns.entries
        .firstOrNull { it.value.containsMatchIn(packageName) || it.value.containsMatchIn(appName) }?.key

    fun isBankApp(packageName: String, appName: String = ""): Boolean {
        if (packageName in knownBankPackages || brand(packageName, appName) != null) return true
        val words = Regex("banco|bank|banc|card|credit|financial|wallet|pay", RegexOption.IGNORE_CASE)
        return words.containsMatchIn(packageName) || words.containsMatchIn(appName)
    }

    fun extractBankName(packageName: String, appName: String = ""): String =
        brand(packageName, appName) ?: appName.takeIf { it.isNotBlank() } ?: "Banco"
}
