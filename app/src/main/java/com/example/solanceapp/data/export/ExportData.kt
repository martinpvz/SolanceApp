package com.example.solanceapp.data.export

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.FrequentPeople
import com.example.solanceapp.data.model.MerchantRule
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.CategoryBudget
import com.example.solanceapp.data.model.InstallmentPayment
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.StatementCheck
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.model.UserProfile

/**
 * Modelo para exportar/importar datos de la app.
 */
data class ExportData(
    val version: String = "1.5",
    val exportDate: String,
    val userProfile: UserProfile?,
    val cards: List<CardData>,
    // Desde 1.3. Gson los deja en null al leer respaldos anteriores.
    val recurring: List<RecurringExpense>? = null,
    val budgets: List<CategoryBudget>? = null,
    // Desde 1.4.
    val merchantRules: List<MerchantRule>? = null,
    val statementChecks: List<StatementCheck>? = null,
    // Desde la app 2.7.3. Es opcional: las versiones anteriores abren el respaldo y lo ignoran.
    val people: FrequentPeople? = null,
)

data class CardData(
    val card: CreditCard,
    val transactions: List<Transaction>,
    val payments: List<Payment>,
    val installmentPayments: List<InstallmentPayment>? = emptyList()
)
