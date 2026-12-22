package com.example.solanceapp.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.solanceapp.data.model.TransactionCategories
import com.example.solanceapp.ui.components.AmountEntry
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.DateField
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.NumericKeypad
import com.example.solanceapp.ui.components.SavedOverlay
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.SolToggle
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.cardAccent
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.ui.components.handleKeypad
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.viewmodel.AddTransactionUiState
import com.example.solanceapp.viewmodel.AddTransactionViewModel

@Composable
fun AddTransactionScreen(
    viewModel: AddTransactionViewModel,
    onNavigateBack: () -> Unit,
    isEdit: Boolean = false,
) {
    val state by viewModel.uiState.collectAsState()
    val locked = state.hasInstallmentPayments
    val gutter = Modifier.padding(horizontal = 20.dp)

    Box(Modifier.fillMaxSize().background(SolanceDesign.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            SolTopBar(if (isEdit) "Editar compra" else "Nueva compra", onNavigateBack)
            AmountEntry(state.amount, amountCaption(state), Modifier.padding(vertical = 8.dp),
                captionColor = if (state.exceedsCredit()) SolanceDesign.warning else SolanceDesign.textDim)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.availableCards.isNotEmpty()) LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.availableCards, key = { it.id }) { card ->
                        SolChip("${card.bankType.getDisplayName()} · ${card.lastFourDigits}", state.selectedCardId == card.id,
                            { viewModel.selectCard(card) }, dot = cardAccent(card.customGradientId))
                    }
                }
                SolField(state.description, viewModel::updateDescription, "¿Dónde compraste?", gutter,
                    placeholder = "Comercio o descripción", icon = Icons.Default.Storefront, imeAction = ImeAction.Done)
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TransactionCategories.categories, key = { it }) { category ->
                        SolChip(category, state.category == category, { viewModel.updateCategory(category) }, icon = categoryIcon(category))
                    }
                }
                InstallmentRow(state, viewModel, gutter)
                DateField(state.transactionDate, viewModel::updateTransactionDate, gutter, label = "Fecha de compra", enabled = !locked)
                SolField(state.notes, viewModel::updateNotes, "Notas (opcional)", gutter,
                    icon = Icons.AutoMirrored.Filled.Notes, imeAction = ImeAction.Done)
                if (locked) Text(
                    "Esta compra ya tiene pagos, así que su monto, fecha y meses no se pueden cambiar. Sí puedes editar la descripción, la categoría y las notas.",
                    gutter, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall,
                )
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(SolanceDesign.surface)
                    .navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!locked) NumericKeypad({ handleKeypad(it, state.amount, viewModel::updateAmount) })
                BigButton(if (isEdit) "Guardar cambios" else "Registrar compra", viewModel::saveTransaction,
                    Modifier.fillMaxWidth(), enabled = !state.isLoading && !state.isSaved)
            }
        }
        SavedOverlay(state.isSaved, onNavigateBack)
    }
    state.error?.let { MessageDialog("Revisa la compra", it, viewModel::clearError) }
}

/** Crédito que quedaría libre si se guardara lo capturado; al editar se descuenta el cargo original. */
private fun AddTransactionUiState.creditLeft(): Double? {
    if (selectedCardId == null || creditLimit <= 0.0) return null
    return availableCredit + (originalAmount ?: 0.0) - (amount.toDoubleOrNull() ?: 0.0)
}

private fun AddTransactionUiState.exceedsCredit() = (creditLeft() ?: 0.0) < 0.0

@Composable
private fun amountCaption(state: AddTransactionUiState): String {
    val left = state.creditLeft()
    return when {
        state.selectedCardId == null -> "Elige la tarjeta con la que pagaste"
        left == null -> "Pesos mexicanos"
        left < 0 -> "Supera tu crédito disponible por ${money(-left)}"
        else -> "Te quedarían ${money(left)} de crédito"
    }
}

@Composable
private fun InstallmentRow(state: AddTransactionUiState, viewModel: AddTransactionViewModel, modifier: Modifier) {
    val enabled = !state.hasInstallmentPayments
    Column {
        Row(
            modifier.fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SolanceDesign.surface)
                .toggleable(state.isInstallment, enabled, Role.Switch, viewModel::toggleInstallment)
                .semantics { contentDescription = "Meses sin intereses" }
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Meses sin intereses", color = SolanceDesign.text, style = MaterialTheme.typography.bodyLarge)
                if (state.isInstallment) Text(
                    "${state.installmentMonths} meses · ${FormatUtils.formatCurrency(state.installmentMonthlyAmount)}/mes",
                    color = accentInk, style = MaterialTheme.typography.titleSmall,
                )
            }
            SolToggle(state.isInstallment)
        }
        AnimatedVisibility(state.isInstallment && enabled) {
            LazyRow(
                Modifier.padding(top = 12.dp),
                contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(listOf(3, 6, 9, 12, 18, 24)) { months ->
                    SolChip("$months meses", state.installmentMonths == months, { viewModel.updateInstallmentMonths(months) })
                }
            }
        }
    }
}
