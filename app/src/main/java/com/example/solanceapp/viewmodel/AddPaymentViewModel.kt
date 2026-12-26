package com.example.solanceapp.viewmodel

import com.example.solanceapp.data.repository.SettledExpense
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.utils.CardPerson
import com.example.solanceapp.utils.SharedPurchases
import com.example.solanceapp.utils.FormatUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.utils.InstallmentManager
import com.example.solanceapp.utils.BillingPeriodUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.PaymentAllocationCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddPaymentUiState(
    val amount: String = "",
    val notes: String = "",
    val paymentDate: Long = System.currentTimeMillis(),
    val cardOutstandingBalance: Double = 0.0,
    val creditBalance: Double = 0.0,
    val creditLimit: Double = 0.0,
    val availableCredit: Double = 0.0,
    val transactionDescription: String? = null,
    val transactionAmount: Double = 0.0,
    val transactionDate: Long? = null,
    val transactionPaid: Double = 0.0,
    val transactionRemaining: Double = 0.0,
    val isTransactionPayment: Boolean = false,
    val paymentId: Long? = null,
    val originalAmount: Double = 0.0,
    val targetTransactionId: Long? = null,
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null,
    val showExcessPaymentDialog: Boolean = false,
    val excessAmount: Double = 0.0,
    val isInstallmentTransaction: Boolean = false,
    val installmentMonthlyAmount: Double = 0.0,
    val installmentTotalMonths: Int = 0,
    val installmentRemainingMonths: Int = 0,
    val installmentCurrentMonth: Int = 1,
    val unpaidInstallmentAmounts: List<Double> = emptyList(),
    val prepayMonths: Int = 1,
    val paymentMode: PaymentMode = PaymentMode.CURRENT_MONTH,
    val customAmount: String = "",
    /** Tarjetas para elegir cuando el pago no se abrió desde una de ellas. */
    val availableCards: List<CreditCard> = emptyList(),
    val selectedCardId: Long? = null,
    val kind: PaymentKind = PaymentKind.PAYMENT,
    /** Solo cuenta en una devolución o bonificación sin compra: de qué gasto se descuenta. */
    val category: String = "General",
    /** Ya devuelto de esta compra, sin contar lo que se está editando. */
    val transactionRefunded: Double = 0.0,
    val card: CreditCard? = null,
    /** Lo que pide el corte para no generar intereses. */
    val statementDue: Double = 0.0,
    /** El pago recién guardado todavía se puede quitar. */
    val canUndo: Boolean = false,
    /** Mientras se deshace no se puede salir: la pantalla vuelve al formulario. */
    val isUndoing: Boolean = false,
    /** Quiénes pueden pagar; sin nombre eres tú. Vacío si nada de esto se comparte. */
    val payers: List<String> = emptyList(),
    /** Quién paga. Vacío eres tú. */
    val person: String = "",
    /** Lo que le falta a quien paga, de esta compra o de toda la tarjeta. */
    val personOwes: Double = 0.0,
    /** De eso, lo que ya vence en este corte. Solo al pagar la tarjeta. */
    val personDue: Double = 0.0,
    /** Te dio el dinero a ti: baja lo que te debe, no el saldo de la tarjeta. */
    val toMe: Boolean = false,
) {
    val byOther: Boolean get() = person.isNotEmpty() && !isRefund
    /** Lo máximo que baja el saldo con este pago. */
    val cardPending: Double get() = if (isTransactionPayment) transactionRemaining else cardOutstandingBalance
    val refundable: Double get() = MoneyMath.normalize(transactionAmount - transactionRefunded).coerceAtLeast(0.0)
    val isRefund: Boolean get() = kind != PaymentKind.PAYMENT
}

enum class PaymentMode {
    CURRENT_MONTH,
    PREPAY_MONTHS,
    CUSTOM_AMOUNT,
}

@HiltViewModel
class AddPaymentViewModel @Inject constructor(
    private val repository: FinanceRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private var cardId: Long = savedStateHandle.get<Long>("cardId") ?: 0L
    private var balancesJob: Job? = null
    private var cardJob: Job? = null
    /** Lo último que se leyó: al cambiar quién paga se vuelve a calcular con lo mismo. */
    private var purchaseData: (() -> Unit)? = null
    private var cardData: (() -> Unit)? = null
    /** Mientras no se elija a mano, se propone según lo que falte en la tarjeta. */
    private var choseReceiver = false
    private val routeTransactionId: Long? = savedStateHandle.get<Long>("transactionId")
    private val routePaymentId: Long? = savedStateHandle.get<Long>("paymentId")

    private val _uiState = MutableStateFlow(AddPaymentUiState(
        kind = if (savedStateHandle.get<Boolean>("refund") == true) PaymentKind.REFUND else PaymentKind.PAYMENT,
        person = savedStateHandle.get<String>("person").orEmpty(),
    ))
    val uiState: StateFlow<AddPaymentUiState> = _uiState.asStateFlow()
    val isEdit: Boolean = routePaymentId != null

    init {
        if (cardId > 0L) {
            loadCard()
            observeBalances()
        } else {
            loadAvailableCards()
        }
        if (routePaymentId != null) {
            loadPayment(routePaymentId)
        } else if (routeTransactionId != null) {
            observeTransaction(routeTransactionId)
        }
    }

    private fun loadAvailableCards() {
        viewModelScope.launch {
            val cards = repository.getAllCards()
                .catch { error -> _uiState.update { it.copy(error = error.message ?: "No se pudieron cargar tus tarjetas") } }
                .firstOrNull().orEmpty()
            _uiState.update { it.copy(availableCards = cards) }
            cards.singleOrNull()?.let(::selectCard)
        }
    }

    fun selectCard(card: CreditCard) {
        if (_uiState.value.isLoading || _uiState.value.isSaved || card.id == cardId) return
        // El importe se elige mirando la deuda de esa tarjeta: con otra, ya no significa lo mismo.
        // Lo escrito antes de elegir la primera sí se conserva.
        val firstChoice = cardId <= 0L
        cardId = card.id
        choseReceiver = false
        _uiState.update { it.copy(selectedCardId = card.id, amount = if (firstChoice) it.amount else "", payers = emptyList(), person = "", toMe = false) }
        loadCard()
        observeBalances()
    }

    private fun loadCard() {
        // Con dos toques seguidos en tarjetas distintas manda el último.
        cardJob?.cancel()
        cardJob = viewModelScope.launch {
            val card = repository.getCardById(cardId).firstOrNull()
            if (card != null) {
                _uiState.update { it.copy(creditLimit = card.creditLimit, card = card) }
            } else {
                _uiState.update { it.copy(error = "La tarjeta ya no existe") }
            }
        }
    }

    private fun observeBalances() {
        balancesJob?.cancel()
        balancesJob = viewModelScope.launch {
            combine(
                repository.getTransactionsByCard(cardId),
                repository.getPaymentsByCard(cardId),
                repository.getCardById(cardId),
            ) { transactions, payments, card ->
                val others = payments.filter { it.id != _uiState.value.paymentId }
                val people = card?.let { SharedPurchases.onCard(it, transactions, PaymentAllocationCalculator.allocate(transactions, others)) }.orEmpty()
                repository.calculateCardFinancialSnapshot(cardId) to people
            }
                // Por ejemplo, si la tarjeta se borró mientras se calculaba.
                .catch { error -> _uiState.update { it.copy(error = error.message ?: "No se pudo calcular el saldo") } }
                .collect { (financials, people) ->
                    applyFinancials(financials)
                    if (routeTransactionId == null) cardData = { applyPeople(people) }.also { it() }
                }
        }
    }

    private fun applyFinancials(financials: com.example.solanceapp.utils.CardFinancialSnapshot) {
        _uiState.update { state ->
            if (state.isLoading || state.isSaved) return@update state
            val signedCurrentMinor = MoneyMath.toMinor(financials.currentBalance) -
                MoneyMath.toMinor(financials.creditBalance)
            val balanceBeforeEditedPaymentMinor = if (state.paymentId != null) {
                signedCurrentMinor + MoneyMath.toMinor(state.originalAmount)
            } else {
                signedCurrentMinor
            }
            state.copy(
                cardOutstandingBalance = MoneyMath.fromMinor(balanceBeforeEditedPaymentMinor.coerceAtLeast(0L)),
                creditBalance = MoneyMath.fromMinor((-balanceBeforeEditedPaymentMinor).coerceAtLeast(0L)),
                availableCredit = financials.availableCredit,
                statementDue = financials.nextStatement.amountToAvoidInterest,
            )
        }
    }

    /** Quién puede pagar la tarjeta y lo que debe de ella. */
    private fun applyPeople(people: List<CardPerson>) = _uiState.update { state ->
        if (state.isLoading || state.isSaved || state.isTransactionPayment) return@update state
        val person = people.firstOrNull { Split.same(it.name, state.person) }
        state.copy(
            payers = payers(people.map { it.name }, state.person), personOwes = person?.owes ?: 0.0, personDue = person?.dueNow ?: 0.0,
        ).withReceiver()
    }

    private fun payers(names: List<String>, chosen: String): List<String> =
        Split.distinct(listOf("") + names + chosen).takeIf { it.size > 1 }.orEmpty()

    /** Si en la tarjeta ya no se debe tanto, es que tú ya lo pagaste: lo normal es que te lo dé a ti. */
    private fun AddPaymentUiState.withReceiver(): AddPaymentUiState = copy(toMe = when {
        !byOther || paymentId != null -> false
        choseReceiver -> toMe
        else -> MoneyMath.toMinor(personOwes) > MoneyMath.toMinor(cardPending)
    })

    fun selectPerson(name: String) {
        val state = _uiState.value
        if (state.isLoading || state.isSaved || state.person == name) return
        choseReceiver = false
        // El importe se elige viendo lo que debe esa persona.
        _uiState.update { it.copy(person = name, amount = if (it.paymentId != null) it.amount else "", customAmount = "", paymentMode = PaymentMode.CURRENT_MONTH, prepayMonths = 1) }
        (if (state.isTransactionPayment) purchaseData else cardData)?.invoke()
        _uiState.update { if (it.paymentId == null && it.isInstallmentTransaction) it.copy(amount = suggestedAmount(it.installmentMonthlyAmount)) else it }
    }

    fun setToMe(value: Boolean) {
        choseReceiver = true
        _uiState.update { if (it.isLoading || it.isSaved || !it.byOther) it else it.copy(toMe = value) }
    }

    private fun observeTransaction(transactionId: Long) {
        viewModelScope.launch {
            combine(
                repository.getTransactionById(transactionId),
                repository.getTransactionsByCard(cardId),
                repository.getPaymentsByCard(cardId),
                repository.getCardById(cardId),
            ) { transaction, transactions, payments, card ->
                transaction?.let { { updateTransactionState(it, transactions, payments, card) } }
            }
                .catch { error -> _uiState.update { it.copy(error = error.message ?: "No se pudo cargar la compra") } }
                .collect { apply ->
                    if (apply != null) {
                        purchaseData = apply
                        apply()
                    } else {
                        _uiState.update { it.copy(error = "La transacción ya no existe") }
                    }
                }
        }
    }

    private fun updateTransactionState(
        transaction: Transaction,
        cardTransactions: List<Transaction>,
        cardPayments: List<Payment>,
        card: CreditCard?,
    ) {
        val currentPaymentId = _uiState.value.paymentId
        val paymentsWithoutCurrent = cardPayments.filter { it.id != currentPaymentId }
        val allocation = PaymentAllocationCalculator.allocate(
            cardTransactions,
            paymentsWithoutCurrent,
        )[transaction.id]
        val paidForTransaction = allocation?.totalPaid ?: 0.0
        val remaining = allocation?.remainingAmount ?: transaction.amount
        // También cuentan las que tienen fecha futura: entre todas no pueden pasar del precio.
        val refunded = MoneyMath.sumMajor(paymentsWithoutCurrent.filter { !it.isPayment && it.transactionId == transaction.id }.map { it.amount })
        val people = allocation?.people.orEmpty()
        val person = people.firstOrNull { Split.same(it.name, _uiState.value.person) }
        // Cada quien lleva sus propios meses: que tú adelantes no significa que los demás ya pagaron.
        val plan = if (person == null || card == null || !transaction.isInstallment) null
            else SharedPurchases.plan(transaction, person, allocation?.refunded ?: 0.0, SharedPurchases.billedMonths(transaction, card, System.currentTimeMillis()))
        val unpaidAmounts = if (plan != null) {
            plan.pending
        } else if (transaction.isInstallment) {
            InstallmentManager.nextUnpaidMonthAmounts(transaction, paidForTransaction, allocation?.refunded ?: 0.0)
        } else {
            emptyList()
        }
        val paidByMonth = InstallmentManager.appliedInstallmentAmounts(
            transaction,
            paidForTransaction,
            allocation?.refunded ?: 0.0,
        )
        val firstUnpaidMonth = (1..transaction.installmentMonths).firstOrNull { month ->
            val target = MoneyMath.toMinor(
                InstallmentManager.getInstallmentTargetAmount(transaction, month)
            )
            MoneyMath.toMinor(paidByMonth.getOrElse(month - 1) { 0.0 }) < target
        } ?: transaction.installmentMonths

        _uiState.update { state ->
            if (state.isLoading || state.isSaved) return@update state
            // Lo que ya venció de su parte, aunque sean dos meses; si va al corriente, el que sigue.
            val suggested = plan?.dueNow?.takeIf { it > 0 } ?: unpaidAmounts.firstOrNull()?.let { if (plan != null) it else it.coerceAtMost(remaining) } ?: 0.0
            state.copy(
                targetTransactionId = transaction.id,
                transactionDescription = transaction.description,
                transactionAmount = transaction.amount,
                transactionDate = transaction.date,
                transactionPaid = paidForTransaction,
                transactionRemaining = remaining,
                transactionRefunded = refunded,
                isTransactionPayment = true,
                isInstallmentTransaction = transaction.isInstallment,
                installmentMonthlyAmount = suggested,
                installmentTotalMonths = transaction.installmentMonths,
                installmentCurrentMonth = firstUnpaidMonth.coerceAtLeast(1),
                installmentRemainingMonths = unpaidAmounts.size,
                unpaidInstallmentAmounts = unpaidAmounts,
                payers = if (people.isEmpty() && state.person.isEmpty()) emptyList() else payers(people.map { it.name }, state.person),
                personOwes = person?.owes ?: 0.0,
                amount = when {
                    state.paymentId != null -> state.amount
                    state.isRefund -> if (state.targetTransactionId == null && state.amount.isBlank())
                        formatInputAmount(MoneyMath.normalize(transaction.amount - refunded).coerceAtLeast(0.0)) else state.amount
                    transaction.isInstallment && state.targetTransactionId == null && state.amount.isBlank() -> suggestedAmount(suggested)
                    else -> state.amount
                },
            ).withReceiver()
        }
    }

    /** Un pago, una devolución y una bonificación bajan el saldo, pero solo la primera es dinero que salió de tu bolsa. */
    fun selectKind(kind: PaymentKind) {
        val state = _uiState.value
        if (state.isLoading || state.isSaved || state.kind == kind) return
        _uiState.update {
            it.copy(
                kind = kind, showExcessPaymentDialog = false,
                // Sobre una compra, lo sugerido cambia: la mensualidad al pagar, lo devuelto completo al reembolsar.
                amount = when {
                    !it.isTransactionPayment || it.paymentId != null -> it.amount
                    kind == PaymentKind.REFUND -> formatInputAmount(it.refundable)
                    kind == PaymentKind.PAYMENT && it.isInstallmentTransaction -> suggestedAmount(it.installmentMonthlyAmount)
                    else -> ""
                },
                paymentMode = PaymentMode.CURRENT_MONTH,
            ).withReceiver()
        }
    }

    fun updateCategory(value: String) = _uiState.update { it.copy(category = value) }

    fun setPaymentMode(mode: PaymentMode, prepayMonths: Int = _uiState.value.prepayMonths) {
        val state = _uiState.value
        if (state.isLoading || state.isSaved) return
        val clampedMonths = prepayMonths.coerceIn(1, state.unpaidInstallmentAmounts.size.coerceAtLeast(1))
        val amount = when (mode) {
            PaymentMode.CURRENT_MONTH -> state.installmentMonthlyAmount
            PaymentMode.PREPAY_MONTHS -> MoneyMath.sumMajor(
                state.unpaidInstallmentAmounts.take(clampedMonths)
            )
            PaymentMode.CUSTOM_AMOUNT -> state.customAmount.toDoubleOrNull() ?: 0.0
        }.let { if (state.toMe) it else it.coerceAtMost(state.transactionRemaining) }

        _uiState.update {
            it.copy(
                paymentMode = mode,
                prepayMonths = clampedMonths,
                amount = if (mode == PaymentMode.CUSTOM_AMOUNT) it.customAmount else suggestedAmount(amount),
            )
        }
    }

    fun updatePrepayMonths(months: Int) {
        setPaymentMode(PaymentMode.PREPAY_MONTHS, months)
    }

    fun updateCustomAmount(value: String) {
        if (_uiState.value.isLoading || _uiState.value.isSaved || !isValidInput(value)) return
        _uiState.update {
            it.copy(
                customAmount = value,
                amount = if (it.paymentMode == PaymentMode.CUSTOM_AMOUNT) value else it.amount,
            )
        }
    }

    fun updateAmount(value: String) {
        if (_uiState.value.isLoading || _uiState.value.isSaved || !isValidInput(value)) return
        _uiState.update {
            // Con otro importe ya no se paga "este mes": la opción marcada debe decir lo que se va a pagar.
            val custom = it.isInstallmentTransaction || it.paymentMode == PaymentMode.CUSTOM_AMOUNT
            it.copy(
                amount = value,
                paymentMode = if (custom) PaymentMode.CUSTOM_AMOUNT else it.paymentMode,
                customAmount = if (custom) value else it.customAmount,
            )
        }
    }

    fun updateNotes(value: String) = _uiState.update { it.copy(notes = value) }

    fun updatePaymentDate(value: Long) = _uiState.update { it.copy(paymentDate = value) }

    fun savePayment() {
        val state = _uiState.value
        if (state.isLoading || state.isSaved) return
        if (isEdit && state.paymentId == null) {
            _uiState.update { it.copy(error = "No se puede editar un pago inexistente") }
            return
        }
        if (cardId <= 0L) {
            _uiState.update { it.copy(error = if (state.isRefund) "Elige la tarjeta" else "Elige la tarjeta que pagaste") }
            return
        }
        if (state.creditLimit <= 0.0) {
            _uiState.update { it.copy(error = "La tarjeta ya no existe o no está disponible") }
            return
        }
        val rawAmount = state.amount.toDoubleOrNull()
        if (rawAmount == null || !MoneyMath.isValidPositiveMajor(rawAmount)) {
            _uiState.update { it.copy(error = "Ingresa un monto válido") }
            return
        }
        val amount = MoneyMath.normalize(rawAmount)
        if (state.transactionDate?.let {
                BillingPeriodUtils.isBeforeCalendarDay(state.paymentDate, it)
            } == true
        ) {
            _uiState.update { it.copy(error = "La fecha no puede ser anterior a la compra") }
            return
        }
        if (state.isRefund) {
            if (state.isTransactionPayment && MoneyMath.toMinor(amount) > MoneyMath.toMinor(state.refundable)) {
                _uiState.update { it.copy(error = if (it.refundable <= 0) "Esta compra ya se devolvió completa" else "De esta compra solo falta devolver ${FormatUtils.formatCurrency(it.refundable)}") }
                return
            }
            confirmSavePayment()
            return
        }
        if (state.toMe) {
            val problem = when {
                MoneyMath.toMinor(state.personOwes) <= 0L -> "${state.person} ya no debe nada"
                MoneyMath.toMinor(amount) > MoneyMath.toMinor(state.personOwes) -> "${state.person} solo debe ${FormatUtils.formatCurrency(state.personOwes)}"
                BillingPeriodUtils.isBeforeCalendarDay(System.currentTimeMillis(), state.paymentDate) -> "Elige el día en que te lo dio"
                else -> null
            }
            if (problem != null) _uiState.update { it.copy(error = problem) } else confirmSavePayment()
            return
        }
        val excessMinor = MoneyMath.toMinor(amount) - MoneyMath.toMinor(state.cardPending)
        if (excessMinor > 0L && !state.showExcessPaymentDialog) {
            _uiState.update {
                it.copy(
                    showExcessPaymentDialog = true,
                    excessAmount = MoneyMath.fromMinor(excessMinor),
                )
            }
            return
        }
        confirmSavePayment()
    }

    fun confirmSavePayment() {
        val state = _uiState.value
        val amount = state.amount.toDoubleOrNull()?.takeIf(MoneyMath::isValidPositiveMajor) ?: return
        if (state.transactionDate?.let {
                BillingPeriodUtils.isBeforeCalendarDay(state.paymentDate, it)
            } == true
        ) {
            _uiState.update { it.copy(error = "La fecha no puede ser anterior a la compra") }
            return
        }
        if (state.isLoading || state.isSaved) return
        _uiState.update {
            it.copy(isLoading = true, error = null, showExcessPaymentDialog = false)
        }
        viewModelScope.launch {
            try {
                if (state.toMe) {
                    val before = repository.receiveFrom(state.person, cardId, state.targetTransactionId.takeIf { state.isTransactionPayment }, MoneyMath.normalize(amount), state.paymentDate)
                    undo = { repository.restoreSplits(before) }
                    _uiState.update { it.copy(isLoading = false, isSaved = true, canUndo = true) }
                    return@launch
                }
                val purchase = state.targetTransactionId?.takeIf { state.isTransactionPayment && !isEdit }?.let { repository.getTransactionById(it).firstOrNull() }
                val savedId = repository.savePaymentAtomic(
                    Payment(
                        id = state.paymentId ?: 0L,
                        cardId = cardId,
                        transactionId = state.targetTransactionId.takeIf { state.isTransactionPayment },
                        amount = MoneyMath.normalize(amount),
                        date = state.paymentDate,
                        notes = state.notes.trim(),
                        kind = state.kind,
                        category = state.category.takeIf { state.isRefund && !state.isTransactionPayment },
                        person = state.person.takeIf { state.byOther },
                    )
                )
                if (!isEdit) undo = {
                    if (purchase != null) repository.undoSettle(SettledExpense(savedId, purchase, 0.0)) else repository.deletePaymentAndReconcile(savedId)
                }
                _uiState.update { it.copy(isLoading = false, isSaved = true, canUndo = !isEdit) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Error al guardar: ${error.message ?: "operación no válida"}",
                    )
                }
            }
        }
    }

    /** Quita lo guardado y deja la compra como estaba, por si tenía el dinero apartado. */
    private var undo: (suspend () -> Unit)? = null

    /** Quita el pago recién registrado y regresa al formulario tal como estaba. */
    fun undoPayment() {
        val action = undo ?: return
        undo = null
        _uiState.update { it.copy(isUndoing = true) }
        viewModelScope.launch {
            try {
                // Aunque se cierre la pantalla, lo que se pidió deshacer se deshace.
                withContext(NonCancellable) { action() }
                _uiState.update { it.copy(isSaved = false, canUndo = false, isUndoing = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                undo = action
                _uiState.update { it.copy(isUndoing = false, error = "No se pudo deshacer: ${error.message ?: "inténtalo otra vez"}") }
            }
        }
    }

    private fun loadPayment(paymentId: Long) {
        viewModelScope.launch {
            val payment = repository.getPaymentById(paymentId).firstOrNull()
            if (payment != null) {
                _uiState.update {
                    it.copy(
                        paymentId = payment.id,
                        amount = formatInputAmount(payment.amount),
                        notes = payment.notes,
                        paymentDate = payment.date,
                        // Un pago con fecha futura todavía no se descuenta del saldo: no hay nada que devolverle.
                        originalAmount = if (payment.date <= System.currentTimeMillis()) payment.amount else 0.0,
                        isTransactionPayment = payment.transactionId != null,
                        targetTransactionId = payment.transactionId,
                        kind = payment.kind,
                        person = payment.person.orEmpty(),
                        category = payment.category ?: "General",
                    )
                }
                payment.transactionId?.let(::observeTransaction)
                if (payment.transactionId == null) observeBalances()
                try {
                    applyFinancials(repository.calculateCardFinancialSnapshot(cardId))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _uiState.update { it.copy(error = error.message ?: "No se pudo calcular el saldo") }
                }
            } else {
                _uiState.update { it.copy(error = "El pago ya no existe") }
            }
        }
    }

    fun dismissExcessDialog() = _uiState.update {
        it.copy(showExcessPaymentDialog = false, excessAmount = 0.0)
    }

    fun clearError() = _uiState.update { it.copy(error = null) }

    private fun isValidInput(value: String): Boolean {
        return value.isEmpty() || MoneyMath.isValidInput(value) && value.toDoubleOrNull()?.isFinite() == true
    }

    private fun formatInputAmount(value: Double): String = "%.2f".format(java.util.Locale.US, value)

    /** Sin nada que pagar no se sugiere «0.00». */
    private fun suggestedAmount(value: Double): String = if (MoneyMath.toMinor(value) > 0L) formatInputAmount(value) else ""
}
