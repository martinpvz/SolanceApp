package com.example.solanceapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.preferences.CardSortOption
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.di.ComputationDispatcher
import com.example.solanceapp.notification.NotificationHelper
import com.example.solanceapp.utils.DashboardCalculator
import com.example.solanceapp.utils.DashboardSummary
import com.example.solanceapp.utils.NetSpending
import com.example.solanceapp.utils.TransactionPaymentAllocation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import com.example.solanceapp.utils.MoneyMath
import javax.inject.Inject

data class CardWithStats(
    val card: CreditCard,
    val outstandingBalance: Double,
    val availableCredit: Double,
    val usagePercentage: Float,
    val creditBalance: Double = 0.0,
    val overLimitAmount: Double = 0.0,
)

data class CardsUiState(
    val cards: List<CardWithStats> = emptyList(),
    val recentTransactions: List<RecentTx> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val sortOption: CardSortOption = CardSortOption.ADDED,
    val dashboard: DashboardSummary = DashboardSummary(),
    val userName: String = "",
    val hideAmounts: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val week: WeekActivity = WeekActivity(),
    /** Mes que muestra Análisis y el más antiguo con compras. */
    val month: YearMonth = YearMonth.now(),
    val oldestMonth: YearMonth = YearMonth.now(),
)

data class DayActivity(val date: LocalDate, val total: Double, val items: List<RecentTx>)

/** Los últimos siete días, hoy al final. */
data class WeekActivity(val days: List<DayActivity> = emptyList(), val previousTotal: Double = 0.0) {
    val total: Double get() = MoneyMath.sumMajor(days.map { it.total })
}

data class RecentTx(
    val transaction: Transaction,
    val card: CreditCard,
    val allocation: TransactionPaymentAllocation,
)

@HiltViewModel
class CardsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val notificationHelper: NotificationHelper,
    // Hilt entrega el hilo de cálculo; el valor por defecto mantiene deterministas las pruebas.
    @ComputationDispatcher private val computation: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CardsUiState(isLoading = true))
    val uiState: StateFlow<CardsUiState> = _uiState.asStateFlow()

    private val today = MutableStateFlow(LocalDate.now())
    /** null = el mes en curso, aunque cambie de mes con la app abierta. */
    private val selectedMonth = MutableStateFlow<YearMonth?>(null)
    private var cachedCards: List<CardWithStats> = emptyList()
    private var cardsJob: Job? = null

    init {
        observePreferences()
        observeProfile()
        loadCards()
    }

    /** Los plazos dependen de la fecha: al volver a la app otro día se recalculan. */
    fun onResume() {
        today.value = LocalDate.now()
    }

    fun selectMonth(month: YearMonth) {
        selectedMonth.value = month.takeIf { it < YearMonth.now() }
    }

    private class HomeData(
        val cards: List<CardWithStats>,
        val recent: List<RecentTx>,
        val dashboard: DashboardSummary,
        val today: LocalDate,
        val week: WeekActivity,
        val month: YearMonth,
        val oldestMonth: YearMonth,
    )

    private fun loadCards() {
        cardsJob?.cancel()
        _uiState.update { it.copy(isLoading = true) }
        cardsJob = viewModelScope.launch {
            combine(
                repository.getAllCards(),
                repository.getAllTransactions(),
                repository.getAllPayments(),
                today,
                selectedMonth,
            ) { cards, transactions, payments, day, month ->
                val dashboard = DashboardCalculator.calculate(transactions, payments, cards = cards, month = month)
                val cardById = cards.associateBy { it.id }
                val zone = ZoneId.systemDefault()
                fun toRecent(tx: Transaction): RecentTx? {
                    return RecentTx(tx, cardById[tx.cardId] ?: return null, dashboard.allocations[tx.id] ?: return null)
                }
                val byDay = transactions.sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.id })
                    .groupBy { Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate() }
                val netByDay = NetSpending.entries(transactions, payments).groupBy { Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate() }
                fun total(date: LocalDate) = MoneyMath.sumMajor(netByDay[date].orEmpty().map { it.amount }).coerceAtLeast(0.0)
                HomeData(
                    cards = dashboard.cards.map { (card, financials) ->
                        CardWithStats(
                            card = card,
                            outstandingBalance = financials.currentBalance,
                            availableCredit = financials.availableCredit,
                            usagePercentage = financials.usagePercentage,
                            creditBalance = financials.creditBalance,
                            overLimitAmount = financials.overLimitAmount,
                        )
                    },
                    recent = transactions
                        .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.id })
                        .take(5)
                        .mapNotNull(::toRecent),
                    dashboard = dashboard,
                    today = day,
                    week = WeekActivity(
                        days = (6L downTo 0L).map { day.minusDays(it) }
                            .map { DayActivity(it, total(it), byDay[it].orEmpty().mapNotNull(::toRecent)) },
                        previousTotal = MoneyMath.sumMajor((7L..13L).map { total(day.minusDays(it)) }),
                    ),
                    month = month ?: YearMonth.from(day),
                    oldestMonth = byDay.keys.minOrNull()?.let(YearMonth::from)?.coerceAtMost(YearMonth.from(day)) ?: YearMonth.from(day),
                )
            }
                .conflate()
                .flowOn(computation)
                .catch { error ->
                    _uiState.update { it.copy(isLoading = false, error = error.message ?: "Error desconocido") }
                }
                .collect { data ->
                    cachedCards = data.cards
                    _uiState.update {
                        it.copy(
                            cards = sortCards(data.cards, it.sortOption),
                            recentTransactions = data.recent,
                            dashboard = data.dashboard,
                            today = data.today,
                            week = data.week,
                            month = data.month,
                            oldestMonth = data.oldestMonth,
                            isLoading = false,
                            error = null,
                        )
                    }
                }
        }
    }

    fun deleteCard(card: CreditCard) {
        viewModelScope.launch {
            try {
                notificationHelper.cancelNotifications(card.id)
                repository.deleteCard(card)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                notificationHelper.scheduleNotification(card)
                _uiState.update { it.copy(error = "Error al eliminar tarjeta: ${e.message}") }
            }
        }
    }

    fun refresh() = loadCards()

    fun setSortOption(option: CardSortOption) {
        _uiState.update { it.copy(sortOption = option, cards = sortCards(cachedCards, option)) }
        viewModelScope.launch { preferencesRepository.setCardSortOption(option) }
    }

    fun toggleHideAmounts() {
        val hidden = !_uiState.value.hideAmounts
        _uiState.update { it.copy(hideAmounts = hidden) }
        viewModelScope.launch { preferencesRepository.setHideAmounts(hidden) }
    }

    private fun sortCards(cards: List<CardWithStats>, option: CardSortOption): List<CardWithStats> =
        when (option) {
            CardSortOption.ADDED -> cards.sortedBy { it.card.createdAt }
            CardSortOption.ALPHABETICAL -> cards.sortedBy { it.card.cardNickname.lowercase() }
            CardSortOption.CUTOFF_DAY -> cards.sortedBy { it.card.cutoffDay }
            CardSortOption.PAYMENT_DAY -> cards.sortedBy { it.card.paymentDueDay }
        }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.cardSortOptionFlow.collect { option ->
                _uiState.update { it.copy(sortOption = option, cards = sortCards(cachedCards, option)) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.hideAmountsFlow.collect { hidden ->
                _uiState.update { it.copy(hideAmounts = hidden) }
            }
        }
    }

    private fun observeProfile() {
        viewModelScope.launch {
            repository.getUserProfile()
                .catch { }
                .collect { profile ->
                    _uiState.update { it.copy(userName = profile?.nombre?.trim().orEmpty()) }
                }
        }
    }
}
