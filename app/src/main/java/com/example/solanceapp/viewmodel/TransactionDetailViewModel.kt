package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.di.ComputationDispatcher
import com.example.solanceapp.utils.DuplicateCharges
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.PaymentAllocationCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TransactionDetailUiState(
    val transaction: Transaction? = null,
    val card: CreditCard? = null,
    val payments: List<Payment> = emptyList(),
    val totalPaid: Double = 0.0,
    val generalPaid: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val isLoading: Boolean = true,
    val error: String? = null,
    /** Se borró desde aquí: la pantalla se está cerrando. */
    val isDeleted: Boolean = false,
    /** Ya devuelto. Una devolución con fecha futura todavía no cuenta. */
    val refunded: Double = 0.0,
    val now: Long = System.currentTimeMillis(),
    /** Compra anterior con la que podría estar repetida. */
    val duplicateOf: Transaction? = null,
) {
    /** Pagos ligados que ya se hicieron, completos: son los mismos que se listan abajo. */
    val linkedPaid: Double get() = MoneyMath.sumMajor(payments.filter { it.isPayment && it.date <= now }.map { it.amount })
    /** Pagado de más por esta compra, casi siempre porque después la devolvieron. Cubre otras de la tarjeta. */
    val overpaid: Double
        get() = MoneyMath.normalize(linkedPaid + refunded - (transaction?.amount ?: 0.0)).coerceAtLeast(0.0)
}

@HiltViewModel
class TransactionDetailViewModel @Inject constructor(
    private val repository: FinanceRepository,
    savedStateHandle: SavedStateHandle,
    @ComputationDispatcher private val computation: CoroutineDispatcher = Dispatchers.Main,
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

                // Al borrar una compra, cada consulta se entera por su lado: se espera a que coincidan.
                val allocation = PaymentAllocationCalculator.allocate(cardTransactions, cardPayments)[transaction.id]
                    ?: return@combine null
                val linkedPayments = cardPayments
                    .filter { it.transactionId == transaction.id }
                    .sortedWith(compareByDescending<Payment> { it.date }.thenByDescending { it.id })

                TransactionDetailUiState(
                    transaction = transaction,
                    card = card,
                    payments = linkedPayments,
                    totalPaid = allocation.totalPaid,
                    refunded = allocation.refunded,
                    generalPaid = allocation.generalPaid,
                    remainingAmount = allocation.remainingAmount,
                    isLoading = false,
                    duplicateOf = DuplicateCharges.find(cardTransactions, cardPayments)[transaction.id],
                )
            }
                .filterNotNull()
                .conflate()
                .flowOn(computation)
                .catch { error -> _uiState.update { it.copy(isLoading = false, error = error.message ?: "No se pudo cargar la compra") } }
                .collect { state ->
                    // El aviso de un error no se borra porque lleguen datos nuevos.
                    // Tras borrar la compra se deja lo último que se vio mientras la pantalla se cierra.
                    _uiState.update { if (it.isDeleted && state.transaction == null) it else state.copy(error = it.error, isDeleted = it.isDeleted) }
                }
        }
    }

    fun deletePayment(paymentId: Long) {
        viewModelScope.launch {
            try {
                repository.deletePaymentAndReconcile(paymentId)
            } catch (cancelled: CancellationException) {
                throw cancelled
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
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(error = "No se pudo actualizar la marca: ${error.message ?: "error desconocido"}")
                }
            }
        }
    }

    /** No es un cobro doble: se deja de avisar. */
    fun confirmNotDuplicate() = change { it.copy(duplicateReviewed = true) }

    fun setReimbursable(value: Boolean) = change { it.copy(reimbursable = value, reimbursedAt = null) }

    fun setReimbursed(value: Boolean) = change { it.copy(reimbursedAt = if (value) System.currentTimeMillis() else null) }

    private fun change(edit: (Transaction) -> Transaction) {
        val transaction = _uiState.value.transaction ?: return
        viewModelScope.launch {
            try {
                repository.updateTransaction(edit(transaction))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(error = "No se pudo guardar el cambio: ${error.message ?: "error desconocido"}") }
            }
        }
    }

    fun deleteTransaction(onSuccess: () -> Unit) {
        val transaction = _uiState.value.transaction ?: return
        if (_uiState.value.isDeleted) return
        // Se marca antes: la base avisa del cambio antes de que termine esta función.
        _uiState.update { it.copy(isDeleted = true) }
        viewModelScope.launch {
            try {
                repository.deleteTransaction(transaction)
                onSuccess()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(isDeleted = false, error = "No se pudo eliminar la compra: ${error.message ?: "error desconocido"}")
                }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(error = null) }
}
