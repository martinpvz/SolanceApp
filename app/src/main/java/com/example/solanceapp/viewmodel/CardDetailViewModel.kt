package com.example.solanceapp.viewmodel

import com.example.solanceapp.utils.NetSpending
import com.example.solanceapp.utils.RewardTotal
import com.example.solanceapp.utils.RewardsCalculator
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.AdditionalCard
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.utils.CardPerson
import com.example.solanceapp.utils.SharedPurchases
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.rates.DollarRates
import com.example.solanceapp.data.rates.DollarTable
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.notification.NotificationHelper
import com.example.solanceapp.utils.BillingPeriod
import com.example.solanceapp.utils.BillingPeriodUtils
import com.example.solanceapp.utils.DuplicateCharges
import com.example.solanceapp.utils.FeeWaiver
import com.example.solanceapp.utils.InstallmentManager
import com.example.solanceapp.utils.FinanceCalculator
import com.example.solanceapp.utils.PaymentAllocationCalculator
import com.example.solanceapp.utils.WaiverProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import com.example.solanceapp.di.ComputationDispatcher
import java.time.LocalDate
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
) : java.io.Serializable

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
    /** Devoluciones y bonificaciones del ciclo abierto: bajan el saldo sin ser pagos. */
    val currentPeriodRefunds: Double = 0.0,
    val waiver: WaiverProgress? = null,
    /** Lo ganado en el ciclo abierto; nulo si la tarjeta no da nada. */
    val rewards: RewardTotal? = null,
    val nextFee: LocalDate? = null,
    val duplicates: Set<Long> = emptySet(),
    /** Quién debe qué, tú primero. Vacío si la tarjeta es solo tuya. */
    val people: List<CardPerson> = emptyList(),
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
    val isDeleting: Boolean = false,
    val isDeleted: Boolean = false,
)

data class TransactionWithPayments(
    val transaction: Transaction,
    val totalPaid: Double,
    val linkedPaid: Double,
    val generalPaid: Double,
    val remainingAmount: Double,
    val paidInstallments: Int,
    val payments: List<Payment>,
    /** Lo que otros todavía no ponen. */
    val owed: Double = 0.0,
)

@HiltViewModel
class CardDetailViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val notificationHelper: NotificationHelper,
    savedStateHandle: SavedStateHandle,
    // Hilt entrega el hilo de cálculo; el valor por defecto mantiene deterministas las pruebas.
    @ComputationDispatcher private val computation: CoroutineDispatcher = Dispatchers.Main,
    private val rates: DollarRates = DollarRates(),
) : ViewModel() {

    private val cardId: Long = savedStateHandle.get<Long>("cardId") ?: 0L

    private val _uiState = MutableStateFlow(CardDetailUiState(isLoading = true))
    val uiState: StateFlow<CardDetailUiState> = _uiState.asStateFlow()

    private val today = MutableStateFlow(LocalDate.now())

    init {
        loadCardDetail()
    }

    /** Cortes y plazos dependen de la fecha: al volver a la app otro día se recalculan. */
    fun onResume() {
        today.value = LocalDate.now()
    }

    private fun loadCardDetail() {
        viewModelScope.launch {
            combine(
                repository.getCardById(cardId),
                repository.getTransactionsByCard(cardId),
                repository.getPaymentsByCard(cardId),
                today,
                rates.table,
            ) { card, transactions, payments, _, dollar -> card?.let { buildState(it, transactions, payments, dollar) } }
                .conflate()
                .flowOn(computation)
                .catch { error ->
                    _uiState.update { it.copy(isLoading = false, error = error.message ?: "Error desconocido") }
                }
                .collect { loaded ->
                    _uiState.update { current ->
                        when {
                            loaded != null -> loaded.copy(
                                filters = current.filters,
                                filteredTransactionDetails = applyFilters(
                                    loaded.transactionDetails, current.filters, loaded.card!!,
                                ),
                                error = current.error,
                                isDeleting = current.isDeleting,
                            )
                            // La tarjeta desaparece por el borrado en curso: no es un error.
                            current.isDeleting || current.isDeleted -> current
                            else -> current.copy(card = null, isLoading = false, error = "Tarjeta no encontrada")
                        }
                    }
                }
        }
    }

    private fun buildState(
        card: CreditCard,
        transactions: List<Transaction>,
        payments: List<Payment>,
        dollar: DollarTable,
    ): CardDetailUiState {
        val paymentsByTransaction = payments.filter { it.transactionId != null }.groupBy { it.transactionId!! }
        val allocations = PaymentAllocationCalculator.allocate(transactions, payments)
        val financials = FinanceCalculator.calculate(card, transactions, payments)
        val statement = financials.nextStatement
        return CardDetailUiState(
            card = card,
            transactionDetails = transactions.map { transaction ->
                val allocation = allocations.getValue(transaction.id)
                TransactionWithPayments(
                    transaction = transaction,
                    totalPaid = allocation.totalPaid,
                    linkedPaid = allocation.linkedPaid,
                    generalPaid = allocation.generalPaid,
                    remainingAmount = allocation.remainingAmount,
                    paidInstallments = InstallmentManager.fullyPaidMonths(transaction, allocation.totalPaid, allocation.refunded),
                    payments = paymentsByTransaction[transaction.id]?.sortedByDescending { it.date }.orEmpty(),
                    owed = allocation.owedByOthers,
                )
            },
            outstandingBalance = financials.currentBalance,
            creditBalance = financials.creditBalance,
            availableCredit = financials.availableCredit,
            overLimitAmount = financials.overLimitAmount,
            usagePercentage = financials.usagePercentage,
            currentPeriod = statement.period,
            openCyclePeriod = financials.openCycle,
            availablePeriods = BillingPeriodUtils.getAvailablePeriods(card.cutoffDay, card.paymentDueDay)
                .sortedByDescending { it.endDate },
            currentPeriodPurchases = financials.openCycleCharges,
            currentPeriodPayments = financials.openCyclePayments,
            currentPeriodRefunds = financials.openCycleRefunds,
            waiver = FeeWaiver.progress(card, transactions, payments),
            rewards = financials.openCycle.let { RewardsCalculator.onCard(card, NetSpending.entries(transactions, payments), it.startDate, it.endDate, dollar) },
            nextFee = FeeWaiver.nextFee(card),
            duplicates = DuplicateCharges.find(transactions, payments).keys,
            people = SharedPurchases.onCard(card, transactions, allocations),
            currentPeriodBalance = statement.amountToAvoidInterest,
            statementIsClosed = statement.isClosed,
            statementClosingBalance = statement.closingBalance,
            statementPaymentsAfterClose = statement.paymentsAfterClose,
            nextCutoffDate = BillingPeriodUtils.getNextCutoffDate(card.cutoffDay).time,
            nextPaymentDate = statement.period.paymentDueDate,
            availableCategories = transactions.map { it.category }.distinct().sorted(),
        )
    }

    /**
     * Borra la tarjeta y avisa con [CardDetailUiState.isDeleted]. La pantalla solo debe cerrarse
     * entonces: al cerrarla antes se cancelaba este alcance y el borrado podía quedar a medias.
     */
    fun deleteCard(card: CreditCard) {
        if (_uiState.value.isDeleting || _uiState.value.isDeleted) return
        _uiState.update { it.copy(isDeleting = true, error = null) }
        viewModelScope.launch {
            try {
                notificationHelper.cancelNotifications(card.id)
                repository.deleteCard(card)
                _uiState.update { it.copy(isDeleting = false, isDeleted = true) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                notificationHelper.scheduleNotification(card)
                _uiState.update {
                    it.copy(isDeleting = false, error = "Error al eliminar tarjeta: ${e.message}")
                }
            }
        }
    }

    fun saveAdditional(previous: AdditionalCard?, additional: AdditionalCard) = change { repository.saveAdditional(cardId, previous, additional) }

    fun deleteAdditional(additional: AdditionalCard) = change { repository.deleteAdditional(cardId, additional) }

    private fun change(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.message ?: "No se pudo guardar el cambio") }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(error = null) }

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
