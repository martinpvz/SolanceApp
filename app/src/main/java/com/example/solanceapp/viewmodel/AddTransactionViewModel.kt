package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.utils.BillingPeriod
import com.example.solanceapp.utils.BillingPeriodUtils
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddTransactionUiState(
    val description: String = "",
    val amount: String = "",
    val category: String = "General",
    val notes: String = "",
    val transactionDate: Long = System.currentTimeMillis(),
    val cutoffDay: Int = 15,
    val paymentDueDay: Int = 20,
    val creditLimit: Double = 0.0,
    val outstandingBalance: Double = 0.0,
    val creditBalance: Double = 0.0,
    val availableCredit: Double = 0.0,
    val originalAmount: Double? = null,
    val availablePeriods: List<BillingPeriod> = emptyList(),
    val selectedPeriod: BillingPeriod? = null,
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null,
    // Nuevos campos para selección de tarjeta
    val selectedCardId: Long? = null,
    val availableCards: List<com.example.solanceapp.data.model.CreditCard> = emptyList(),
    val needsCardSelection: Boolean = false,
    // Campos para MSI
    val isInstallment: Boolean = false,
    val installmentMonths: Int = 3,
    val installmentMonthlyAmount: Double = 0.0,
    val isEditMode: Boolean = false,
    val hasInstallmentPayments: Boolean = false
)

@HiltViewModel
class AddTransactionViewModel @Inject constructor(
    private val repository: FinanceRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val cardId: Long? = savedStateHandle.get<Long>("cardId")
    private val transactionId: Long? = savedStateHandle.get<Long>("transactionId")

    private val _uiState = MutableStateFlow(AddTransactionUiState())
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()

    private var balanceJob: Job? = null

    init {
        if (cardId != null) {
            // Modo normal: editar o agregar a tarjeta específica
            loadCardInfo(cardId)
            transactionId?.let { loadTransaction(it) }
        } else {
            // Modo selección: necesita elegir tarjeta primero
            loadAvailableCards()
        }
    }
    
    private fun loadAvailableCards() {
        viewModelScope.launch {
            repository.getAllCards().firstOrNull()?.let { cards ->
                _uiState.update {
                    it.copy(
                        availableCards = cards,
                        needsCardSelection = true,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun selectCard(card: com.example.solanceapp.data.model.CreditCard) {
        _uiState.update {
            it.copy(
                selectedCardId = card.id,
                needsCardSelection = false,
                creditLimit = card.creditLimit
            )
        }
        loadCardInfo(card.id)
    }

    private fun loadCardInfo(targetCardId: Long) {
        viewModelScope.launch {
            val card = repository.getCardById(targetCardId).firstOrNull()
            if (card != null) {
                refreshPeriods(
                    cutoffDay = card.cutoffDay,
                    paymentDueDay = card.paymentDueDay,
                    targetDate = _uiState.value.transactionDate
                )
                _uiState.update {
                    it.copy(
                        selectedCardId = card.id,
                        creditLimit = card.creditLimit,
                        cutoffDay = card.cutoffDay,
                        paymentDueDay = card.paymentDueDay
                    )
                }
                observeOutstandingBalance(targetCardId)
            } else {
                _uiState.update {
                    it.copy(isLoading = false, error = "La tarjeta ya no existe")
                }
            }
        }
    }

    private fun loadTransaction(id: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val transaction = repository.getTransactionById(id).firstOrNull()
            if (transaction != null && (cardId == null || transaction.cardId == cardId)) {
                val transactionPayments = repository.getPaymentsByTransaction(id).firstOrNull() ?: emptyList()
                val hasPayments = transactionPayments.isNotEmpty()
                
                _uiState.update {
                    val loaded = it.copy(
                        description = transaction.description,
                        amount = transaction.amount.toString(),
                        category = transaction.category,
                        notes = transaction.notes,
                        transactionDate = transaction.date,
                        originalAmount = transaction.amount,
                        isLoading = false,
                        // Cargar campos MSI
                        isInstallment = transaction.isInstallment,
                        installmentMonths = transaction.installmentMonths,
                        installmentMonthlyAmount = transaction.installmentMonthlyAmount,
                        isEditMode = true,
                        hasInstallmentPayments = hasPayments
                    )
                    loaded.copy(availableCredit = availableForReplacement(loaded))
                }
                refreshPeriods(
                    cutoffDay = _uiState.value.cutoffDay,
                    paymentDueDay = _uiState.value.paymentDueDay,
                    targetDate = transaction.date
                )
            } else {
                _uiState.update {
                    it.copy(isLoading = false, error = "La transacción ya no existe")
                }
            }
        }
    }

    fun updateDescription(value: String) {
        _uiState.update { it.copy(description = value) }
    }

    fun updateAmount(value: String) {
        if (_uiState.value.hasInstallmentPayments) return
        // Permitir vacío o números válidos
        if (value.isEmpty()) {
            _uiState.update { it.copy(amount = value, installmentMonthlyAmount = 0.0) }
            return
        }
        
        if (!value.matches(Regex("\\d{0,9}(?:\\.\\d{0,2})?"))) return
        val newAmount = value.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return
        
        val currentState = _uiState.value
        val monthlyAmount = if (currentState.isInstallment && currentState.installmentMonths > 0) {
            MoneyMath.installmentAmount(newAmount, currentState.installmentMonths, 1)
        } else 0.0
        // Se permite terminar de escribir el monto; la validación al guardar muestra
        // cuánto crédito queda en vez de hacer que el campo parezca congelado.
        _uiState.update { it.copy(amount = value, installmentMonthlyAmount = monthlyAmount) }
    }

    fun updateCategory(value: String) {
        _uiState.update { it.copy(category = value) }
    }

    fun updateNotes(value: String) {
        _uiState.update { it.copy(notes = value) }
    }

    fun updateSelectedPeriod(period: BillingPeriod) {
        if (_uiState.value.hasInstallmentPayments) return
        _uiState.update { state ->
            val adjustedDate = clampDateToPeriod(state.transactionDate, period)
            state.copy(
                selectedPeriod = period,
                transactionDate = adjustedDate
            )
        }
    }
    
    fun toggleInstallment(enabled: Boolean) {
        if (_uiState.value.hasInstallmentPayments) return
        _uiState.update { state ->
            val monthlyAmount = if (enabled && state.installmentMonths > 0) {
                val amount = state.amount.toDoubleOrNull() ?: 0.0
                MoneyMath.installmentAmount(amount, state.installmentMonths, 1)
            } else 0.0
            
            state.copy(
                isInstallment = enabled,
                installmentMonthlyAmount = monthlyAmount
            )
        }
    }
    
    fun updateInstallmentMonths(months: Int) {
        if (_uiState.value.hasInstallmentPayments) return
        _uiState.update { state ->
            val monthlyAmount = if (state.isInstallment && months > 0) {
                val amount = state.amount.toDoubleOrNull() ?: 0.0
                MoneyMath.installmentAmount(amount, months, 1)
            } else 0.0
            
            state.copy(
                installmentMonths = months,
                installmentMonthlyAmount = monthlyAmount
            )
        }
    }

    fun updateTransactionDate(value: Long) {
        if (_uiState.value.hasInstallmentPayments) return
        _uiState.update { state ->
            val period = state.availablePeriods.firstOrNull { value in it.startDate..it.endDate }
            state.copy(transactionDate = value, selectedPeriod = period ?: state.selectedPeriod)
        }
    }

    fun saveTransaction() {
        val state = _uiState.value

        // Validar que se haya seleccionado una tarjeta
        val targetCardId = state.selectedCardId ?: cardId
        if (targetCardId == null) {
            _uiState.update { it.copy(error = "Debes seleccionar una tarjeta") }
            return
        }

        // Validation
        if (state.description.isBlank()) {
            _uiState.update { it.copy(error = "La descripción es requerida") }
            return
        }

        val amount = state.amount.toDoubleOrNull()
        if (amount == null || !MoneyMath.isValidPositiveMajor(amount)) {
            _uiState.update { it.copy(error = "Ingresa un monto válido") }
            return
        }

        val signedBalanceMinor = MoneyMath.toMinor(state.outstandingBalance) -
            MoneyMath.toMinor(state.creditBalance)
        val balanceWithoutCurrentMinor = signedBalanceMinor -
            MoneyMath.toMinor(state.originalAmount ?: 0.0)
        val newSignedBalanceMinor = balanceWithoutCurrentMinor + MoneyMath.toMinor(amount)
        if (state.creditLimit > 0 && newSignedBalanceMinor > MoneyMath.toMinor(state.creditLimit)) {
            val available = MoneyMath.fromMinor(
                (MoneyMath.toMinor(state.creditLimit) - balanceWithoutCurrentMinor).coerceAtLeast(0L)
            )
            val message = if (available <= 0.0) {
                "Tu tarjeta ya alcanzó el límite de crédito"
            } else {
                "Solo tienes disponible ${formatCurrency(available)}"
            }
            _uiState.update { it.copy(error = message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                // Si es edición, cargar valores existentes de installmentsPaid
                val existingTransaction = if (transactionId != null) {
                    repository.getTransactionById(transactionId).firstOrNull()
                } else null
                check(transactionId == null || existingTransaction != null) {
                    "La transacción ya no existe"
                }
                
                val normalizedAmount = MoneyMath.normalize(amount)
                val requestedInstallment = state.isInstallment
                val financialFieldsLocked = existingTransaction != null && state.hasInstallmentPayments
                val transaction = (existingTransaction ?: Transaction(
                    cardId = targetCardId,
                    description = state.description,
                    amount = normalizedAmount,
                )).copy(
                    cardId = targetCardId,
                    description = state.description.trim(),
                    amount = if (financialFieldsLocked) existingTransaction!!.amount else normalizedAmount,
                    category = state.category,
                    notes = state.notes.trim(),
                    date = if (financialFieldsLocked) existingTransaction!!.date else state.transactionDate,
                    isInstallment = if (financialFieldsLocked) existingTransaction!!.isInstallment else requestedInstallment,
                    installmentMonths = if (financialFieldsLocked) {
                        existingTransaction!!.installmentMonths
                    } else if (requestedInstallment) {
                        state.installmentMonths
                    } else {
                        0
                    },
                    installmentMonthlyAmount = if (financialFieldsLocked) {
                        existingTransaction!!.installmentMonthlyAmount
                    } else if (requestedInstallment) {
                        MoneyMath.installmentAmount(normalizedAmount, state.installmentMonths, 1)
                    } else {
                        0.0
                    },
                )

                if (transactionId != null) {
                    repository.updateTransaction(transaction)
                } else {
                    repository.insertTransaction(transaction)
                }
                
                _uiState.update { it.copy(isLoading = false, isSaved = true) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Error al guardar: ${e.message}"
                    )
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun prefillFromDetectedTransaction(
        amount: Double,
        description: String,
        cardLastDigits: String?,
        bankName: String,
        timestamp: Long,
        currencyCode: String,
    ) {
        val isMexicanPesos = currencyCode.equals("MXN", ignoreCase = true)
        _uiState.update {
            it.copy(
                amount = if (isMexicanPesos) MoneyMath.formatInput(amount) else "",
                description = description,
                transactionDate = timestamp,
                notes = if (isMexicanPesos) it.notes else {
                    "Cargo original: ${MoneyMath.formatInput(amount)} ${currencyCode.uppercase()}"
                },
                error = if (isMexicanPesos) null else {
                    "La notificación está en ${currencyCode.uppercase()}. Captura el equivalente en MXN para no mezclar monedas."
                },
            )
        }
        
        // Si hay dígitos de la tarjeta, intentar encontrar la tarjeta correspondiente
        if (cardLastDigits != null && cardLastDigits.length == 4) {
            viewModelScope.launch {
                val cards = repository.getAllCards().firstOrNull() ?: emptyList()
                val normalizedBank = bankName.lowercase()
                val matchingCard = cards.firstOrNull { card ->
                    card.lastFourDigits == cardLastDigits &&
                        (card.bankType.getDisplayName().lowercase().contains(normalizedBank) ||
                            normalizedBank.contains(card.bankType.name.lowercase().replace('_', ' ')))
                } ?: cards.firstOrNull { card -> card.lastFourDigits == cardLastDigits }
                
                if (matchingCard != null) {
                    selectCard(matchingCard)
                }
            }
        }
    }

    private fun refreshPeriods(
        cutoffDay: Int,
        paymentDueDay: Int,
        targetDate: Long
    ) {
        val periods = BillingPeriodUtils
            .getAvailablePeriods(cutoffDay, paymentDueDay)
            .sortedByDescending { it.endDate }

        _uiState.update { state ->
            val selected = periods.firstOrNull { targetDate in it.startDate..it.endDate }
                ?: periods.firstOrNull()
            val adjustedDate = selected?.let { clampDateToPeriod(targetDate, it) } ?: targetDate

            state.copy(
                cutoffDay = cutoffDay,
                paymentDueDay = paymentDueDay,
                availablePeriods = periods,
                selectedPeriod = selected,
                transactionDate = adjustedDate
            )
        }
    }

    private fun clampDateToPeriod(date: Long, period: BillingPeriod): Long {
        val start = period.startDate
        val end = period.endDate
        return when {
            date < start -> start
            date > end -> end
            else -> date
        }
    }

    private fun observeOutstandingBalance(targetCardId: Long) {
        balanceJob?.cancel()
        balanceJob = viewModelScope.launch {
            // Recalcular cuando cambien transacciones o pagos
            combine(
                repository.getTransactionsByCard(targetCardId),
                repository.getPaymentsByCard(targetCardId)
            ) { _, _ ->
                repository.calculateCardFinancialSnapshot(targetCardId)
            }.collect { financials ->
                _uiState.update { current ->
                    val updated = current.copy(
                        outstandingBalance = financials.currentBalance,
                        creditBalance = financials.creditBalance,
                    )
                    updated.copy(availableCredit = availableForReplacement(updated))
                }
            }
        }
    }

    private fun availableForReplacement(state: AddTransactionUiState): Double {
        if (state.creditLimit <= 0.0) return 0.0
        val signedBalanceMinor = MoneyMath.toMinor(state.outstandingBalance) -
            MoneyMath.toMinor(state.creditBalance)
        val balanceWithoutCurrentMinor = signedBalanceMinor -
            MoneyMath.toMinor(state.originalAmount ?: 0.0)
        return MoneyMath.fromMinor(
            (MoneyMath.toMinor(state.creditLimit) - balanceWithoutCurrentMinor).coerceAtLeast(0L)
        )
    }
}

private fun formatCurrency(value: Double): String {
    return FormatUtils.formatCurrency(value)
}
