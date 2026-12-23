package com.example.solanceapp.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.AdviceHint
import com.example.solanceapp.ui.components.FormRow
import com.example.solanceapp.ui.components.FormSwitch
import com.example.solanceapp.ui.components.FormFooter
import com.example.solanceapp.ui.components.CategoryField
import com.example.solanceapp.ui.components.CardChips
import com.example.solanceapp.ui.components.MoreDetails
import com.example.solanceapp.ui.components.SolIcons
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.AddTransactionUiState
import com.example.solanceapp.viewmodel.AddTransactionViewModel

@Composable
fun AddTransactionScreen(
    viewModel: AddTransactionViewModel,
    onNavigateBack: () -> Unit,
    isEdit: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val locked = state.hasInstallmentPayments
    val gutter = Modifier.padding(horizontal = 20.dp)

    Box(Modifier.fillMaxSize().background(SolanceDesign.bg)) {
        Column(Modifier.fillMaxSize().screenInsets()) {
            SolTopBar(
                when { isEdit -> "Editar compra"; state.isDetected -> "Revisar compra"; else -> "Nueva compra" }, onNavigateBack,
                subtitle = "Confirma los datos antes de guardar".takeIf { state.isDetected && !isEdit },
            )
            AmountEntry(state.amount, amountCaption(state), Modifier.padding(vertical = 8.dp),
                captionColor = if (state.exceedsCredit()) SolanceDesign.warning else SolanceDesign.textDim)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.availableCards.isNotEmpty()) CardChips(state.availableCards, state.selectedCardId, viewModel::selectCard)
                state.advice.firstOrNull()?.let { best -> AdviceHint(best, best.card.id == state.selectedCardId, state.category, gutter) { viewModel.selectCard(best.card) } }
                SolField(state.description, viewModel::updateDescription, "¿Dónde compraste?", gutter,
                    placeholder = "Comercio o descripción", icon = SolIcons.Store, imeAction = ImeAction.Done)
                CategoryField(state.category, viewModel::updateCategory, gutter)
                if (state.merchantChanged && !isEdit) FormSwitch(
                    "Recordar para la próxima", state.rememberMerchant, viewModel::setRememberMerchant, SolIcons.Sparkle, gutter,
                    detail = "Los avisos de «${state.detectedName}» llegarán como ${state.description.trim()}, en ${state.category}",
                )
                InstallmentRow(state, viewModel, gutter)
                DateField(state.transactionDate, viewModel::updateTransactionDate, gutter, label = "Fecha de compra", enabled = !locked)
                SolField(state.notes, viewModel::updateNotes, "Notas (opcional)", gutter,
                    icon = SolIcons.Note, imeAction = ImeAction.Done)
                MoreDetails(state, viewModel, gutter)
                if (locked) Text(
                    "Esta compra ya tiene pagos, así que su monto, fecha y meses no se pueden cambiar. Sí puedes editar la descripción, la categoría y las notas.",
                    gutter, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall,
                )
            }
            FormFooter {
                if (!locked) NumericKeypad({ handleKeypad(it, state.amount, viewModel::updateAmount) })
                BigButton(when { isEdit -> "Guardar cambios"; state.isDetected -> "Guardar compra"; else -> "Registrar compra" }, viewModel::saveTransaction,
                    Modifier.fillMaxWidth(), enabled = !state.isLoading && !state.isSaved)
            }
        }
        SavedOverlay(state.isSaved, onNavigateBack)
    }
    state.error?.let { MessageDialog("Revisa la compra", it, viewModel::clearError) }
}

/** Crédito que quedaría libre si se guardara lo capturado. Al editar, el disponible ya no cuenta el cargo original. */
private fun AddTransactionUiState.creditLeft(): Double? {
    if (selectedCardId == null || creditLimit <= 0.0) return null
    return MoneyMath.normalize(availableCredit - (amount.toDoubleOrNull() ?: 0.0))
}

private fun AddTransactionUiState.exceedsCredit() = (creditLeft() ?: 0.0) < 0.0

@Composable
private fun amountCaption(state: AddTransactionUiState): String {
    val left = state.creditLeft()
    val foreign = state.foreignLabel
    return when {
        foreign != null && state.amount.isBlank() -> "$foreign · escribe cuánto fue en pesos"
        foreign != null && left != null && left < 0 -> "$foreign · supera tu crédito por ${money(-left)}"
        foreign != null && state.amountIsEstimate -> "$foreign · estimado, corrígelo si el banco cobró otra cosa"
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
        FormSwitch(
            "Meses sin intereses", state.isInstallment, viewModel::toggleInstallment, SolIcons.Installments,
            modifier.semantics { contentDescription = "Meses sin intereses" },
            detail = if (state.isInstallment) "${state.installmentMonths} meses · ${money(state.installmentMonthlyAmount)}/mes" else null,
            enabled = enabled, highlightDetail = true,
        )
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
