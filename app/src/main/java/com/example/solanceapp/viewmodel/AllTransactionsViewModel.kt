package com.example.solanceapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.PaymentAllocationCalculator
import com.example.solanceapp.utils.TransactionPaymentAllocation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import com.example.solanceapp.di.ComputationDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DateFilterOption {
    ALL,
    LAST_7_DAYS,
    LAST_30_DAYS,
    LAST_3_MONTHS,
    THIS_MONTH,
    LAST_MONTH,
}

enum class SortOption {
    DATE_DESC,
    DATE_ASC,
    AMOUNT_DESC,
    AMOUNT_ASC
}

data class AllTransactionFilters(
    val dateFilter: DateFilterOption = DateFilterOption.ALL,
    val selectedCardId: Long? = null,
    val selectedCategory: String? = null,
    val sortBy: SortOption = SortOption.DATE_DESC,
    val searchQuery: String = "",
)

data class TransactionWithCard(
    val transaction: Transaction,
    val card: CreditCard,
    val allocation: TransactionPaymentAllocation,
)

data class AllTransactionsUiState(
    val allTransactions: List<TransactionWithCard> = emptyList(),
    val filteredTransactions: List<TransactionWithCard> = emptyList(),
    val availableCards: List<CreditCard> = emptyList(),
    val availableCategories: List<String> = emptyList(),
    val filters: AllTransactionFilters = AllTransactionFilters(),
    val totalAmount: Double = 0.0,
    val isLoading: Boolean = true,
    val error: String? = null,
    val hasActiveFilters: Boolean = false
)

@HiltViewModel
class AllTransactionsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    // Hilt entrega el hilo de cálculo; el valor por defecto mantiene deterministas las pruebas.
    @ComputationDispatcher private val computation: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AllTransactionsUiState())
    val uiState: StateFlow<AllTransactionsUiState> = _uiState.asStateFlow()
    private var transactionsJob: Job? = null
    private var filterJob: Job? = null

    init {
        loadTransactions()
    }

    private class Loaded(
        val transactions: List<TransactionWithCard>,
        val cards: List<CreditCard>,
        val categories: List<String>,
    )

    private fun loadTransactions() {
        transactionsJob?.cancel()
        _uiState.update { it.copy(isLoading = true) }
        transactionsJob = viewModelScope.launch {
            combine(
                repository.getAllTransactions(),
                repository.getAllCards(),
                repository.getAllPayments(),
            ) { transactions, cards, payments ->
                val cardMap = cards.associateBy { it.id }
                val allocations = PaymentAllocationCalculator.allocate(transactions, payments)
                val withCards = transactions.mapNotNull { transaction ->
                    val card = cardMap[transaction.cardId] ?: return@mapNotNull null
                    val allocation = allocations[transaction.id] ?: return@mapNotNull null
                    TransactionWithCard(transaction, card, allocation)
                }
                Loaded(withCards, cards, withCards.map { it.transaction.category }.distinct().sorted())
            }
                .conflate()
                .flowOn(computation)
                .catch { error ->
                    _uiState.update {
                        it.copy(isLoading = false, error = error.message ?: "Error al cargar transacciones")
                    }
                }
                .collect { loaded ->
                    _uiState.update {
                        it.copy(
                            allTransactions = loaded.transactions,
                            availableCards = loaded.cards,
                            availableCategories = loaded.categories,
                            error = null,
                        )
                    }
                    refilter()
                }
        }
    }

    fun updateFilters(filters: AllTransactionFilters) {
        // El texto se refleja al instante; la lista se filtra fuera del hilo principal.
        _uiState.update {
            it.copy(filters = filters, hasActiveFilters = filters != AllTransactionFilters())
        }
        refilter()
    }

    private fun refilter() {
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            val state = _uiState.value
            val (filtered, total) = withContext(computation) {
                val list = applyFilters(state.allTransactions, state.filters)
                list to MoneyMath.sumMajor(list.map { it.transaction.amount })
            }
            _uiState.update {
                it.copy(filteredTransactions = filtered, totalAmount = total, isLoading = false)
            }
        }
    }

    fun clearFilters() {
        updateFilters(AllTransactionFilters())
    }

    fun refresh() = loadTransactions()

    private fun applyFilters(
        transactions: List<TransactionWithCard>,
        filters: AllTransactionFilters
    ): List<TransactionWithCard> {
        var filtered = transactions
        
        // Filter by date
        val (startDate, endDate) = getDateRange(filters)
        if (startDate != null && endDate != null) {
            filtered = filtered.filter { it.transaction.date in startDate..endDate }
        }
        
        // Filter by card
        filters.selectedCardId?.let { cardId ->
            filtered = filtered.filter { it.card.id == cardId }
        }
        
        // Filter by category
        filters.selectedCategory?.let { category ->
            filtered = filtered.filter { it.transaction.category == category }
        }

        // Filter by free-text search (description, category, card nickname, last4)
        val q = filters.searchQuery.trim()
        if (q.isNotEmpty()) {
            val needle = q.searchable()
            filtered = filtered.filter {
                it.transaction.description.searchable().contains(needle) ||
                it.transaction.category.searchable().contains(needle) ||
                it.card.cardNickname.searchable().contains(needle) ||
                it.card.lastFourDigits.contains(needle)
            }
        }
        
        // Sort
        filtered = when (filters.sortBy) {
            SortOption.DATE_DESC -> filtered.sortedByDescending { it.transaction.date }
            SortOption.DATE_ASC -> filtered.sortedBy { it.transaction.date }
            SortOption.AMOUNT_DESC -> filtered.sortedByDescending { it.transaction.amount }
            SortOption.AMOUNT_ASC -> filtered.sortedBy { it.transaction.amount }
        }
        
        return filtered
    }

    private fun getDateRange(filters: AllTransactionFilters): Pair<Long?, Long?> {
        val now = System.currentTimeMillis()
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun startOf(date: java.time.LocalDate): Long =
            date.atStartOfDay(zone).toInstant().toEpochMilli()
        
        return when (filters.dateFilter) {
            DateFilterOption.ALL -> Pair(null, null)
            
            DateFilterOption.LAST_7_DAYS -> {
                Pair(startOf(today.minusDays(6)), now)
            }
            
            DateFilterOption.LAST_30_DAYS -> {
                Pair(startOf(today.minusDays(29)), now)
            }
            
            DateFilterOption.LAST_3_MONTHS -> {
                Pair(startOf(today.minusMonths(3)), now)
            }
            
            DateFilterOption.THIS_MONTH -> {
                Pair(startOf(today.withDayOfMonth(1)), now)
            }

            DateFilterOption.LAST_MONTH -> {
                val currentMonthStart = today.withDayOfMonth(1)
                Pair(
                    startOf(currentMonthStart.minusMonths(1)),
                    startOf(currentMonthStart) - 1L,
                )
            }
        }
    }

}

private val diacritics = Regex("\\p{Mn}+")

/** Sin acentos ni mayúsculas: "cafe" encuentra "Café". */
private fun String.searchable(): String =
    java.text.Normalizer.normalize(this, java.text.Normalizer.Form.NFD).replace(diacritics, "").lowercase()
