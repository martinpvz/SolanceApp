package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.notification.NotificationHelper
import com.example.solanceapp.utils.MoneyMath
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddEditCardUiState(
    val cardNickname: String = "",
    val cardType: CardType = CardType.VISA,
    val bankType: BankType = BankType.BBVA,
    val lastFourDigits: String = "",
    val creditLimit: String = "",
    val cutoffDay: String = "",
    val paymentDueDay: String = "",
    val customGradientId: String? = null,
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null,
    // Validación en tiempo real
    val cardNicknameError: String? = null,
    val lastFourDigitsError: String? = null,
    val creditLimitError: String? = null,
    val cutoffDayError: String? = null,
    val paymentDueDayError: String? = null
)

@HiltViewModel
class AddEditCardViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val notificationHelper: NotificationHelper,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val cardId: Long? = savedStateHandle.get<Long>("cardId")
    private val _uiState = MutableStateFlow(AddEditCardUiState())
    val uiState: StateFlow<AddEditCardUiState> = _uiState.asStateFlow()
    private var loadedCard: CreditCard? = null

    init {
        cardId?.let { loadCard(it) }
    }

    private fun loadCard(id: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val card = repository.getCardById(id).firstOrNull()
            if (card != null) {
                loadedCard = card
                _uiState.update {
                    it.copy(
                        cardNickname = card.cardNickname,
                        cardType = card.cardType,
                        bankType = card.bankType,
                        lastFourDigits = card.lastFourDigits,
                        creditLimit = MoneyMath.formatEditable(card.creditLimit),
                        cutoffDay = card.cutoffDay.toString(),
                        paymentDueDay = card.paymentDueDay.toString(),
                        customGradientId = card.customGradientId,
                        isLoading = false
                    )
                }
            } else {
                _uiState.update {
                    it.copy(isLoading = false, error = "La tarjeta ya no existe")
                }
            }
        }
    }

    fun updateCardNickname(value: String) {
        val error = when {
            value.isBlank() -> "El nombre es requerido"
            value.length > 30 -> "Máximo 30 caracteres"
            else -> null
        }
        _uiState.update { it.copy(cardNickname = value, cardNicknameError = error) }
    }

    fun updateCardType(value: CardType) {
        _uiState.update { it.copy(cardType = value) }
    }

    fun updateBankType(value: BankType) {
        _uiState.update { it.copy(bankType = value) }
    }

    fun updateLastFourDigits(value: String) {
        if (value.length <= 4 && value.all { it.isDigit() }) {
            val error = when {
                value.isEmpty() -> null
                value.length < 4 -> "Debe tener 4 dígitos"
                else -> null
            }
            _uiState.update { it.copy(lastFourDigits = value, lastFourDigitsError = error) }
        }
    }

    fun updateCreditLimit(value: String) {
        if (!MoneyMath.isValidInput(value)) return
        val parsed = value.toDoubleOrNull()
        val error = when {
            value.isEmpty() -> null
            parsed == null || !parsed.isFinite() -> "Ingresa un número válido"
            parsed <= 0 -> "Debe ser mayor a 0"
            else -> null
        }
        _uiState.update { it.copy(creditLimit = value, creditLimitError = error) }
    }

    fun updateCutoffDay(value: String) {
        val day = value.toIntOrNull()
        if (value.isEmpty() || (day != null && day in 1..31)) {
            val error = when {
                value.isEmpty() -> null
                day == null -> "Ingresa un número válido"
                day !in 1..31 -> "Debe estar entre 1 y 31"
                else -> null
            }
            _uiState.update { it.copy(cutoffDay = value, cutoffDayError = error) }
        }
    }

    fun updatePaymentDueDay(value: String) {
        val day = value.toIntOrNull()
        if (value.isEmpty() || (day != null && day in 1..31)) {
            val error = when {
                value.isEmpty() -> null
                day == null -> "Ingresa un número válido"
                day !in 1..31 -> "Debe estar entre 1 y 31"
                else -> null
            }
            _uiState.update { it.copy(paymentDueDay = value, paymentDueDayError = error) }
        }
    }

    fun updateCustomGradient(gradientId: String?) {
        _uiState.update { it.copy(customGradientId = gradientId) }
    }

    fun saveCard() {
        val state = _uiState.value
        if (state.isLoading || state.isSaved) return
        if (cardId != null && loadedCard == null) {
            _uiState.update { it.copy(error = "No se puede editar una tarjeta inexistente") }
            return
        }
        
        // Validation
        if (state.cardNickname.isBlank()) {
            _uiState.update { it.copy(error = "El nombre de la tarjeta es requerido") }
            return
        }
        if (state.cardNickname.trim().length > 30) {
            _uiState.update { it.copy(error = "El nombre puede tener hasta 30 caracteres") }
            return
        }
        
        if (state.lastFourDigits.length != 4) {
            _uiState.update { it.copy(error = "Ingresa los últimos 4 dígitos") }
            return
        }
        
        val creditLimit = state.creditLimit.toDoubleOrNull()
        if (creditLimit == null || !MoneyMath.isValidPositiveMajor(creditLimit)) {
            _uiState.update { it.copy(error = "Ingresa un límite de crédito válido") }
            return
        }
        
        val cutoffDay = state.cutoffDay.toIntOrNull()
        if (cutoffDay == null || cutoffDay !in 1..31) {
            _uiState.update { it.copy(error = "Ingresa un día de corte válido (1-31)") }
            return
        }
        
        val paymentDueDay = state.paymentDueDay.toIntOrNull()
        if (paymentDueDay == null || paymentDueDay !in 1..31) {
            _uiState.update { it.copy(error = "Ingresa un día de pago válido (1-31)") }
            return
        }

        // Se bloquea antes de lanzar la corrutina: un doble toque no debe crear dos tarjetas.
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val card = (loadedCard ?: CreditCard(
                    cardNickname = state.cardNickname.trim(),
                    cardType = state.cardType,
                    bankType = state.bankType,
                    lastFourDigits = state.lastFourDigits,
                    creditLimit = MoneyMath.normalize(creditLimit),
                    cutoffDay = cutoffDay,
                    paymentDueDay = paymentDueDay,
                )).copy(
                    cardNickname = state.cardNickname.trim(),
                    cardType = state.cardType,
                    bankType = state.bankType,
                    lastFourDigits = state.lastFourDigits,
                    creditLimit = MoneyMath.normalize(creditLimit),
                    cutoffDay = cutoffDay,
                    paymentDueDay = paymentDueDay,
                    customGradientId = state.customGradientId,
                )
                
                val savedCardId = if (cardId != null) {
                    repository.updateCard(card)
                    cardId
                } else {
                    repository.insertCard(card)
                }
                
                // Programar notificaciones después de guardar
                if (savedCardId > 0) {
                    val savedCard = card.copy(id = savedCardId)
                    notificationHelper.scheduleNotification(savedCard)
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
}
