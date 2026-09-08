package com.example.solanceapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.preferences.CardSortOption
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.notification.NotificationHelper
import com.example.solanceapp.utils.FinanceCalculator
import com.example.solanceapp.utils.PaymentAllocationCalculator
import com.example.solanceapp.utils.TransactionPaymentAllocation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
    val dashboard: com.example.solanceapp.utils.DashboardSummary = com.example.solanceapp.utils.DashboardSummary(),
)

data class RecentTx(
    val transaction: com.example.solanceapp.data.model.Transaction,
    val card: CreditCard,
    val allocation: TransactionPaymentAllocation,
)

@HiltViewModel
class CardsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(CardsUiState(isLoading = true))
    val uiState: StateFlow<CardsUiState> = _uiState.asStateFlow()

    private var cachedCards: List<CardWithStats> = emptyList()
    private var cardsJob: Job? = null

    init {
        observeSortOption()
        loadCards()
        observeRecentTransactions()
    }

    private fun observeRecentTransactions() {
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(
                repository.getAllTransactions(),
                repository.getAllCards(),
                repository.getAllPayments(),
            ) { txs, cards, payments ->
                val cardById = cards.associateBy { it.id }
                val allocations = PaymentAllocationCalculator.allocate(txs, payments)
                txs.sortedWith(compareByDescending<com.example.solanceapp.data.model.Transaction> { it.date }
                        .thenByDescending { it.id })
                    .take(5)
                    .mapNotNull { tx ->
                        val card = cardById[tx.cardId] ?: return@mapNotNull null
                        val allocation = allocations[tx.id] ?: return@mapNotNull null
                        RecentTx(tx, card, allocation)
                    }
            }.collect { recent ->
                _uiState.update { it.copy(recentTransactions = recent) }
            }
        }
    }

    private fun loadCards() {
        cardsJob?.cancel()
        cardsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                combine(
                    repository.getAllCards(),
                    repository.getAllTransactions(),
                    repository.getAllPayments(),
                ) { cards, transactions, payments -> Triple(cards, transactions, payments) }
                    .catch { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = error.message ?: "Error desconocido"
                            )
                        }
                    }
                    .collect { (cards, transactions, payments) ->
                        val transactionsByCard = transactions.groupBy { it.cardId }
                        val paymentsByCard = payments.groupBy { it.cardId }
                        val cardsWithStats = cards.map { card ->
                            val financials = FinanceCalculator.calculate(
                                card,
                                transactionsByCard[card.id].orEmpty(),
                                paymentsByCard[card.id].orEmpty(),
                            )

                            CardWithStats(
                                card = card,
                                outstandingBalance = financials.currentBalance,
                                availableCredit = financials.availableCredit,
                                usagePercentage = financials.usagePercentage,
                                creditBalance = financials.creditBalance,
                                overLimitAmount = financials.overLimitAmount,
                            )
                        }
                        cachedCards = cardsWithStats
                        val sortedCards = sortCards(cardsWithStats, _uiState.value.sortOption)
                        _uiState.update {
                            it.copy(
                                cards = sortedCards,
                                dashboard = com.example.solanceapp.utils.DashboardCalculator.calculate(transactions, payments, cards = cards),
                                isLoading = false,
                                error = null
                            )
                        }
                    }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Error al cargar tarjetas"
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
            } catch (e: Exception) {
                notificationHelper.scheduleNotification(card)
                _uiState.update {
                    it.copy(error = "Error al eliminar tarjeta: ${e.message}")
                }
            }
        }
    }

    fun refresh() {
        loadCards()
    }

    fun setSortOption(option: CardSortOption) {
        _uiState.update {
            it.copy(
                sortOption = option,
                cards = sortCards(cachedCards, option)
            )
        }
        viewModelScope.launch {
            preferencesRepository.setCardSortOption(option)
        }
    }

    private fun sortCards(cards: List<CardWithStats>, option: CardSortOption): List<CardWithStats> {
        return when (option) {
            CardSortOption.ADDED -> cards.sortedBy { it.card.createdAt }
            CardSortOption.ALPHABETICAL -> cards.sortedBy { it.card.cardNickname.lowercase() }
            CardSortOption.CUTOFF_DAY -> cards.sortedBy { it.card.cutoffDay }
            CardSortOption.PAYMENT_DAY -> cards.sortedBy { it.card.paymentDueDay }
        }
    }

    private fun observeSortOption() {
        viewModelScope.launch {
            preferencesRepository.cardSortOptionFlow.collect { option ->
                _uiState.update {
                    it.copy(
                        sortOption = option,
                        cards = sortCards(cachedCards, option)
                    )
                }
            }
        }
    }

}
