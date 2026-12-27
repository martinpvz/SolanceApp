package com.example.solanceapp.viewmodel

import kotlinx.coroutines.flow.map
import com.example.solanceapp.utils.NotificationAccess
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.rates.DollarRates
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.di.ComputationDispatcher
import com.example.solanceapp.utils.AdvisorData
import com.example.solanceapp.utils.BudgetCalculator
import com.example.solanceapp.utils.BudgetStatus
import com.example.solanceapp.utils.CardAdvice
import com.example.solanceapp.utils.DuplicateCharges
import com.example.solanceapp.utils.FeeWaiver
import com.example.solanceapp.utils.FutureCommitments
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.PriceRise
import com.example.solanceapp.utils.PriceWatch
import com.example.solanceapp.utils.Projection
import com.example.solanceapp.utils.PurchaseMatcher
import com.example.solanceapp.utils.RecurringPlanner
import com.example.solanceapp.utils.WaiverProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class PendingPurchase(val purchase: DetectedPurchase, val card: CreditCard?, val duplicateOf: Transaction?) {
    val canSave: Boolean get() = purchase.isReadyToSave && card != null
}

data class RecurringItem(val expense: RecurringExpense, val card: CreditCard?)

data class PlanningUiState(
    val pending: List<PendingPurchase> = emptyList(),
    val recurring: List<RecurringItem> = emptyList(),
    /** Compras que se repiten cada mes y aún no están dadas de alta. */
    val suggestions: List<RecurringItem> = emptyList(),
    val monthlyCost: Double = 0.0,
    val budgets: List<BudgetStatus> = emptyList(),
    /** Gasto de este mes por categoría, para proponer topes. */
    val spentByCategory: Map<String, Double> = emptyMap(),
    val today: LocalDate = LocalDate.now(),
    val isLoading: Boolean = true,
    /** Última compra guardada o descartada desde la lista, mientras se puede deshacer. */
    val undo: UndoAction? = null,
    val error: String? = null,
    val alerts: List<HomeAlert> = emptyList(),
    /** Tarjetas para una compra de hoy, de la que más conviene a la que menos. Vacía con una sola tarjeta. */
    val advice: List<CardAdvice> = emptyList(),
    /** Lo ya comprometido para los próximos meses. */
    val projection: Projection = Projection(),
    val cards: List<CreditCard> = emptyList(),
) {
    /** Cargos recurrentes activos de los próximos días. */
    fun upcoming(days: Long): List<RecurringItem> =
        recurring.filter { it.expense.active && it.expense.nextDate <= today.plusDays(days).toEpochDay() }
}

/** Algo que vale la pena mirar. [key] lo identifica para no repetirlo si se descarta. */
sealed interface HomeAlert {
    val key: String

    data class Price(val rise: PriceRise, val card: CreditCard?) : HomeAlert { override val key get() = rise.key }
    data class Duplicate(val purchase: Transaction, val first: Transaction, val card: CreditCard) : HomeAlert { override val key get() = "duplicate|${purchase.id}" }
    data class Fee(val card: CreditCard, val progress: WaiverProgress) : HomeAlert { override val key get() = feeKey(card, progress) }
    /** [days] es nulo si nunca se ha respaldado. */
    data class Backup(val days: Int?, override val key: String) : HomeAlert

    /** La persona pidió leer avisos y Android ya no lo permite. Descartarlo apaga la opción. */
    data object Detection : HomeAlert { override val key = "detection" }

    companion object {
        const val BACKUP_DAYS = 30
        private const val DUPLICATE_DAYS = 14L
        private const val FIRST_BACKUP_PURCHASES = 10

        fun feeKey(card: CreditCard, progress: WaiverProgress) = "fee|${card.id}|${progress.deadline}"

        fun find(
            cards: List<CreditCard>, transactions: List<Transaction>, payments: List<Payment>, recurring: List<RecurringExpense>,
            pending: List<DetectedPurchase>, dismissed: Set<String>, lastBackup: Long, today: LocalDate, zone: ZoneId = ZoneId.systemDefault(),
            confirmed: Set<Long> = emptySet(),
        ): List<HomeAlert> {
            val byId = cards.associateBy { it.id }
            val purchases = transactions.associateBy { it.id }
            val recent = today.minusDays(DUPLICATE_DAYS).atStartOfDay(zone).toInstant().toEpochMilli()
            val duplicates = DuplicateCharges.find(transactions, payments).mapNotNull { (id, first) ->
                val purchase = purchases[id]?.takeIf { it.date >= recent } ?: return@mapNotNull null
                byId[purchase.cardId]?.let { Duplicate(purchase, first, it) }
            }.sortedByDescending { it.purchase.date }
            val prices = PriceWatch.find(recurring, transactions, pending, dismissed, zone, confirmed).map { Price(it, byId[it.expense.cardId]) }
            val fees = cards.mapNotNull { card -> FeeWaiver.progress(card, transactions, payments, today, zone)?.takeIf { FeeWaiver.shouldWarn(it, today) }?.let { Fee(card, it) } }
            val days = lastBackup.takeIf { it > 0 }?.let { ChronoUnit.DAYS.between(Instant.ofEpochMilli(it).atZone(zone).toLocalDate(), today).toInt() }
            val backup = Backup(days, "backup|${YearMonth.from(today)}")
                .takeIf { if (days == null) transactions.size >= FIRST_BACKUP_PURCHASES else days >= BACKUP_DAYS }
            return (duplicates + prices + fees + listOfNotNull(backup)).filter { it.key !in dismissed }
        }
    }
}

data class UndoAction(val purchaseId: Long, val message: String)

/** Por revisar, suscripciones y presupuestos: lo que comparten el inicio y sus pantallas. */
@HiltViewModel
class PlanningViewModel @Inject constructor(
    private val planning: PlanningRepository,
    private val finance: FinanceRepository,
    private val preferences: UserPreferencesRepository,
    @ComputationDispatcher private val computation: CoroutineDispatcher = Dispatchers.Main,
    private val access: NotificationAccess? = null,
    private val rates: DollarRates = DollarRates(),
) : ViewModel() {
    private val _uiState = MutableStateFlow(PlanningUiState())
    val uiState: StateFlow<PlanningUiState> = _uiState.asStateFlow()
    private val today = MutableStateFlow(LocalDate.now())
    private val canRead = MutableStateFlow(access?.granted() ?: true)
    /** Para escribirlo en las tarjetas. */
    val holderName = finance.getUserProfile().map { "${it?.nombre.orEmpty()} ${it?.apellidos.orEmpty()}".trim() }
    private val accepted = mutableSetOf<Pair<Long, String>>()

    init {
        val finances = combine(finance.getAllCards(), finance.getAllTransactions(), finance.getAllPayments(), ::Triple)
        val seen = combine(preferences.dismissedSuggestionsFlow, preferences.dismissedAlertsFlow, preferences.lastBackupFlow, ::Triple)
        val plans = combine(planning.pending, planning.recurring, planning.budgets, seen, planning.savedDetections, ::Plans)
        viewModelScope.launch {
            val detectionLost = if (access == null) flowOf(false)
                else combine(preferences.bankNotificationsEnabled, canRead) { wanted, allowed -> wanted && !allowed }.distinctUntilChanged()
            combine(finances, plans, today, detectionLost, rates.table) { (cards, transactions, payments), plan, day, lost, dollar ->
                val byId = cards.associateBy { it.id }
                val month = YearMonth.from(day)
                val spent = BudgetCalculator.statuses(
                    transactions.map { it.category }.distinct().map { com.example.solanceapp.data.model.CategoryBudget(it, 1.0) },
                    transactions, month, payments = payments,
                ).associate { it.category to it.spent }
                PlanningUiState(
                    pending = plan.pending.map {
                        PendingPurchase(it, it.cardId?.let(byId::get), PurchaseMatcher.alreadyRegistered(it, transactions, plan.saved))
                    },
                    recurring = plan.recurring.map { RecurringItem(it, byId[it.cardId]) },
                    suggestions = RecurringPlanner.suggest(transactions, plan.recurring, plan.seen.first, day)
                        .map { RecurringItem(it, byId[it.cardId]) },
                    monthlyCost = MoneyMath.sumMajor(plan.recurring.filter { it.active }.map { it.monthlyCost }),
                    budgets = BudgetCalculator.statuses(plan.budgets, transactions, month, payments = payments),
                    alerts = listOfNotNull(HomeAlert.Detection.takeIf { lost }) + HomeAlert.find(cards, transactions, payments, plan.recurring, plan.pending, plan.seen.second, plan.seen.third, day,
                        confirmed = plan.saved.mapNotNullTo(HashSet()) { it.transactionId }),
                    advice = if (cards.size > 1) AdvisorData.of(cards, transactions, payments, dollar.latest).rank().filter { it.fits } else emptyList(),
                    projection = FutureCommitments.project(cards, transactions, payments, plan.recurring),
                    spentByCategory = spent.filterValues { it > 0 },
                    today = day, isLoading = false, cards = cards,
                )
            }
                .conflate()
                .flowOn(computation)
                .catch { error -> _uiState.update { it.copy(isLoading = false, error = error.message ?: "Error desconocido") } }
                .collect { state ->
                    // Ya salió de la lista: si se borra la suscripción y vuelve a proponerse, se puede aceptar otra vez.
                    accepted.retainAll(state.suggestions.map(::acceptKey).toSet())
                    _uiState.update { state.copy(undo = it.undo, error = it.error) }
                }
        }
    }

    private class Plans(
        val pending: List<DetectedPurchase>, val recurring: List<RecurringExpense>,
        val budgets: List<com.example.solanceapp.data.model.CategoryBudget>, val seen: Triple<Set<String>, Set<String>, Long>,
        val saved: List<DetectedPurchase>,
    )

    fun onResume() {
        today.value = LocalDate.now()
        if (access != null) canRead.value = access.granted()
    }

    fun save(item: PendingPurchase) = act {
        if (planning.savePending(item.purchase.id) != null) {
            _uiState.update { it.copy(undo = UndoAction(item.purchase.id, "${item.purchase.merchant} guardada")) }
        }
    }

    fun dismiss(item: PendingPurchase) = act {
        planning.dismiss(item.purchase.id)
        _uiState.update { it.copy(undo = UndoAction(item.purchase.id, "${item.purchase.merchant} descartada")) }
    }

    fun undo() = act {
        val action = _uiState.value.undo ?: return@act
        _uiState.update { it.copy(undo = null) }
        planning.undo(action.purchaseId)
    }

    fun clearUndo(action: UndoAction) = _uiState.update { if (it.undo == action) it.copy(undo = null) else it }

    fun acceptSuggestion(item: RecurringItem) {
        // La sugerencia tarda un instante en irse de la lista: un segundo toque no debe crear otra igual.
        val key = acceptKey(item)
        if (!accepted.add(key)) return
        act {
            try {
                planning.saveRecurring(item.expense)
            } catch (error: Exception) {
                accepted -= key
                throw error
            }
        }
    }

    private fun acceptKey(item: RecurringItem) = item.expense.cardId to "${item.expense.description}|${item.expense.amount}"

    fun dismissSuggestion(item: RecurringItem) = act {
        preferences.dismissSuggestion(RecurringPlanner.dismissalKey(item.expense))
    }

    /** Hace lo que propone el aviso; los demás se atienden en su pantalla. */
    fun acceptPrice(alert: HomeAlert.Price) = act { planning.acceptPrice(alert.rise) }

    fun dismissAlert(alert: HomeAlert) = act {
        // "Está bien" se guarda en la compra: así también se quita la marca en Movimientos y viaja en el respaldo.
        when (alert) {
            is HomeAlert.Duplicate -> finance.updateTransaction(alert.purchase.copy(duplicateReviewed = true))
            HomeAlert.Detection -> preferences.setBankNotificationsEnabled(false)
            else -> preferences.dismissAlert(alert.key)
        }
    }

    fun saveBudget(category: String, limit: Double) = act { planning.saveBudget(category, limit) }

    fun deleteBudget(category: String) = act { planning.deleteBudget(category) }

    fun clearError() = _uiState.update { it.copy(error = null) }

    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(error = error.message ?: "No se pudo completar") }
            }
        }
    }
}
