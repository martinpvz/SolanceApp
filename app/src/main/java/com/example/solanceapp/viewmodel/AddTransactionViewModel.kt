package com.example.solanceapp.viewmodel

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.MerchantRule
import com.example.solanceapp.data.model.Tags
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.utils.SharedPurchases
import com.example.solanceapp.data.model.DetectionStatus
import com.example.solanceapp.data.rates.DollarRates
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.utils.AdvisorData
import com.example.solanceapp.utils.CardAdvice
import com.example.solanceapp.utils.ForeignCurrency
import com.example.solanceapp.utils.MerchantCatalog
import com.example.solanceapp.utils.BillingPeriod
import com.example.solanceapp.utils.BillingPeriodUtils
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.flow.catch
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
    /** Lo que esta compra ya suma al saldo de hoy; nulo si es nueva o tiene fecha futura. */
    val originalAmount: Double? = null,
    /** El importe guardado de la compra que se edita. */
    val savedAmount: Double? = null,
    val availablePeriods: List<BillingPeriod> = emptyList(),
    val selectedPeriod: BillingPeriod? = null,
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null,
    // Nuevos campos para selección de tarjeta
    val selectedCardId: Long? = null,
    /** La elegida, también cuando viene fija y no hay lista. */
    val card: CreditCard? = null,
    val availableCards: List<com.example.solanceapp.data.model.CreditCard> = emptyList(),
    val needsCardSelection: Boolean = false,
    // Campos para MSI
    val isInstallment: Boolean = false,
    val installmentMonths: Int = DEFAULT_INSTALLMENT_MONTHS,
    val installmentMonthlyAmount: Double = 0.0,
    val isEditMode: Boolean = false,
    val hasInstallmentPayments: Boolean = false,
    /** Compra que viene de Por revisar. */
    val isDetected: Boolean = false,
    /** Cómo se leyó el comercio en el aviso, para ofrecer recordar la corrección. */
    val detectedName: String? = null,
    val detectedCategory: String? = null,
    val rememberMerchant: Boolean = true,
    val tags: List<String> = emptyList(),
    val knownTags: List<String> = emptyList(),
    /** Etiqueta a medio escribir: se conserva al girar y se agrega al guardar. */
    val tagDraft: String = "",
    /** De quién es, ver [Split]. */
    val split: String = "",
    val knownPeople: List<String> = emptyList(),
    /** Ya pusieron dinero para esta compra. */
    val lockedPeople: Set<String> = emptySet(),
    /** Importe en la moneda en que se cobró. Es solo informativo: [amount] siempre son pesos. */
    val foreignAmount: String = "",
    val foreignCurrency: String? = null,
    /** El importe en pesos salió del último tipo de cambio usado, no del banco. */
    val amountIsEstimate: Boolean = false,
    /** Tarjetas de la que más conviene a la que menos; vacía si no hay qué elegir. */
    val advice: List<CardAdvice> = emptyList(),
) {
    val merchantChanged: Boolean
        get() = isDetected && description.isNotBlank() && detectedName != null && detectedName != "Compra detectada" &&
            (description.trim() != detectedName || category != detectedCategory)
    val foreignLabel: String?
        get() = foreignCurrency?.let { code -> foreignAmount.toDoubleOrNull()?.takeIf { it > 0 }?.let { ForeignCurrency.format(it, code) } }
}

@HiltViewModel
class AddTransactionViewModel @Inject constructor(
    private val repository: FinanceRepository,
    savedStateHandle: SavedStateHandle,
    private val planning: PlanningRepository? = null,
    private val rates: DollarRates = DollarRates(),
) : ViewModel() {

    private val cardId: Long? = savedStateHandle.get<Long>("cardId")
    private val transactionId: Long? = savedStateHandle.get<Long>("transactionId")

    private val detectedId: Long? = savedStateHandle.get<Long>("detectedId")?.takeIf { it > 0 }
    /** Mientras no se elija una categoría a mano, se sugiere según el nombre del comercio. */
    private var categoryChosen = false
    private var rules: List<MerchantRule> = emptyList()
    private var history: List<Transaction> = emptyList()
    private var allCards: List<CreditCard> = emptyList()
    private var advisor: AdvisorData? = null

    private val _uiState = MutableStateFlow(AddTransactionUiState())
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()

    private var balanceJob: Job? = null
    private var cardJob: Job? = null

    init {
        if (cardId != null) {
            // Modo normal: editar o agregar a tarjeta específica
            loadCardInfo(cardId)
            transactionId?.let { loadTransaction(it) }
        } else {
            // Modo selección: necesita elegir tarjeta primero
            loadAvailableCards()
            detectedId?.let(::loadDetected)
        }
        loadContext()
    }

    /** Lo ya aprendido: comercios, etiquetas, tipos de cambio y qué tarjeta conviene. */
    private fun loadContext() {
        viewModelScope.launch {
            try {
                rules = planning?.merchantRules?.firstOrNull().orEmpty()
                history = repository.getAllTransactions().firstOrNull().orEmpty()
                allCards = repository.getAllCards().firstOrNull().orEmpty()
                refreshPeople()
                val tags = history.flatMap { it.tagList }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
                _uiState.update { it.copy(knownTags = tags) }
                // Una compra que ya pasó o que se abrió desde su tarjeta no necesita consejo.
                if (cardId == null && detectedId == null) {
                    val cards = repository.getAllCards().firstOrNull().orEmpty()
                    if (cards.size > 1) advisor = AdvisorData.of(cards, history, repository.getAllPayments().firstOrNull().orEmpty(), rates.table.value.latest)
                }
                refreshAdvice()
                watchDollar()
                estimatePesos()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Son ayudas: sin ellas el formulario funciona igual.
            }
        }
    }

    /** Al abrir la app el dólar puede llegar después que el formulario. */
    private fun watchDollar() {
        if (advisor?.cards?.any { it.reward?.followsDollar == true } != true) return
        viewModelScope.launch {
            rates.table.map { it.latest }.distinctUntilChanged().collect { advisor = advisor?.with(it); refreshAdvice() }
        }
    }

    private fun refreshAdvice() {
        val data = advisor ?: return
        _uiState.update { it.copy(advice = data.rank(it.amount.toDoubleOrNull(), it.category, it.isInstallment)) }
    }

    private fun loadDetected(id: Long) {
        viewModelScope.launch {
            val purchase = planning?.detected(id)
            if (purchase == null || purchase.status == DetectionStatus.SAVED) {
                _uiState.update { it.copy(error = "Esta compra ya se había guardado.") }
                return@launch
            }
            _uiState.update { it.copy(isDetected = true, category = purchase.category, detectedName = purchase.merchant, detectedCategory = purchase.category) }
            categoryChosen = purchase.category != "General"
            prefillFromDetectedTransaction(
                amount = purchase.amount, description = purchase.merchant, cardLastDigits = purchase.cardLastDigits,
                bankName = purchase.bankName, timestamp = purchase.postedAt, currencyCode = purchase.currencyCode,
            )
            if (purchase.installmentMonths > 0) {
                updateInstallmentMonths(purchase.installmentMonths)
                toggleInstallment(true)
            }
        }
    }
    
    private fun loadAvailableCards() {
        viewModelScope.launch {
            repository.getAllCards()
                .catch { error -> _uiState.update { it.copy(isLoading = false, error = error.message ?: "No se pudieron cargar tus tarjetas") } }
                .firstOrNull()?.let { cards ->
                _uiState.update {
                    it.copy(
                        availableCards = cards,
                        needsCardSelection = it.selectedCardId == null,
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
        refreshPeople()
    }

    private fun loadCardInfo(targetCardId: Long) {
        // Con dos toques seguidos en tarjetas distintas manda el último.
        cardJob?.cancel()
        cardJob = viewModelScope.launch {
            val card = repository.getCardById(targetCardId).firstOrNull()
            if (card != null) {
                refreshPeriods(
                    cutoffDay = card.cutoffDay,
                    paymentDueDay = card.paymentDueDay,
                )
                _uiState.update {
                    it.copy(
                        selectedCardId = card.id,
                        card = card,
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
                        amount = MoneyMath.formatEditable(transaction.amount),
                        category = transaction.category,
                        notes = transaction.notes,
                        tags = transaction.tagList,
                        split = transaction.split,
                        lockedPeople = (transactionPayments.mapNotNull { payment -> payment.person } +
                            Split.parse(transaction.split).filter { share -> share.receipts.isNotEmpty() }.map { share -> share.name }).toSet(),
                        foreignCurrency = transaction.originalCurrency,
                        foreignAmount = transaction.originalAmount?.let(MoneyMath::formatEditable).orEmpty(),
                        transactionDate = transaction.date,
                        // Un cargo con fecha futura todavía no forma parte del saldo.
                        originalAmount = transaction.amount.takeIf {
                            transaction.date <= System.currentTimeMillis()
                        },
                        savedAmount = transaction.amount,
                        isLoading = false,
                        // Cargar campos MSI
                        isInstallment = transaction.isInstallment,
                        // Una compra normal guarda 0 meses: se conserva un plazo válido por si se activa MSI.
                        installmentMonths = transaction.installmentMonths.takeIf { months -> months > 0 }
                            ?: DEFAULT_INSTALLMENT_MONTHS,
                        installmentMonthlyAmount = transaction.installmentMonthlyAmount,
                        isEditMode = true,
                        hasInstallmentPayments = hasPayments
                    )
                    loaded.copy(availableCredit = availableForReplacement(loaded))
                }
                refreshPeriods(
                    cutoffDay = _uiState.value.cutoffDay,
                    paymentDueDay = _uiState.value.paymentDueDay,
                )
            } else {
                _uiState.update {
                    it.copy(isLoading = false, error = "La transacción ya no existe")
                }
            }
        }
    }

    fun updateDescription(value: String) {
        _uiState.update {
            val suggested = if (categoryChosen || it.isEditMode) it.category
            else learnedCategory(value) ?: MerchantCatalog.suggestCategory(value) ?: "General"
            it.copy(description = value, category = suggested)
        }
        refreshAdvice()
    }

    private fun learnedCategory(name: String): String? {
        val key = MerchantCatalog.key(name).takeIf { it.isNotBlank() } ?: return null
        return rules.firstOrNull { it.key == key || MerchantCatalog.key(it.name) == key }?.category
    }

    fun updateAmount(value: String) {
        if (_uiState.value.hasInstallmentPayments) return
        setAmount(value)
        _uiState.update { it.copy(amountIsEstimate = false) }
        refreshAdvice()
    }

    private fun setAmount(value: String) {
        // Permitir vacío o números válidos
        if (value.isEmpty()) {
            _uiState.update { it.copy(amount = value, installmentMonthlyAmount = 0.0) }
            return
        }
        
        if (!MoneyMath.isValidInput(value)) return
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
        categoryChosen = true
        _uiState.update { it.copy(category = value) }
        refreshAdvice()
    }

    fun setRememberMerchant(remember: Boolean) = _uiState.update { it.copy(rememberMerchant = remember) }

    /** Un espacio o una coma cierran la etiqueta. */
    fun updateTagDraft(text: String) {
        if (text.endsWith(' ') || text.endsWith(',')) addTag(text) else _uiState.update { it.copy(tagDraft = text) }
    }

    fun addTag(raw: String) = _uiState.update { it.copy(tags = withTag(it.tags, raw), tagDraft = "") }

    private fun withTag(tags: List<String>, raw: String): List<String> = Tags.parse(Tags.join(tags + raw.split(' ', ',')))

    fun removeTag(tag: String) = _uiState.update { it.copy(tags = it.tags - tag) }

    fun updateSplit(value: String) = _uiState.update { it.copy(split = value) }

    /** Primero quienes traen una adicional de la tarjeta elegida. */
    private fun refreshPeople() = _uiState.update { it.copy(knownPeople = SharedPurchases.knownPeople(history, allCards, it.selectedCardId ?: cardId)) }

    /** Nulo quita la divisa. */
    fun updateForeignCurrency(code: String?) {
        _uiState.update { it.copy(foreignCurrency = code, foreignAmount = if (code == null) "" else it.foreignAmount) }
        estimatePesos()
    }

    fun updateForeignAmount(value: String) {
        if (value.isNotEmpty() && !MoneyMath.isValidInput(value)) return
        _uiState.update { it.copy(foreignAmount = value) }
        estimatePesos()
    }

    /** Propone los pesos con el último tipo de cambio usado, sin tocar un importe escrito a mano. */
    private fun estimatePesos() {
        val state = _uiState.value
        if (state.isEditMode || state.hasInstallmentPayments || (state.amount.isNotBlank() && !state.amountIsEstimate)) return
        val foreign = state.foreignAmount.toDoubleOrNull()?.takeIf { it > 0 }
        val rate = state.foreignCurrency?.let { ForeignCurrency.lastRate(history, it) }
        if (foreign == null || rate == null) {
            if (state.amountIsEstimate) { setAmount(""); _uiState.update { it.copy(amountIsEstimate = false) }; refreshAdvice() }
            return
        }
        setAmount(MoneyMath.formatInput(foreign * rate))
        _uiState.update { it.copy(amountIsEstimate = true) }
        refreshAdvice()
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
        refreshAdvice()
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
            state.copy(
                transactionDate = value,
                selectedPeriod = periodFor(value, state.availablePeriods, state.cutoffDay, state.paymentDueDay),
            )
        }
    }

    fun saveTransaction() {
        val state = _uiState.value
        if (state.isLoading || state.isSaved) return
        val foreignAmount = state.foreignAmount.toDoubleOrNull()?.takeIf { it > 0 && state.foreignCurrency != null }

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
        val counts = state.transactionDate <= System.currentTimeMillis()
        // Corregir una nota o bajar el importe no gasta crédito: solo se revisa si la compra pesa más que antes.
        val spendsMore = state.savedAmount == null || MoneyMath.toMinor(amount) > MoneyMath.toMinor(state.savedAmount) ||
            (counts && MoneyMath.toMinor(amount) > MoneyMath.toMinor(state.originalAmount ?: 0.0))
        // Una compra detectada ya ocurrió: si no cabe en el límite, lo que falta son pagos por registrar.
        if (!state.isDetected && spendsMore && state.creditLimit > 0 && newSignedBalanceMinor > MoneyMath.toMinor(state.creditLimit)) {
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

        // Se bloquea antes de lanzar la corrutina: un doble toque no debe crear dos compras.
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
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
                    tags = Tags.join(withTag(state.tags, state.tagDraft)),
                    split = state.split,
                    originalAmount = foreignAmount,
                    originalCurrency = state.foreignCurrency.takeIf { foreignAmount != null },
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
                    // La compra y su aviso se guardan juntos: si algo falla no queda una a medias ni repetida.
                    if (detectedId == null || planning == null) repository.insertTransaction(transaction)
                    else check(planning.saveReviewed(detectedId, transaction, remember = state.merchantChanged && state.rememberMerchant)) { "esta compra ya se había guardado" }
                }
                
                _uiState.update { it.copy(isLoading = false, isSaved = true) }
            } catch (cancelled: CancellationException) {
                throw cancelled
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
                foreignAmount = if (isMexicanPesos) "" else MoneyMath.formatInput(amount),
                foreignCurrency = currencyCode.uppercase().takeUnless { isMexicanPesos },
            )
        }
        estimatePesos()
        
        viewModelScope.launch {
            val cards = repository.getAllCards().firstOrNull().orEmpty()
            com.example.solanceapp.utils.DetectedCardMatcher.match(cards, cardLastDigits, bankName)?.let { card ->
                selectCard(card)
                // Se compró con una adicional: es de quien la trae.
                com.example.solanceapp.utils.DetectedCardMatcher.holder(card, cardLastDigits)?.let { updateSplit(Split.only(it)) }
            }
        }
    }

    private fun refreshPeriods(
        cutoffDay: Int,
        paymentDueDay: Int,
    ) {
        val periods = BillingPeriodUtils
            .getAvailablePeriods(cutoffDay, paymentDueDay)
            .sortedByDescending { it.endDate }

        _uiState.update { state ->
            state.copy(
                cutoffDay = cutoffDay,
                paymentDueDay = paymentDueDay,
                availablePeriods = periods,
                // La fecha es la que tenga el formulario en este momento: la tarjeta y la compra se cargan a la vez.
                selectedPeriod = periodFor(state.transactionDate, periods, cutoffDay, paymentDueDay),
            )
        }
    }

    /** El periodo real de la fecha, aunque sea anterior a los que se ofrecen en la lista. */
    private fun periodFor(
        date: Long,
        periods: List<BillingPeriod>,
        cutoffDay: Int,
        paymentDueDay: Int,
    ): BillingPeriod = periods.firstOrNull { date in it.startDate..it.endDate }
        ?: BillingPeriodUtils.getPeriodForTransaction(date, cutoffDay, paymentDueDay)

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
            }.catch { error ->
                // Por ejemplo, si la tarjeta se borró mientras se calculaba.
                _uiState.update { it.copy(error = error.message ?: "No se pudo calcular el saldo") }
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

    /** Negativo si ya se rebasó el límite: así se sabe por cuánto. */
    private fun availableForReplacement(state: AddTransactionUiState): Double {
        if (state.creditLimit <= 0.0) return 0.0
        val signedBalanceMinor = MoneyMath.toMinor(state.outstandingBalance) -
            MoneyMath.toMinor(state.creditBalance)
        val balanceWithoutCurrentMinor = signedBalanceMinor -
            MoneyMath.toMinor(state.originalAmount ?: 0.0)
        return MoneyMath.fromMinor(MoneyMath.toMinor(state.creditLimit) - balanceWithoutCurrentMinor)
    }
}

private const val DEFAULT_INSTALLMENT_MONTHS = 3

private fun formatCurrency(value: Double): String {
    return FormatUtils.formatCurrency(value)
}
