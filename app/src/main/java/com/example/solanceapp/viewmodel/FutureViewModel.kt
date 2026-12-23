package com.example.solanceapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.di.ComputationDispatcher
import com.example.solanceapp.utils.FutureCommitments
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.Projection
import dagger.hilt.android.lifecycle.HiltViewModel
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
import java.time.YearMonth
import javax.inject.Inject

data class SimulationInput(val amount: String = "", val months: Int = 12, val cardId: Long? = null)

/** Cómo quedarían los pagos con una compra a meses hecha hoy. */
data class Simulation(
    val card: CreditCard, val monthly: Double, val firstMonth: YearMonth, val lastMonth: YearMonth,
    /** Pago de [firstMonth] sin la compra y con ella. */
    val before: Double, val after: Double,
    val projection: Projection, val exceedsCredit: Boolean,
)

data class FutureUiState(
    val cards: List<CreditCard> = emptyList(),
    val projection: Projection = Projection(),
    val input: SimulationInput = SimulationInput(),
    val simulation: Simulation? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
)

/** Lo que ya está comprometido para los próximos meses y qué pasaría con una compra más. */
@HiltViewModel
class FutureViewModel @Inject constructor(
    private val finance: FinanceRepository,
    private val planning: PlanningRepository,
    @ComputationDispatcher private val computation: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {
    private val _uiState = MutableStateFlow(FutureUiState())
    val uiState: StateFlow<FutureUiState> = _uiState.asStateFlow()
    private val input = MutableStateFlow(SimulationInput())

    private class Data(val cards: List<CreditCard>, val purchases: List<Transaction>, val payments: List<Payment>, val recurring: List<RecurringExpense>) {
        val projection = FutureCommitments.project(cards, purchases, payments, recurring, MONTHS)
    }

    init {
        val data = combine(finance.getAllCards(), finance.getAllTransactions(), finance.getAllPayments(), planning.recurring, ::Data)
        viewModelScope.launch {
            combine(data, input) { loaded, typed ->
                val chosen = typed.copy(cardId = typed.cardId?.takeIf { id -> loaded.cards.any { it.id == id } } ?: loaded.cards.firstOrNull()?.id)
                FutureUiState(loaded.cards, loaded.projection, chosen, simulate(loaded, chosen), isLoading = false)
            }
                .conflate()
                .flowOn(computation)
                .catch { error -> _uiState.update { it.copy(isLoading = false, error = error.message ?: "Error desconocido") } }
                // El texto manda el campo: así no se pierde una tecla mientras se calcula lo anterior.
                .collect { state -> _uiState.update { state.copy(input = state.input.copy(amount = it.input.amount)) } }
        }
    }

    fun updateAmount(value: String) {
        if (!MoneyMath.isValidInput(value)) return
        _uiState.update { it.copy(input = it.input.copy(amount = value)) }
        input.update { it.copy(amount = value) }
    }

    fun updateMonths(months: Int) = input.update { it.copy(months = months) }

    fun selectCard(card: CreditCard) = input.update { it.copy(cardId = card.id) }

    private fun simulate(data: Data, input: SimulationInput): Simulation? {
        val card = data.cards.firstOrNull { it.id == input.cardId } ?: return null
        val amount = input.amount.toDoubleOrNull()?.takeIf(MoneyMath::isValidPositiveMajor)
            // Menos de un centavo por mes no se puede diferir.
            ?.takeIf { MoneyMath.toMinor(it) >= input.months } ?: return null
        val purchase = Transaction(
            id = SIMULATED, cardId = card.id, description = "Simulación", amount = amount, date = System.currentTimeMillis(),
            isInstallment = true, installmentMonths = input.months, installmentMonthlyAmount = MoneyMath.installmentAmount(amount, input.months, 1),
        )
        val projection = FutureCommitments.project(data.cards, data.purchases + purchase, data.payments, data.recurring, MONTHS)
        val first = FutureCommitments.installmentMonth(purchase, card, 1)
        fun Projection.total(month: YearMonth) = months.firstOrNull { it.month == month }?.total ?: 0.0
        val available = com.example.solanceapp.utils.FinanceCalculator.calculate(
            card, data.purchases.filter { it.cardId == card.id }, data.payments.filter { it.cardId == card.id },
        ).availableCredit
        return Simulation(card, purchase.installmentMonthlyAmount, first, FutureCommitments.installmentMonth(purchase, card, input.months),
            data.projection.total(first), projection.total(first), projection, exceedsCredit = card.creditLimit > 0 && amount > available)
    }

    private companion object {
        const val MONTHS = 24
        const val SIMULATED = -1L
    }
}
