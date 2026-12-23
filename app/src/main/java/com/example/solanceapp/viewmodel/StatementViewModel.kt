package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.StatementCheck
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.di.ComputationDispatcher
import com.example.solanceapp.utils.BillingPeriod
import com.example.solanceapp.utils.BillingPeriodUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.StatementReview
import com.example.solanceapp.utils.StatementReviewer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class StatementUiState(
    val card: CreditCard? = null,
    /** Cortes que ya cerraron, del más reciente al más antiguo. */
    val periods: List<BillingPeriod> = emptyList(),
    val review: StatementReview? = null,
    val bankTotal: String = "",
    val checked: Set<String> = emptySet(),
    val finished: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
) {
    val difference: Double? get() = bankTotal.toDoubleOrNull()?.let { review?.difference(it) }
}

/** Compara un corte cerrado con el estado de cuenta del banco. Lo avanzado se guarda solo. */
@HiltViewModel
class StatementViewModel @Inject constructor(
    private val finance: FinanceRepository,
    private val planning: PlanningRepository,
    savedStateHandle: SavedStateHandle,
    @ComputationDispatcher private val computation: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {
    private val cardId = savedStateHandle.get<Long>("cardId") ?: 0L
    private val _uiState = MutableStateFlow(StatementUiState())
    val uiState: StateFlow<StatementUiState> = _uiState.asStateFlow()
    private val chosen = MutableStateFlow<Long?>(null)
    private val saving = Mutex()
    /** Corte cuyo avance ya está en pantalla: desde ahí manda lo que se escribe, no lo guardado. */
    private var shown: Long? = null

    private class Loaded(val card: CreditCard, val periods: List<BillingPeriod>, val review: StatementReview?, val check: StatementCheck?)

    init {
        viewModelScope.launch {
            combine(finance.getCardById(cardId), finance.getTransactionsByCard(cardId), finance.getPaymentsByCard(cardId),
                planning.statementChecks(cardId), chosen, ::load)
                .conflate().flowOn(computation)
                .catch { error -> _uiState.update { it.copy(isLoading = false, error = error.message ?: "No se pudo cargar el corte") } }
                .collect { loaded ->
                    if (loaded == null) { _uiState.update { it.copy(card = null, isLoading = false) }; return@collect }
                    val cutoff = loaded.review?.period?.endDate
                    val keep = cutoff != null && cutoff == shown
                    shown = cutoff
                    _uiState.update {
                        it.copy(
                            card = loaded.card, periods = loaded.periods, review = loaded.review, isLoading = false,
                            bankTotal = if (keep) it.bankTotal else loaded.check?.bankTotal?.let(MoneyMath::formatEditable).orEmpty(),
                            // Un movimiento borrado deja de contar como revisado.
                            checked = (if (keep) it.checked else loaded.check?.checkedKeys.orEmpty()).intersect(loaded.review?.lines?.map { line -> line.key }.orEmpty().toSet()),
                            finished = if (keep) it.finished else loaded.check?.finishedAt != null,
                        )
                    }
                }
        }
    }

    private fun load(card: CreditCard?, purchases: List<Transaction>, payments: List<Payment>, checks: List<StatementCheck>, selected: Long?): Loaded? {
        if (card == null) return null
        val now = System.currentTimeMillis()
        val periods = BillingPeriodUtils.getAvailablePeriods(card.cutoffDay, card.paymentDueDay).filter { it.endDate < now }.sortedByDescending { it.endDate }
        val period = periods.firstOrNull { it.endDate == selected } ?: periods.firstOrNull() ?: return Loaded(card, periods, null, null)
        return Loaded(card, periods, StatementReviewer.build(card, purchases, payments, period), checks.firstOrNull { it.cutoffDate == period.day() })
    }

    fun selectPeriod(period: BillingPeriod) { chosen.value = period.endDate }

    fun updateBankTotal(value: String) {
        if (!MoneyMath.isValidInput(value)) return
        _uiState.update { it.copy(bankTotal = value, finished = false) }
        save()
    }

    fun toggle(key: String) {
        _uiState.update { it.copy(checked = if (key in it.checked) it.checked - key else it.checked + key, finished = false) }
        save()
    }

    fun checkAll() {
        _uiState.update { it.copy(checked = it.review?.lines?.map { line -> line.key }.orEmpty().toSet()) }
        save()
    }

    fun setFinished(value: Boolean) {
        _uiState.update { it.copy(finished = value) }
        save()
    }

    private fun save() {
        val period = _uiState.value.review?.period ?: return
        viewModelScope.launch {
            try {
                // En orden: la última tecla es la que queda guardada.
                saving.withLock {
                    val state = _uiState.value.takeIf { it.review?.period?.endDate == period.endDate } ?: return@withLock
                    planning.saveStatementCheck(StatementCheck(cardId, period.day(), state.bankTotal.toDoubleOrNull(), state.checked.joinToString(" "),
                        if (state.finished) System.currentTimeMillis() else null))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(error = "No se guardó tu avance: ${error.message ?: "error desconocido"}") }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(error = null) }

    private fun BillingPeriod.day() = Instant.ofEpochMilli(endDate).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
}
