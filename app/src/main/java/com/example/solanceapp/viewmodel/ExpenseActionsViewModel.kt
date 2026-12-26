package com.example.solanceapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.SettledExpense
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [forOthers]: hay quien todavía no pone su parte, y la estarías pagando tú. */
data class SettleRequest(val transaction: Transaction, val remaining: Double, val forOthers: Boolean = false)

data class ExpenseActionsUiState(
    val toDelete: Transaction? = null,
    /** Liquidar una compra a meses puede ser mucho dinero, y en una repartida pagas también lo de otros: se confirma antes. */
    val toSettle: SettleRequest? = null,
    val undo: SettledExpense? = null,
    val error: String? = null,
    val showHint: Boolean = false,
)

/** Pagar completa o eliminar una compra desde cualquier lista, sin abrirla. */
@HiltViewModel
class ExpenseActionsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ExpenseActionsUiState())
    val uiState: StateFlow<ExpenseActionsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { preferences.swipeLearnedFlow.collect { learned -> _uiState.update { it.copy(showHint = !learned) } } }
    }

    fun pay(transaction: Transaction, remaining: Double) {
        learned()
        if (!transaction.isInstallment && !transaction.isShared) return settle(transaction)
        act("pagar la compra") {
            val forOthers = transaction.isShared && repository.isOwedByOthers(transaction.id)
            if (forOthers || transaction.isInstallment) _uiState.update { it.copy(toSettle = SettleRequest(transaction, remaining, forOthers)) }
            else settle(transaction)
        }
    }

    fun confirmSettle() {
        val request = _uiState.value.toSettle ?: return
        _uiState.update { it.copy(toSettle = null) }
        settle(request.transaction)
    }

    private fun settle(transaction: Transaction) = act("pagar la compra") {
        // Nulo si ya no debía nada, por ejemplo tras deslizar dos veces.
        repository.settleTransaction(transaction.id)?.let { settled -> _uiState.update { it.copy(undo = settled) } }
    }

    fun undo() {
        val settled = _uiState.value.undo ?: return
        _uiState.update { it.copy(undo = null) }
        act("deshacer el pago") { repository.undoSettle(settled) }
    }

    /** Solo olvida el aviso que terminó su tiempo, no uno más nuevo. */
    fun clearUndo(settled: SettledExpense) = _uiState.update { if (it.undo === settled) it.copy(undo = null) else it }

    fun delete(transaction: Transaction) {
        learned()
        _uiState.update { it.copy(toDelete = transaction) }
    }

    fun confirmDelete() {
        val transaction = _uiState.value.toDelete ?: return
        _uiState.update { it.copy(toDelete = null, undo = it.undo?.takeIf { undo -> undo.transaction.id != transaction.id }) }
        act("eliminar la compra") { repository.deleteTransaction(transaction) }
    }

    fun cancel() = _uiState.update { it.copy(toDelete = null, toSettle = null) }

    fun clearError() = _uiState.update { it.copy(error = null) }

    private fun learned() {
        if (_uiState.value.showHint) viewModelScope.launch { preferences.setSwipeLearned() }
    }

    private fun act(what: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(error = "No se pudo $what: ${error.message ?: "error desconocido"}") }
            }
        }
    }
}
