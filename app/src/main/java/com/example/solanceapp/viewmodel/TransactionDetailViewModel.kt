package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.PaymentAllocationCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TransactionDetailUiState(
    val transaction: Transaction? = null,
    val card: CreditCard? = null,
    val payments: List<Payment> = emptyList(),
    val totalPaid: Double = 0.0,
    val linkedPaid: Double = 0.0,
    val generalPaid: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val isLoading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class TransactionDetailViewModel @Inject constructor(
    private val repository: FinanceRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val cardId: Long = savedStateHandle.get<Long>("cardId") ?: 0L
    private val transactionId: Long = savedStateHandle.get<Long>("transactionId") ?: 0L

    private val _uiState = MutableStateFlow(TransactionDetailUiState())
    val uiState: StateFlow<TransactionDetailUiState> = _uiState.asStateFlow()

    init {
        loadTransactionDetail()
    }

    private fun loadTransactionDetail() {
        viewModelScope.launch {
            combine(
                repository.getTransactionById(transactionId),
                repository.getCardById(cardId),
                repository.getTransactionsByCard(cardId),
                repository.getPaymentsByCard(cardId),
            ) { transaction, card, cardTransactions, cardPayments ->
                if (transaction == null || card == null || transaction.cardId != card.id) {
                    return@combine TransactionDetailUiState(isLoading = false)
                }

                val allocation = requireNotNull(
                    PaymentAllocationCalculator.allocate(cardTransactions, cardPayments)[transaction.id]
                )
                val linkedPayments = cardPayments
                    .filter { it.transactionId == transaction.id }
                    .sortedWith(compareByDescending<Payment> { it.date }.thenByDescending { it.id })

                TransactionDetailUiState(
                    transaction = transaction,
                    card = card,
                    payments = linkedPayments,
                    totalPaid = allocation.totalPaid,
                    linkedPaid = allocation.linkedPaid,
                    generalPaid = allocation.generalPaid,
                    remainingAmount = allocation.remainingAmount,
                    isLoading = false
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun deletePayment(paymentId: Long) {
        viewModelScope.launch {
            try {
                repository.deletePaymentAndReconcile(paymentId)
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(error = "No se pudo eliminar el pago: ${error.message ?: "error desconocido"}")
                }
            }
        }
    }

    fun toggleMarkAsPaid() {
        viewModelScope.launch {
            try {
                val state = _uiState.value
                state.transaction?.let { transaction ->
                    if (transaction.markedAsPaid) {
                        repository.updateTransaction(
                            transaction.copy(
                                markedAsPaid = false,
                                markedAsPaidDate = null
                            )
                        )
                    } else {
                        if (MoneyMath.toMinor(state.remainingAmount) <= 0L) return@launch
                        // Esta marca solo representa dinero apartado; no altera saldos.
                        repository.updateTransaction(
                            transaction.copy(
                                markedAsPaid = true,
                                markedAsPaidDate = System.currentTimeMillis()
                            )
                        )
                    }
                }
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(error = "No se pudo actualizar la marca: ${error.message ?: "error desconocido"}")
                }
            }
        }
    }

    fun deleteTransaction(onSuccess: () -> Unit) {
        viewModelScope.launch {
            try {
                _uiState.value.transaction?.let { transaction ->
                    repository.deleteTransaction(transaction)
                    onSuccess()
                }
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(error = "No se pudo eliminar la compra: ${error.message ?: "error desconocido"}")
                }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(error = null) }
}
