package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.utils.DuplicateCharges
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
    val selectedTag: String? = null,
    /** Solo lo que falta por cobrar. */
    val receivable: Boolean = false,
) : java.io.Serializable

data class TransactionWithCard(
    val transaction: Transaction,
    val card: CreditCard,
    val allocation: TransactionPaymentAllocation,
)

enum class MovementKind(val label: String) { PURCHASES("Compras"), PAYMENTS("Pagos") }

data class PaymentWithCard(val payment: Payment, val card: CreditCard, val purchase: Transaction?)

data class AllTransactionsUiState(
    val allTransactions: List<TransactionWithCard> = emptyList(),
    val filteredTransactions: List<TransactionWithCard> = emptyList(),
    val availableCards: List<CreditCard> = emptyList(),
    val availableCategories: List<String> = emptyList(),
    val filters: AllTransactionFilters = AllTransactionFilters(),
    val totalAmount: Double = 0.0,
    val isLoading: Boolean = true,
    val error: String? = null,
    val hasActiveFilters: Boolean = false,
    val kind: MovementKind = MovementKind.PURCHASES,
    val allPayments: List<PaymentWithCard> = emptyList(),
    val filteredPayments: List<PaymentWithCard> = emptyList(),
    val paymentsTotal: Double = 0.0,
    val paymentCount: Int = 0,
    /** Devoluciones y bonificaciones de la lista de pagos. */
    val creditsTotal: Double = 0.0,
    /** Lo devuelto de las compras visibles. */
    val refundedTotal: Double = 0.0,
    val availableTags: List<String> = emptyList(),
    val hasReceivables: Boolean = false,
    /** Segundas compras que parecen un cobro repetido. */
    val duplicates: Set<Long> = emptySet(),
)

@HiltViewModel
class AllTransactionsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    savedStateHandle: SavedStateHandle = SavedStateHandle(),
    // Hilt entrega el hilo de cálculo; el valor por defecto mantiene deterministas las pruebas.
    @ComputationDispatcher private val computation: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        // Desde Análisis se abre ya buscando una etiqueta o lo que falta por cobrar.
        savedStateHandle.get<String>("query").orEmpty().let {
            AllTransactionsUiState(filters = AllTransactionFilters(searchQuery = it), hasActiveFilters = it.isNotEmpty())
        },
    )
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
        val payments: List<PaymentWithCard>,
        val duplicates: Set<Long>,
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
                val purchases = transactions.associateBy { it.id }
                Loaded(
                    withCards, cards, withCards.map { it.transaction.category }.distinct().sorted(),
                    payments.mapNotNull { payment ->
                        PaymentWithCard(payment, cardMap[payment.cardId] ?: return@mapNotNull null, payment.transactionId?.let(purchases::get))
                    },
                    DuplicateCharges.find(transactions, payments).keys,
                )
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
                            allPayments = loaded.payments,
                            availableTags = loaded.transactions.flatMap { item -> item.transaction.tagList }.groupingBy { tag -> tag }.eachCount()
                                .entries.sortedByDescending { tag -> tag.value }.map { tag -> tag.key },
                            hasReceivables = loaded.transactions.any { item -> item.allocation.owedByOthers > 0 },
                            duplicates = loaded.duplicates,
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
            it.copy(filters = filters, hasActiveFilters = filters.narrows(it.kind))
        }
        refilter()
    }

    fun selectKind(kind: MovementKind) = _uiState.update { it.copy(kind = kind, hasActiveFilters = it.filters.narrows(kind)) }

    /** El orden no esconde nada, y los pagos no tienen categoría. */
    private fun AllTransactionFilters.narrows(kind: MovementKind): Boolean = copy(
        sortBy = SortOption.DATE_DESC, selectedCategory = selectedCategory.takeIf { kind == MovementKind.PURCHASES },
        selectedTag = selectedTag.takeIf { kind == MovementKind.PURCHASES }, receivable = receivable && kind == MovementKind.PURCHASES,
    ) != AllTransactionFilters()

    private fun refilter() {
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            val state = _uiState.value
            val (purchases, payments) = withContext(computation) {
                applyFilters(state.allTransactions, state.filters) to filterPayments(state.allPayments, state.filters)
            }
            _uiState.update {
                it.copy(
                    filteredTransactions = purchases,
                    totalAmount = MoneyMath.sumMajor(purchases.map { item -> item.transaction.amount }),
                    filteredPayments = payments,
                    refundedTotal = purchases.mapTo(HashSet()) { item -> item.transaction.id }.let { ids ->
                        MoneyMath.sumMajor(state.allPayments.map { item -> item.payment }.filter { !it.isPayment && it.transactionId in ids }.map { it.amount })
                    },
                    paymentsTotal = MoneyMath.sumMajor(payments.filter { item -> item.payment.isPayment }.map { item -> item.payment.amount }),
                    paymentCount = payments.count { item -> item.payment.isPayment },
                    creditsTotal = MoneyMath.sumMajor(payments.filterNot { item -> item.payment.isPayment }.map { item -> item.payment.amount }),
                    isLoading = false,
                )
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

        filters.selectedTag?.let { tag -> filtered = filtered.filter { tag in it.transaction.tagList } }
        if (filters.receivable) filtered = filtered.filter { it.allocation.owedByOthers > 0 }

        // Filter by free-text search (description, category, card nickname, last4)
        val q = filters.searchQuery.trim()
        if (q.isNotEmpty()) {
            val needle = q.searchable()
            filtered = filtered.filter {
                it.transaction.description.searchable().contains(needle) ||
                it.transaction.category.searchable().contains(needle) ||
                it.card.cardNickname.searchable().contains(needle) ||
                it.transaction.tagList.any { tag -> "#${tag.searchable()}".contains(needle) } ||
                Split.parse(it.transaction.split).any { share -> !share.isYou && share.name.searchable().contains(needle) } ||
                (it.allocation.owedByOthers > 0 && "por cobrar".startsWith(needle) && needle.length > 4) ||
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

    /** Los pagos no tienen categoría: ese filtro solo aplica a las compras. */
    private fun filterPayments(payments: List<PaymentWithCard>, filters: AllTransactionFilters): List<PaymentWithCard> {
        val (start, end) = getDateRange(filters)
        val needle = filters.searchQuery.trim().searchable()
        val filtered = payments.filter { item ->
            (start == null || end == null || item.payment.date in start..end) &&
                (filters.selectedCardId == null || item.card.id == filters.selectedCardId) &&
                (needle.isEmpty() || listOf(item.card.cardNickname, item.card.lastFourDigits, item.payment.notes, item.payment.kind.label, item.payment.person.orEmpty(), item.purchase?.description.orEmpty())
                    .any { it.searchable().contains(needle) })
        }
        return when (filters.sortBy) {
            SortOption.DATE_DESC -> filtered.sortedByDescending { it.payment.date }
            SortOption.DATE_ASC -> filtered.sortedBy { it.payment.date }
            SortOption.AMOUNT_DESC -> filtered.sortedByDescending { it.payment.amount }
            SortOption.AMOUNT_ASC -> filtered.sortedBy { it.payment.amount }
        }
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
