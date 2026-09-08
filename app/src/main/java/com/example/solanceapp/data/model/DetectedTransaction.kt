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
    
    /**
     * Determina si un package name parece ser de una app bancaria/financiera.
     * Usa la lista conocida + heurísticas de nombre.
     */
    fun isBankApp(packageName: String, appName: String = ""): Boolean {
        // 1. Está en la lista conocida
        if (knownBankPackages.contains(packageName)) {
            return true
        }
        
        // 2. Heurística: el package name contiene keywords bancarias
        val pkgLower = packageName.lowercase()
        val bankKeywords = listOf(
            "banco", "bank", "banc", "card", "credit", "amex", 
            "visa", "mastercard", "financial", "wallet", "pay"
        )
        if (bankKeywords.any { pkgLower.contains(it) }) {
            return true
        }
        
        // 3. El nombre de la app contiene keywords bancarias
        val nameLower = appName.lowercase()
        if (nameLower.isNotBlank() && bankKeywords.any { nameLower.contains(it) }) {
            return true
        }
        
        return false
    }
    
    /**
     * Intenta extraer el nombre del banco del package name o app name
     */
    fun extractBankName(packageName: String, appName: String = ""): String {
        // Mapeo de package a nombre bonito
        val knownNames = mapOf(
            "com.bancomer.mbanking" to "BBVA",
            "com.bbva.bbvacontigo" to "BBVA",
            "com.bbva.nxt_mexico" to "BBVA",
            "com.americanexpress.android.acctsvcs.us" to "American Express",
            "com.amexmexico.android" to "American Express",
            "es.bancosantander.apps" to "Santander",
            "com.santander.app" to "Santander",
            "com.banamex.mobile" to "Citibanamex",
            "com.banamex.mobileapp" to "Citibanamex",
            "com.banorte.mobile" to "Banorte",
            "com.banorte.bum" to "Banorte",
            "mx.com.hsbc.hsbcmexico" to "HSBC",
            "com.scotiabank.mx.android" to "Scotiabank",
            "com.nu.production" to "Nu",
            "mx.com.inbursa.appinbursamx" to "Inbursa",
            "com.heybanco" to "Hey Banco",
            "com.banregio.mobile" to "Banregio",
            "mx.com.afirme.afirmeMovil" to "Afirme"
        )
        
        knownNames[packageName]?.let { return it }
        
        // Si no está mapeado, usar el nombre de la app o extraer del package
        if (appName.isNotBlank()) {
            return appName
        }
        
        // Intentar extraer del package name
        val parts = packageName.split(".")
        return parts.getOrNull(parts.size - 2)?.replaceFirstChar { it.uppercase() } 
            ?: parts.lastOrNull()?.replaceFirstChar { it.uppercase() }
            ?: "Banco"
    }
}
