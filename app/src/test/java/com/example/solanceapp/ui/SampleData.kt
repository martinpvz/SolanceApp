package com.example.solanceapp.ui

import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.model.UserProfile
import com.example.solanceapp.data.preferences.CardSortOption
import com.example.solanceapp.data.preferences.ThemeMode
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.utils.FinanceCalculator
import com.example.solanceapp.utils.PaymentAllocationCalculator
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.time.ZoneId

/** Datos ficticios para renderizar pantallas sin base de datos ni emulador. */
internal object SampleData {
    private fun daysAgo(days: Long): Long = LocalDate.now().minusDays(days).atTime(12, 0)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    val cards = listOf(
        CreditCard(id = 1, cardNickname = "Oro diario", cardType = CardType.VISA, bankType = BankType.BBVA,
            lastFourDigits = "4821", creditLimit = 45_000.0, cutoffDay = 12, paymentDueDay = 2,
            createdAt = 1, customGradientId = "blue_electric"),
        CreditCard(id = 2, cardNickname = "Platinum", cardType = CardType.AMERICAN_EXPRESS, bankType = BankType.AMERICAN_EXPRESS,
            lastFourDigits = "1007", creditLimit = 80_000.0, cutoffDay = 28, paymentDueDay = 17,
            createdAt = 2, customGradientId = "black_onyx"),
        CreditCard(id = 3, cardNickname = "Compras web", cardType = CardType.MASTERCARD, bankType = BankType.BBVA,
            lastFourDigits = "9930", creditLimit = 20_000.0, cutoffDay = 5, paymentDueDay = 25, createdAt = 3),
    )
    val transactions = listOf(
        Transaction(1, 1, "Supermercado La Esquina", 1_284.35, "Supermercado", daysAgo(0)),
        Transaction(2, 1, "Gasolina Reforma", 850.0, "Transporte", daysAgo(1)),
        Transaction(3, 2, "Laptop de trabajo", 24_999.0, "Tecnología", daysAgo(40), isInstallment = true,
            installmentMonths = 12, installmentMonthlyAmount = 2_083.25),
        Transaction(4, 2, "Vuelo a Mérida", 4_620.5, "Viajes", daysAgo(5), notes = "Vacaciones de fin de año"),
        Transaction(5, 3, "Audífonos", 1_899.0, "Tecnología", daysAgo(9), markedAsPaid = true, markedAsPaidDate = daysAgo(2)),
        Transaction(6, 3, "Cena de aniversario", 1_460.0, "Comida y Bebidas", daysAgo(12)),
        Transaction(7, 1, "Farmacia", 389.9, "Salud", daysAgo(33)),
        Transaction(8, 1, "Concierto", 2_200.0, "Entretenimiento", daysAgo(64)),
        Transaction(9, 3, "Tenis para correr", 2_350.0, "Ropa y Accesorios", daysAgo(95)),
    )
    val payments = listOf(
        Payment(1, 2, 3, 4_166.5, daysAgo(8), "Dos mensualidades"),
        Payment(2, 1, null, 2_200.0, daysAgo(30)),
        Payment(3, 3, null, 2_350.0, daysAgo(50)),
    )

    fun repository(empty: Boolean = false): FinanceRepository {
        val cards = if (empty) emptyList() else cards
        return mockk<FinanceRepository>(relaxed = true).also { repo ->
            every { repo.getAllCards() } returns flowOf(cards)
            every { repo.getAllTransactions() } returns flowOf(transactions)
            every { repo.getAllPayments() } returns flowOf(payments)
            every { repo.getCardById(any()) } answers { flowOf(cards.find { it.id == firstArg() }) }
            every { repo.getTransactionById(any()) } answers { flowOf(transactions.find { it.id == firstArg() }) }
            every { repo.getTransactionsByCard(any()) } answers { flowOf(transactions.filter { it.cardId == firstArg() }) }
            every { repo.getPaymentsByCard(any()) } answers { flowOf(payments.filter { it.cardId == firstArg() }) }
            every { repo.getPaymentsByTransaction(any()) } answers { flowOf(payments.filter { it.transactionId == firstArg() }) }
            every { repo.getUserProfile() } returns flowOf(UserProfile(nombre = "Alex", apellidos = "Rivera"))
            coEvery { repo.calculateCardFinancialSnapshot(any(), any()) } answers {
                val id = firstArg<Long>()
                FinanceCalculator.calculate(cards.first { it.id == id }, transactions.filter { it.cardId == id },
                    payments.filter { it.cardId == id })
            }
        }
    }

    fun preferences(theme: ThemeMode = ThemeMode.DARK): UserPreferencesRepository =
        mockk<UserPreferencesRepository>(relaxed = true).also { prefs ->
            every { prefs.cardSortOptionFlow } returns flowOf(CardSortOption.ADDED)
            every { prefs.themeModeFlow } returns flowOf(theme)
            every { prefs.accentColorFlow } returns flowOf("LIME")
            every { prefs.biometricEnabledFlow } returns flowOf(false)
            every { prefs.bankNotificationsEnabled } returns flowOf(false)
            every { prefs.onboardingSeenFlow } returns flowOf(true)
            every { prefs.hideAmountsFlow } returns flowOf(false)
        }
}
