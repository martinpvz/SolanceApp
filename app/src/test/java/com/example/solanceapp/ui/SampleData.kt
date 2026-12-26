package com.example.solanceapp.ui

import com.example.solanceapp.data.model.MerchantRule
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.model.WaiverPeriod
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.utils.AdvisorData
import com.example.solanceapp.utils.BudgetStatus
import com.example.solanceapp.utils.FutureCommitments
import com.example.solanceapp.utils.PriceRise
import com.example.solanceapp.viewmodel.HomeAlert
import com.example.solanceapp.viewmodel.PlanningUiState
import com.example.solanceapp.viewmodel.PendingPurchase
import com.example.solanceapp.viewmodel.RecurringItem
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.RecurringFrequency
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
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli().coerceAtMost(System.currentTimeMillis())

    val cards = listOf(
        CreditCard(id = 1, cardNickname = "Oro diario", cardType = CardType.VISA, bankType = BankType.BBVA,
            lastFourDigits = "4821", creditLimit = 45_000.0, cutoffDay = 12, paymentDueDay = 2,
            createdAt = 1, customGradientId = "blue_electric", annualFee = 199.0, waiverPeriod = WaiverPeriod.MONTHLY,
            waiverSpend = 5_000.0, cashback = "*=1;Supermercado=5"),
        CreditCard(id = 2, cardNickname = "Platinum", cardType = CardType.AMERICAN_EXPRESS, bankType = BankType.AMERICAN_EXPRESS,
            lastFourDigits = "1007", creditLimit = 80_000.0, cutoffDay = 28, paymentDueDay = 17,
            createdAt = 2, customGradientId = "black_onyx"),
        CreditCard(id = 3, cardNickname = "Compras web", cardType = CardType.MASTERCARD, bankType = BankType.BBVA,
            lastFourDigits = "9930", creditLimit = 20_000.0, cutoffDay = 5, paymentDueDay = 25, createdAt = 3),
    )
    val transactions = listOf(
        Transaction(1, 1, "Walmart", 1_284.35, "Supermercado", daysAgo(0)),
        Transaction(2, 1, "Pemex Reforma", 850.0, "Gasolina", daysAgo(1)),
        Transaction(3, 2, "Laptop de trabajo", 24_999.0, "Tecnología", daysAgo(40), isInstallment = true,
            installmentMonths = 12, installmentMonthlyAmount = 2_083.25),
        Transaction(4, 2, "Volaris", 4_620.5, "Viajes", daysAgo(5), notes = "Vacaciones de fin de año", tags = "viaje-oaxaca familia",
            split = "Papá|1", originalAmount = 249.99, originalCurrency = "USD"),
        Transaction(5, 3, "Amazon", 1_899.0, "Tecnología", daysAgo(9), markedAsPaid = true, markedAsPaidDate = daysAgo(2)),
        Transaction(6, 3, "Cena de aniversario", 1_460.0, "Comida y Bebidas", daysAgo(12), split = "|1;Luis|1;Ana|1;Diego|1"),
        Transaction(10, 1, "Starbucks", 94.0, "Comida y Bebidas", daysAgo(0)),
        Transaction(11, 3, "Uber", 138.5, "Transporte", daysAgo(3)),
        Transaction(12, 1, "Netflix", 249.0, "Suscripciones", daysAgo(4)),
        Transaction(13, 3, "Tacos El Güero", 220.0, "Comida y Bebidas", daysAgo(10)),
        Transaction(7, 1, "Farmacia", 389.9, "Salud", daysAgo(33)),
        Transaction(8, 1, "Concierto", 2_200.0, "Entretenimiento", daysAgo(64)),
        Transaction(9, 3, "Tenis para correr", 2_350.0, "Ropa y Accesorios", daysAgo(95)),
    )
    val payments = listOf(
        Payment(1, 2, 3, 4_166.5, daysAgo(8), "Dos mensualidades"),
        Payment(2, 1, null, 2_200.0, daysAgo(30)),
        Payment(3, 3, null, 2_350.0, daysAgo(50)),
    )

    /** Compra repetida y devolución, para las pantallas que las muestran. */
    val doubled = Transaction(14, 2, "Volaris", 4_620.5, "Viajes", daysAgo(4))
    val refund = Payment(4, 2, 4, 620.5, daysAgo(2), kind = PaymentKind.REFUND)

    private fun recurring(id: Long, card: Long, name: String, amount: Double, inDays: Long, frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
        category: String = "Suscripciones", active: Boolean = true) = RecurringItem(
        RecurringExpense(id, card, name, amount, category, frequency, LocalDate.now().plusDays(inDays).toEpochDay(), active = active), cards.first { it.id == card })

    private fun pending(id: Long, merchant: String, category: String, amount: Double, card: Long?, minutes: Long, currency: String = "MXN",
        duplicate: Transaction? = null, months: Int = 0) = PendingPurchase(
        DetectedPurchase(id, amount, currency, merchant, category, cards.firstOrNull { it.id == card }?.lastFourDigits, card, "BBVA México", months,
            System.currentTimeMillis() - minutes * 60_000), cards.firstOrNull { it.id == card }, duplicate)

    val plan = PlanningUiState(
        pending = listOf(
            pending(1, "Starbucks", "Comida y Bebidas", 89.0, 1, 4),
            pending(2, "Liverpool", "Ropa y Accesorios", 3_499.0, 2, 95, months = 6),
            pending(3, "Uber", "Transporte", 138.5, 3, 60 * 26, duplicate = transactions.first { it.description == "Uber" }),
            pending(4, "Steam", "Entretenimiento", 19.99, null, 60 * 50, currency = "USD"),
        ),
        recurring = listOf(
            recurring(1, 1, "Netflix", 249.0, 2), recurring(2, 3, "Spotify", 129.0, 5), recurring(3, 1, "Smart Fit", 599.0, 9, category = "Deporte"),
            recurring(4, 2, "iCloud", 49.0, 12), recurring(5, 2, "Disney+", 2_290.0, 80, RecurringFrequency.YEARLY),
            recurring(6, 3, "ChatGPT", 399.0, 20, active = false),
        ),
        suggestions = listOf(recurring(0, 1, "YouTube", 139.0, 7)),
        monthlyCost = 1_216.83,
        budgets = listOf(
            BudgetStatus("Comida y Bebidas", 1_500.0, 1_774.0), BudgetStatus("Supermercado", 1_500.0, 1_284.35),
            BudgetStatus("Transporte", 1_200.0, 138.5), BudgetStatus("Gasolina", 2_000.0, 850.0),
        ),
        spentByCategory = mapOf("Salud" to 389.9), isLoading = false,
    ).let { plan ->
        val expenses = plan.recurring.map { it.expense }
        plan.copy(
            alerts = listOf(
                HomeAlert.Price(PriceRise(expenses[1], 149.0), cards[2]), HomeAlert.Duplicate(doubled, transactions[3], cards[1]),
                HomeAlert.Backup(34, "backup"),
            ),
            advice = AdvisorData.of(cards, transactions, payments).rank().filter { it.fits },
            projection = FutureCommitments.project(cards, transactions, payments, expenses),
        )
    }

    fun planning(rules: List<MerchantRule> = emptyList()): PlanningRepository = mockk<PlanningRepository>(relaxed = true).also { repo ->
        every { repo.recurring } returns flowOf(plan.recurring.map { it.expense })
        every { repo.statementChecks(any()) } returns flowOf(emptyList())
        every { repo.merchantRules } returns flowOf(rules)
    }

    /** La Platinum con una adicional y una compra a meses entre dos. */
    val sharedCards = cards.map { if (it.id == 2L) it.copy(additionals = "Papá|4830") else it }
    val sharedPurchases = transactions.map { if (it.id == 3L) it.copy(split = "|1;Papá|1|208325@${daysAgo(3)}") else it }
    val sharedPayments = payments.map { if (it.id == 1L) it.copy(amount = 1_041.62, notes = "", person = "Papá") else it }

    fun repository(empty: Boolean = false, cards: List<CreditCard> = this.cards, transactions: List<Transaction> = this.transactions, payments: List<Payment> = this.payments): FinanceRepository {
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
            every { prefs.swipeLearnedFlow } returns flowOf(false)
            every { prefs.hideAmountsFlow } returns flowOf(false)
            every { prefs.dismissedAlertsFlow } returns flowOf(emptySet())
            every { prefs.lastBackupFlow } returns flowOf(0L)
        }
}
