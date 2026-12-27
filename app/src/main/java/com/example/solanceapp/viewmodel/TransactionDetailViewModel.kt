package com.example.solanceapp.viewmodel

import com.example.solanceapp.utils.RewardsCalculator
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Receipt
import com.example.solanceapp.data.model.Reminder
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.utils.ReminderDebt
import com.example.solanceapp.utils.Reminders
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.utils.PersonBalance
import com.example.solanceapp.utils.PersonPlan
import com.example.solanceapp.utils.SharedPurchases
import com.example.solanceapp.data.rates.DollarRates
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
    /** Millas, puntos o pesos de cashback que da. */
    val earned: Double = 0.0,
    val now: Long = System.currentTimeMillis(),
    /** Compra anterior con la que podría estar repetida. */
    val duplicateOf: Transaction? = null,
    /** Cómo va cada quien, tú primero. Vacío si es solo tuya. */
    val people: List<PersonBalance> = emptyList(),
    /** En una compra a meses, los meses de cada quien. */
    val plans: Map<String, PersonPlan> = emptyMap(),
    /** Para elegir de quién es; nulo mientras no se abre esa hoja. */
    val knownPeople: List<String>? = null,
    /** El recordatorio que tiene puesto. Nulo también si ya no hace falta porque pagaron. */
    val reminder: Reminder? = null,
    /** Quién debe su parte: a quién hay que recordárselo. */
    val debts: List<ReminderDebt> = emptyList(),
) {
    /** Ya pusieron dinero: no se pueden quitar del reparto. */
    val lockedPeople: Set<String> get() = (payments.mapNotNull { it.person } + Split.parse(transaction?.split.orEmpty()).filter { it.receipts.isNotEmpty() }.map { it.name }).toSet()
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
    private val rates: DollarRates = DollarRates(),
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
                rates.table,
            ) { transaction, card, cardTransactions, cardPayments, dollar ->
                if (transaction == null || card == null || transaction.cardId != card.id) {
                    return@combine TransactionDetailUiState(isLoading = false)
                }

                // Al borrar una compra, cada consulta se entera por su lado: se espera a que coincidan.
                val allocation = PaymentAllocationCalculator.allocate(cardTransactions, cardPayments)[transaction.id]
                    ?: return@combine null
                val linkedPayments = cardPayments
                    .filter { it.transactionId == transaction.id }
                    .sortedWith(compareByDescending<Payment> { it.date }.thenByDescending { it.id })

                val debts = Reminders.debts(transaction, card, allocation, System.currentTimeMillis())
                TransactionDetailUiState(
                    transaction = transaction,
                    debts = debts,
                    reminder = Reminder.parse(transaction.reminder)?.takeUnless { Reminders.isDone(it, debts, allocation.remainingAmount) },
                    card = card,
                    payments = linkedPayments,
                    totalPaid = allocation.totalPaid,
                    refunded = allocation.refunded,
                    earned = RewardsCalculator.earned(card, transaction, dollar, allocation.refunded),
                    generalPaid = allocation.generalPaid,
                    remainingAmount = allocation.remainingAmount,
                    isLoading = false,
                    people = allocation.people,
                    plans = if (!transaction.isInstallment) emptyMap() else SharedPurchases.billedMonths(transaction, card, System.currentTimeMillis()).let { billed ->
                        allocation.people.associate { it.name to SharedPurchases.plan(transaction, it, allocation.refunded, billed) }
                    },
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
                    _uiState.update { if (it.isDeleted && state.transaction == null) it else state.copy(error = it.error, isDeleted = it.isDeleted, knownPeople = it.knownPeople) }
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

    fun openSplit() {
        viewModelScope.launch {
            val people = try {
                SharedPurchases.knownPeople(repository.getAllTransactions().first(), repository.getAllCards().first(), cardId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                emptyList()
            }
            _uiState.update { it.copy(knownPeople = people) }
        }
    }

    fun closeSplit() = _uiState.update { it.copy(knownPeople = null) }

    fun setSplit(value: String) {
        closeSplit()
        change { it.copy(split = value) }
    }

    /** Nulo lo quita. */
    fun setReminder(reminder: Reminder?) {
        val id = _uiState.value.transaction?.id ?: return
        save { repository.setReminder(id, reminder) }
    }

    /** Lo que alguien te dio se anotó por error. */
    fun deleteReceipt(person: String, receipt: Receipt) = change { purchase ->
        purchase.copy(split = Split.format(Split.parse(purchase.split).map { if (Split.same(it.name, person)) it.copy(receipts = it.receipts - receipt) else it }))
    }

    private fun change(edit: (Transaction) -> Transaction) {
        val transaction = _uiState.value.transaction ?: return
        save { repository.updateTransaction(edit(transaction)) }
    }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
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
