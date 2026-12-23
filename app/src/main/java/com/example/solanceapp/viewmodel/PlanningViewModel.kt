package com.example.solanceapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.di.ComputationDispatcher
import com.example.solanceapp.utils.BudgetCalculator
import com.example.solanceapp.utils.BudgetStatus
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.PurchaseMatcher
import com.example.solanceapp.utils.RecurringPlanner
import dagger.hilt.android.lifecycle.HiltViewModel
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
) {
    /** Cargos recurrentes activos de los próximos días. */
    fun upcoming(days: Long): List<RecurringItem> =
        recurring.filter { it.expense.active && it.expense.nextDate <= today.plusDays(days).toEpochDay() }
}

data class UndoAction(val purchaseId: Long, val message: String)

/** Por revisar, suscripciones y presupuestos: lo que comparten el inicio y sus pantallas. */
@HiltViewModel
class PlanningViewModel @Inject constructor(
    private val planning: PlanningRepository,
    private val finance: FinanceRepository,
    private val preferences: UserPreferencesRepository,
    @ComputationDispatcher private val computation: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PlanningUiState())
    val uiState: StateFlow<PlanningUiState> = _uiState.asStateFlow()
    private val today = MutableStateFlow(LocalDate.now())
    private val accepted = mutableSetOf<Pair<Long, String>>()

    init {
        val finances = combine(finance.getAllCards(), finance.getAllTransactions(), ::Pair)
        val plans = combine(planning.pending, planning.recurring, planning.budgets, preferences.dismissedSuggestionsFlow, planning.savedDetections, ::Plans)
        viewModelScope.launch {
            combine(finances, plans, today) { (cards, transactions), plan, day ->
                val byId = cards.associateBy { it.id }
                val month = YearMonth.from(day)
                val spent = BudgetCalculator.statuses(
                    transactions.map { it.category }.distinct().map { com.example.solanceapp.data.model.CategoryBudget(it, 1.0) },
                    transactions, month,
                ).associate { it.category to it.spent }
                PlanningUiState(
                    pending = plan.pending.map {
                        PendingPurchase(it, it.cardId?.let(byId::get), PurchaseMatcher.alreadyRegistered(it, transactions, plan.saved))
                    },
                    recurring = plan.recurring.map { RecurringItem(it, byId[it.cardId]) },
                    suggestions = RecurringPlanner.suggest(transactions, plan.recurring, plan.dismissed, day)
                        .map { RecurringItem(it, byId[it.cardId]) },
                    monthlyCost = MoneyMath.sumMajor(plan.recurring.filter { it.active }.map { it.monthlyCost }),
                    budgets = BudgetCalculator.statuses(plan.budgets, transactions, month),
                    spentByCategory = spent.filterValues { it > 0 },
                    today = day, isLoading = false,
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
        val budgets: List<com.example.solanceapp.data.model.CategoryBudget>, val dismissed: Set<String>,
        val saved: List<DetectedPurchase>,
    )

    fun onResume() { today.value = LocalDate.now() }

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
