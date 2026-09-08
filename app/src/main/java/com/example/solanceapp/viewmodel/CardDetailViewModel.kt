package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.notification.NotificationHelper
import com.example.solanceapp.utils.BillingPeriod
import com.example.solanceapp.utils.BillingPeriodUtils
import com.example.solanceapp.utils.InstallmentManager
import com.example.solanceapp.utils.FinanceCalculator
import com.example.solanceapp.utils.PaymentAllocationCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class TransactionSortOption {
    DATE_DESC,      // Más reciente primero (default)
    DATE_ASC,       // Más antigua primero
    ALPHA_ASC,      // Alfabético A-Z
    ALPHA_DESC,     // Alfabético Z-A
    AMOUNT_DESC,    // Mayor monto
    AMOUNT_ASC      // Menor monto
}

enum class PaymentStatusFilter {
    ALL,
    MARKED_AS_PAID,
    NOT_PAID,
    FULLY_PAID  // Pagada con pagos reales
}

data class TransactionFilters(
    val sortOption: TransactionSortOption = TransactionSortOption.DATE_DESC,
    val selectedCategory: String? = null,
    val selectedPeriod: BillingPeriod? = null,
    val paymentStatus: PaymentStatusFilter = PaymentStatusFilter.ALL
)

data class CardDetailUiState(
    val card: CreditCard? = null,
    val transactionDetails: List<TransactionWithPayments> = emptyList(),
    val filteredTransactionDetails: List<TransactionWithPayments> = emptyList(),
    val outstandingBalance: Double = 0.0,
    val creditBalance: Double = 0.0,
    val availableCredit: Double = 0.0,
    val overLimitAmount: Double = 0.0,
    val usagePercentage: Float = 0f,
    val currentPeriod: BillingPeriod? = null,
    val openCyclePeriod: BillingPeriod? = null,
    val availablePeriods: List<BillingPeriod> = emptyList(),
    val currentPeriodPurchases: Double = 0.0,
    val currentPeriodPayments: Double = 0.0,
    val currentPeriodBalance: Double = 0.0,
    val statementIsClosed: Boolean = false,
    val statementClosingBalance: Double = 0.0,
    val statementPaymentsAfterClose: Double = 0.0,
    val nextCutoffDate: Long? = null,
    val nextPaymentDate: Long? = null,
    val availableCategories: List<String> = emptyList(),
    val filters: TransactionFilters = TransactionFilters(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

data class TransactionWithPayments(
    val transaction: Transaction,
    val totalPaid: Double,
    val linkedPaid: Double,
    val generalPaid: Double,
    val remainingAmount: Double,
    val paidInstallments: Int,
    val payments: List<Payment>
)

@HiltViewModel
class CardDetailViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val notificationHelper: NotificationHelper,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val cardId: Long = savedStateHandle.get<Long>("cardId") ?: 0L

    private val _uiState = MutableStateFlow(CardDetailUiState(isLoading = true))
    val uiState: StateFlow<CardDetailUiState> = _uiState.asStateFlow()

    init {
        loadCardDetail()
    }

    private fun loadCardDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val cardFlow = repository.getCardById(cardId)
                val transactionsFlow = repository.getTransactionsByCard(cardId)
                val paymentsFlow = repository.getPaymentsByCard(cardId)

                combine(
                    cardFlow,
                    transactionsFlow,
                    paymentsFlow,
                ) { card, transactions, payments ->
                    Triple(card, transactions, payments)
                }.catch { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Error desconocido"
                        )
                    }
                }.collect { (card, transactions, payments) ->
                    if (card != null) {
                        val paymentsByTransaction = payments
                            .filter { it.transactionId != null }
                            .groupBy { it.transactionId!! }
                        val allocations = PaymentAllocationCalculator.allocate(
                            transactions,
                            payments,
                        )

                        val transactionDetails = transactions.map { transaction ->
                            val transactionPayments = paymentsByTransaction[transaction.id]
                                ?.sortedByDescending { it.date } ?: emptyList()
                            val allocation = requireNotNull(allocations[transaction.id])

                            TransactionWithPayments(
                                transaction = transaction,
                                totalPaid = allocation.totalPaid,
                                linkedPaid = allocation.linkedPaid,
                                generalPaid = allocation.generalPaid,
                                remainingAmount = allocation.remainingAmount,
                                paidInstallments = InstallmentManager.fullyPaidMonths(
                                    transaction,
                                    allocation.totalPaid,
                                ),
                                payments = transactionPayments
                            )
                        }

                        val financials = FinanceCalculator.calculate(card, transactions, payments)

                        val currentPeriod = financials.nextStatement.period
                        val currentPeriodPurchases = financials.openCycleCharges
                        val currentPeriodPayments = financials.openCyclePayments
                        val currentPeriodBalance = financials.nextStatement.amountToAvoidInterest

                        val nextCutoffDate = BillingPeriodUtils.getNextCutoffDate(card.cutoffDay).time
                        val nextPaymentDate = financials.nextStatement.period.paymentDueDate

                        // Obtener períodos disponibles
                        val availablePeriods = BillingPeriodUtils.getAvailablePeriods(
                            card.cutoffDay,
                            card.paymentDueDay
                        ).sortedByDescending { it.endDate }

                        // Obtener categorías disponibles
                        val categories = transactions.map { it.category }.distinct().sorted()

                        val currentFilters = _uiState.value.filters

                        _uiState.update {
                            it.copy(
                                card = card,
                                transactionDetails = transactionDetails,
                                filteredTransactionDetails = applyFilters(
                                    transactionDetails,
                                    currentFilters,
                                    card,
                                ),
                                outstandingBalance = financials.currentBalance,
                                creditBalance = financials.creditBalance,
                                availableCredit = financials.availableCredit,
                                overLimitAmount = financials.overLimitAmount,
                                usagePercentage = financials.usagePercentage,
                                currentPeriod = currentPeriod,
                                openCyclePeriod = financials.openCycle,
                                availablePeriods = availablePeriods,
                                currentPeriodPurchases = currentPeriodPurchases,
                                currentPeriodPayments = currentPeriodPayments,
                                currentPeriodBalance = currentPeriodBalance,
                                statementIsClosed = financials.nextStatement.isClosed,
                                statementClosingBalance = financials.nextStatement.closingBalance,
                                statementPaymentsAfterClose = financials.nextStatement.paymentsAfterClose,
                                nextCutoffDate = nextCutoffDate,
                                nextPaymentDate = nextPaymentDate,
                                availableCategories = categories,
                                filters = currentFilters,
                                isLoading = false,
                                error = null
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                card = null,
                                isLoading = false,
                                error = "Tarjeta no encontrada"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Error al cargar detalles"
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

    fun updateFilters(filters: TransactionFilters) {
        val currentState = _uiState.value
        val filtered = currentState.card?.let { card ->
            applyFilters(
                currentState.transactionDetails,
                filters,
                card,
            )
        } ?: emptyList()
        _uiState.update {
            it.copy(
                filters = filters,
                filteredTransactionDetails = filtered
            )
        }
    }

    private fun applyFilters(
        transactions: List<TransactionWithPayments>,
        filters: TransactionFilters,
        card: CreditCard,
    ): List<TransactionWithPayments> {
        var filtered = transactions

        // Filtrar por período
        filters.selectedPeriod?.let { period ->
            filtered = filtered.filter { detail ->
                val transaction = detail.transaction
                
                if (transaction.isInstallment) {
                    // Para MSI, mostrar siempre la transacción mientras no esté completamente pagada
                    val monthNumber = InstallmentManager.getInstallmentMonthForPeriod(
                        transaction,
                        period,
                        card.cutoffDay,
                        card.paymentDueDay,
                    )
                    // Mostrar si el mes está dentro del rango de la compra
                    monthNumber != null && monthNumber <= transaction.installmentMonths
                } else {
                    // Para transacciones normales, usar helper común
                    com.example.solanceapp.utils.BillingPeriodUtils.isWithinBillingWindow(transaction.date, period)
                }
            }
        }

        // Filtrar por categoría
        filters.selectedCategory?.let { category ->
            filtered = filtered.filter { it.transaction.category == category }
        }

        // Filtrar por estado de pago
        filtered = when (filters.paymentStatus) {
            PaymentStatusFilter.ALL -> filtered
            PaymentStatusFilter.MARKED_AS_PAID -> {
                filtered.filter { it.transaction.markedAsPaid && it.remainingAmount > 0.0 }
            }
            PaymentStatusFilter.NOT_PAID -> {
                // "Apartado" no equivale a pago: sigue siendo saldo pendiente.
                filtered.filter { it.remainingAmount > 0.0 }
            }
            PaymentStatusFilter.FULLY_PAID -> {
                filtered.filter { it.remainingAmount <= 0.0 }
            }
        }

        // Ordenar
        filtered = when (filters.sortOption) {
            TransactionSortOption.DATE_DESC -> filtered.sortedByDescending { it.transaction.date }
            TransactionSortOption.DATE_ASC -> filtered.sortedBy { it.transaction.date }
            TransactionSortOption.ALPHA_ASC -> filtered.sortedBy { it.transaction.description.lowercase() }
            TransactionSortOption.ALPHA_DESC -> filtered.sortedByDescending { it.transaction.description.lowercase() }
            TransactionSortOption.AMOUNT_DESC -> filtered.sortedByDescending { it.transaction.amount }
            TransactionSortOption.AMOUNT_ASC -> filtered.sortedBy { it.transaction.amount }
        }

        return filtered
    }
}
