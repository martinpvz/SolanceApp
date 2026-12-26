package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.di.ComputationDispatcher
import com.example.solanceapp.utils.PersonSummaries
import com.example.solanceapp.utils.PersonSummary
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
import java.time.LocalDate
import javax.inject.Inject

data class PersonUiState(val summary: PersonSummary, val isLoading: Boolean = true, val error: String? = null)

/** Lo que te debe una persona, junto de todas tus tarjetas. */
@HiltViewModel
class PersonViewModel @Inject constructor(
    finance: FinanceRepository,
    savedStateHandle: SavedStateHandle,
    @ComputationDispatcher computation: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {
    private val name = savedStateHandle.get<String>("name").orEmpty()
    private val _uiState = MutableStateFlow(PersonUiState(PersonSummary(name, emptyList())))
    val uiState: StateFlow<PersonUiState> = _uiState.asStateFlow()

    private val today = MutableStateFlow(LocalDate.now())

    /** Lo que ya le toca depende de la fecha: al volver otro día se recalcula. */
    fun onResume() { today.value = LocalDate.now() }

    init {
        viewModelScope.launch {
            combine(finance.getAllCards(), finance.getAllTransactions(), finance.getAllPayments(), today) { cards, purchases, payments, _ ->
                PersonUiState(PersonSummaries.of(name, cards, purchases, payments), isLoading = false)
            }
                .conflate()
                .flowOn(computation)
                .catch { error -> _uiState.update { it.copy(isLoading = false, error = error.message ?: "Error desconocido") } }
                .collect { state -> _uiState.value = state }
        }
    }
}
