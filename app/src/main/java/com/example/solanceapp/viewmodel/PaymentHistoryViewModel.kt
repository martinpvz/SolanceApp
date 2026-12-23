package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.di.ComputationDispatcher
import com.example.solanceapp.utils.BillingPeriod
import com.example.solanceapp.utils.BillingPeriodUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PaymentWithContext(
    val payment: Payment,
    val relatedTransaction: Transaction?,
)

data class PaymentHistoryUiState(
    val card: CreditCard? = null,
    val payments: List<PaymentWithContext> = emptyList(),
    val filteredPayments: List<PaymentWithContext> = emptyList(),
    val availablePeriods: List<BillingPeriod> = emptyList(),
    /** null = todos los pagos. */
    val selectedPeriod: BillingPeriod? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class PaymentHistoryViewModel @Inject constructor(
    private val repository: FinanceRepository,
    savedStateHandle: SavedStateHandle,
    @ComputationDispatcher private val computation: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {

    private val cardId: Long = savedStateHandle.get<Long>("cardId") ?: 0L
    private val initialStart: Long = savedStateHandle.get<Long>("start") ?: 0L
    private val initialEnd: Long = savedStateHandle.get<Long>("end") ?: 0L

    private val _uiState = MutableStateFlow(PaymentHistoryUiState())
    val uiState: StateFlow<PaymentHistoryUiState> = _uiState

    private var hasLoaded = false

    init {
        loadPayments()
    }

    private fun loadPayments() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            combine(
                repository.getCardById(cardId),
                repository.getPaymentsByCard(cardId),
                repository.getTransactionsByCard(cardId)
            ) { card, payments, transactions ->
                val transactionMap = transactions.associateBy { it.id }
                card to payments.sortedByDescending { it.date }.map { payment ->
                    PaymentWithContext(payment, payment.transactionId?.let(transactionMap::get))
                }
            }.conflate().flowOn(computation).catch { error ->
                _uiState.update {
                    it.copy(isLoading = false, error = error.message ?: "Error al cargar pagos")
                }
            }.collect { (card, paymentDetails) ->
                if (card != null) {
                    val periods = BillingPeriodUtils
                        .getAvailablePeriods(card.cutoffDay, card.paymentDueDay)
                        .sortedByDescending { it.startDate }

                    // Seleccionar por defecto el período actual (con pago más próximo)
                    val currentPeriod = BillingPeriodUtils
                        .getCurrentBillingPeriod(card.cutoffDay, card.paymentDueDay)

                    val routePeriod = periods.firstOrNull { period ->
                        initialStart <= period.endDate && initialEnd >= period.startDate
                    } ?: currentPeriod
                    // Tras la primera carga se respeta lo que se eligió, incluido "Todos".
                    val defaultPeriod = if (!hasLoaded) routePeriod else {
                        _uiState.value.selectedPeriod?.let { selected ->
                            periods.firstOrNull { it.endDate == selected.endDate } ?: selected
                        }
                    }
                    hasLoaded = true

                    val filtered = filterPayments(paymentDetails, defaultPeriod)

                    _uiState.update {
                        it.copy(
                            card = card,
                            payments = paymentDetails,
                            filteredPayments = filtered,
                            availablePeriods = periods,
                            selectedPeriod = defaultPeriod,
                            isLoading = false,
                            // Un borrado que falló se sigue explicando aunque lleguen datos nuevos.
                            error = it.error.takeIf { _ -> it.card != null }
                        )
                    }
                } else {
                    _uiState.update { it.copy(card = null, isLoading = false, error = "La tarjeta ya no existe") }
                }
            }
        }
    }

    fun selectPeriod(period: BillingPeriod?) {
        _uiState.update {
            it.copy(
                selectedPeriod = period,
                filteredPayments = filterPayments(it.payments, period)
            )
        }
    }

    fun deletePayment(payment: Payment) {
        viewModelScope.launch {
            try {
                repository.deletePaymentAndReconcile(payment.id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(error = "Error al eliminar pago: ${e.message}")
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun filterPayments(
        payments: List<PaymentWithContext>,
        period: BillingPeriod?,
    ): List<PaymentWithContext> {
        return if (period != null) {
            payments.filter { it.payment.date in period.startDate..period.endDate }
        } else payments
    }
}
