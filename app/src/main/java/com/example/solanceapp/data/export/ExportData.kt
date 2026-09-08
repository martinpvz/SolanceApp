package com.example.solanceapp.data.export

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.InstallmentPayment
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.model.UserProfile

/**
 * Modelo para exportar/importar datos de la app.
 */
data class ExportData(
    val version: String = "1.2",
    val exportDate: String,
    val userProfile: UserProfile?,
    val cards: List<CardData>
)

data class CardData(
    val card: CreditCard,
    val transactions: List<Transaction>,
    val payments: List<Payment>,
    val installmentPayments: List<InstallmentPayment>? = emptyList()
)
