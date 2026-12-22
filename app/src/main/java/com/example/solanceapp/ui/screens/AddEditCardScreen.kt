package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardColorPalette
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CreditCardView
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.SavedOverlay
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.cardBrush
import com.example.solanceapp.ui.components.cardContentColor
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.viewmodel.AddEditCardUiState
import com.example.solanceapp.viewmodel.AddEditCardViewModel
import com.example.solanceapp.viewmodel.CardWithStats

@Composable
fun AddEditCardScreen(
    viewModel: AddEditCardViewModel,
    onNavigateBack: () -> Unit,
    isEdit: Boolean = false,
) {
    val state by viewModel.uiState.collectAsState()
    val gutter = Modifier.padding(horizontal = 20.dp)
    val chips = PaddingValues(horizontal = 20.dp)

    Box(Modifier.fillMaxSize().background(SolanceDesign.bg)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            SolTopBar(if (isEdit) "Editar tarjeta" else "Nueva tarjeta", onNavigateBack)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CreditCardView(state.preview(), gutter)
                ColorPicker(state.customGradientId, viewModel::updateCustomGradient)

                SolField(state.cardNickname, viewModel::updateCardNickname, "Nombre", gutter,
                    placeholder = "Ej. Tarjeta de diario", error = state.cardNicknameError)
                Eyebrow("Banco", gutter.padding(top = 6.dp))
                LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BankType.entries, key = { it.name }) { SolChip(it.getDisplayName(), state.bankType == it, { viewModel.updateBankType(it) }) }
                }
                Eyebrow("Red", gutter.padding(top = 6.dp))
                LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CardType.entries, key = { it.name }) { SolChip(it.getDisplayName(), state.cardType == it, { viewModel.updateCardType(it) }) }
                }
                SolField(state.lastFourDigits, viewModel::updateLastFourDigits, "Últimos 4 dígitos", gutter,
                    placeholder = "0000", keyboardType = KeyboardType.Number, error = state.lastFourDigitsError)
                SolField(state.creditLimit, viewModel::updateCreditLimit, "Límite de crédito", gutter,
                    placeholder = "0.00", keyboardType = KeyboardType.Decimal, prefix = "$", error = state.creditLimitError)
                Row(gutter, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SolField(state.cutoffDay, viewModel::updateCutoffDay, "Día de corte", Modifier.weight(1f),
                        placeholder = "15", keyboardType = KeyboardType.Number, error = state.cutoffDayError)
                    SolField(state.paymentDueDay, viewModel::updatePaymentDueDay, "Día de pago", Modifier.weight(1f),
                        placeholder = "5", keyboardType = KeyboardType.Number, error = state.paymentDueDayError, imeAction = ImeAction.Done)
                }
            }
            BigButton(if (isEdit) "Guardar cambios" else "Agregar tarjeta", viewModel::saveCard,
                gutter.fillMaxWidth().padding(vertical = 12.dp), enabled = !state.isLoading && !state.isSaved)
        }
        SavedOverlay(state.isSaved, onNavigateBack)
    }
    state.error?.let { MessageDialog("Revisa la tarjeta", it, viewModel::clearError) }
}

/** La tarjeta se va armando mientras se llena el formulario. */
private fun AddEditCardUiState.preview(): CardWithStats {
    val card = CreditCard(
        cardNickname = cardNickname.ifBlank { "Mi tarjeta" },
        cardType = cardType,
        bankType = bankType,
        lastFourDigits = lastFourDigits.padEnd(4, '•').take(4),
        creditLimit = creditLimit.toDoubleOrNull() ?: 0.0,
        cutoffDay = cutoffDay.toIntOrNull()?.coerceIn(1, 31) ?: 1,
        paymentDueDay = paymentDueDay.toIntOrNull()?.coerceIn(1, 31) ?: 1,
        customGradientId = customGradientId,
    )
    return CardWithStats(card, outstandingBalance = 0.0, availableCredit = card.creditLimit, usagePercentage = 0f)
}

@Composable
private fun ColorPicker(selected: String?, onSelect: (String?) -> Unit) {
    val options = listOf<Pair<String?, String>>(null to "Lima Solance") + CardColorPalette.gradients.map { it.id to it.name }
    LazyHorizontalGrid(
        rows = GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth().height(112.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(options, key = { it.first ?: "default" }) { (id, name) ->
            val active = id == selected
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .selectable(active, role = Role.RadioButton) { onSelect(id) }
                    .semantics { contentDescription = "Color $name" }
                    .border(2.dp, if (active) SolanceDesign.text else Color.Transparent, CircleShape)
                    .padding(6.dp).clip(CircleShape).background(cardBrush(id)),
                contentAlignment = Alignment.Center,
            ) {
                if (active) Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = cardContentColor(id))
            }
        }
    }
}
