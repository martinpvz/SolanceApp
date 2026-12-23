package com.example.solanceapp.viewmodel

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.RecurringFrequency
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.utils.MerchantCatalog
import com.example.solanceapp.utils.MoneyMath
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class SubscriptionUiState(
    val name: String = "",
    val amount: String = "",
    val category: String = "Suscripciones",
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val nextDate: Long = System.currentTimeMillis(),
    val cards: List<CreditCard> = emptyList(),
    val cardId: Long? = null,
    val autoRegister: Boolean = true,
    val active: Boolean = true,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
    val error: String? = null,
)

/** Alta y edición de un gasto recurrente. */
@HiltViewModel
class SubscriptionViewModel @Inject constructor(
    private val planning: PlanningRepository,
    private val finance: FinanceRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val id: Long = savedStateHandle.get<Long>("id") ?: 0L
    val isEdit: Boolean = id > 0L
    private var original: RecurringExpense? = null
    private var categoryChosen = isEdit
    private val zone: ZoneId get() = ZoneId.systemDefault()

    private val _uiState = MutableStateFlow(SubscriptionUiState())
    val uiState: StateFlow<SubscriptionUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val cards = finance.getAllCards().first()
            val expense = if (isEdit) planning.recurringById(id) else null
            original = expense
            _uiState.update { state ->
                if (expense == null) {
                    state.copy(cards = cards, cardId = cards.singleOrNull()?.id, error = if (isEdit) "Esta suscripción ya no existe" else null)
                } else {
                    state.copy(
                        cards = cards, cardId = expense.cardId, name = expense.description, amount = MoneyMath.formatEditable(expense.amount),
                        category = expense.category, frequency = expense.frequency, autoRegister = expense.autoRegister, active = expense.active,
                        nextDate = LocalDate.ofEpochDay(expense.nextDate).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
                    )
                }
            }
        }
    }

    fun updateName(value: String) = _uiState.update {
        it.copy(name = value, category = if (categoryChosen) it.category else MerchantCatalog.suggestCategory(value) ?: "Suscripciones")
    }

    fun updateAmount(value: String) {
        if (MoneyMath.isValidInput(value)) _uiState.update { it.copy(amount = value) }
    }

    fun updateCategory(value: String) {
        categoryChosen = true
        _uiState.update { it.copy(category = value) }
    }

    fun updateFrequency(value: RecurringFrequency) = _uiState.update { it.copy(frequency = value) }
    fun updateNextDate(value: Long) = _uiState.update { it.copy(nextDate = value) }
    fun selectCard(card: CreditCard) = _uiState.update { it.copy(cardId = card.id) }
    fun updateAutoRegister(value: Boolean) = _uiState.update { it.copy(autoRegister = value) }
    fun updateActive(value: Boolean) = _uiState.update { it.copy(active = value) }
    fun clearError() = _uiState.update { it.copy(error = null) }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isSaved) return
        val amount = state.amount.toDoubleOrNull()
        val date = Instant.ofEpochMilli(state.nextDate).atZone(zone).toLocalDate()
        val problem = when {
            isEdit && original == null -> "Esta suscripción ya no existe"
            amount == null || !MoneyMath.isValidPositiveMajor(amount) -> "Ingresa un monto válido"
            state.name.isBlank() -> "Escribe el nombre de la suscripción"
            state.cardId == null -> "Elige la tarjeta donde se cobra"
            state.active && date < LocalDate.now() -> "El próximo cobro no puede ser una fecha pasada"
            else -> null
        }
        if (problem != null) return _uiState.update { it.copy(error = problem) }
        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            try {
                val base = original ?: RecurringExpense(cardId = state.cardId!!, description = state.name, amount = amount!!, nextDate = date.toEpochDay())
                planning.saveRecurring(base.copy(
                    cardId = state.cardId!!, description = state.name, amount = amount!!, category = state.category, frequency = state.frequency,
                    nextDate = date.toEpochDay(), autoRegister = state.autoRegister, active = state.active,
                    // El día elegido solo cambia si se mueve la fecha: un cargo del 31 puede caer hoy en 28.
                    anchorDay = if (date.toEpochDay() == original?.nextDate) base.anchorDay else date.dayOfMonth,
                ))
                // Si se cobra hoy, la compra aparece desde ahora.
                try {
                    planning.processDue()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    // La suscripción ya quedó guardada: repetirla la duplicaría. El cargo se registra en la revisión diaria.
                    Log.e("SubscriptionViewModel", "No se registraron los cargos pendientes", error)
                }
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(isSaving = false, error = error.message ?: "No se pudo guardar") }
            }
        }
    }

    fun delete() {
        val expense = original ?: return
        if (_uiState.value.isSaving || _uiState.value.isDeleted) return
        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            try {
                planning.deleteRecurring(expense)
                _uiState.update { it.copy(isSaving = false, isDeleted = true) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(isSaving = false, error = error.message ?: "No se pudo eliminar") }
            }
        }
    }
}
