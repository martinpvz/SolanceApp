package com.example.solanceapp.ui.screens

import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.example.solanceapp.ui.components.FormFooter
import com.example.solanceapp.ui.components.CardChips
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.components.AmountEntry
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.ConfirmDialog
import com.example.solanceapp.ui.components.DateField
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.NumericKeypad
import com.example.solanceapp.ui.components.SavedOverlay
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.handleKeypad
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.AddPaymentViewModel
import com.example.solanceapp.viewmodel.PaymentMode

@Composable
fun AddPaymentScreen(viewModel: AddPaymentViewModel, onNavigateBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val isEdit = viewModel.isEdit
    val pending = if (state.isTransactionPayment) state.transactionRemaining else state.cardOutstandingBalance
    // Se decide antes de guardar: después el saldo ya bajó.
    var celebrate by remember { mutableStateOf<String?>(null) }
    val paying = MoneyMath.toMinor(state.amount.toDoubleOrNull() ?: 0.0)
    if (!state.isSaved) celebrate = when {
        isEdit || pending <= 0 || paying < MoneyMath.toMinor(pending) -> null
        state.isTransactionPayment -> "¡Compra liquidada!"
        else -> "¡Tarjeta en ceros!"
    }
    val gutter = Modifier.padding(horizontal = 20.dp)
    val chips = PaddingValues(horizontal = 20.dp)

    Box(Modifier.fillMaxSize().background(SolanceDesign.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            SolTopBar(
                if (isEdit) "Editar pago" else "Nuevo pago", onNavigateBack,
                subtitle = if (state.isTransactionPayment) state.transactionDescription else "A toda la tarjeta",
            )
            AmountEntry(state.amount, when {
                state.availableCards.isNotEmpty() && state.selectedCardId == null -> "Elige la tarjeta que pagaste"
                pending > 0 -> "Debes ${money(pending)}"
                else -> "Sin saldo pendiente"
            }, Modifier.padding(vertical = 8.dp))
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.availableCards.isNotEmpty()) CardChips(state.availableCards, state.selectedCardId, viewModel::selectCard)
                if (pending > 0) LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4L to "25%", 2L to "50%", 1L to "Todo").forEach { (divisor, label) ->
                        item {
                            val value = MoneyMath.formatEditable(MoneyMath.fromMinor(MoneyMath.toMinor(pending) / divisor))
                            SolChip(label, state.amount == value, { viewModel.updateAmount(value) })
                        }
                    }
                }
                if (state.isInstallmentTransaction) {
                    Eyebrow("Qué estás pagando", gutter)
                    LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { SolChip("Este mes", state.paymentMode == PaymentMode.CURRENT_MONTH, { viewModel.setPaymentMode(PaymentMode.CURRENT_MONTH) }) }
                        item { SolChip("Adelantar meses", state.paymentMode == PaymentMode.PREPAY_MONTHS, { viewModel.setPaymentMode(PaymentMode.PREPAY_MONTHS, 1) }) }
                        item { SolChip("Otro monto", state.paymentMode == PaymentMode.CUSTOM_AMOUNT, { viewModel.setPaymentMode(PaymentMode.CUSTOM_AMOUNT) }) }
                    }
                    AnimatedVisibility(state.paymentMode == PaymentMode.PREPAY_MONTHS && state.installmentRemainingMonths > 0) {
                        LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.installmentRemainingMonths) { index ->
                                val months = index + 1
                                SolChip(if (months == 1) "1 mes" else "$months meses", state.prepayMonths == months, { viewModel.updatePrepayMonths(months) })
                            }
                        }
                    }
                }
                DateField(state.paymentDate, viewModel::updatePaymentDate, gutter, label = "Fecha del pago")
                SolField(state.notes, viewModel::updateNotes, "Notas (opcional)", gutter,
                    icon = SolIcons.Note, imeAction = ImeAction.Done)
            }
            FormFooter {
                NumericKeypad({ handleKeypad(it, state.amount, viewModel::updateAmount) })
                BigButton(if (isEdit) "Guardar cambios" else "Registrar pago", viewModel::savePayment,
                    Modifier.fillMaxWidth(), enabled = !state.isLoading && !state.isSaved)
            }
        }
        SavedOverlay(state.isSaved, onNavigateBack, celebrate)
    }

    if (state.showExcessPaymentDialog) ConfirmDialog(
        title = "Pagas más de lo que debes",
        message = "Hay ${FormatUtils.formatCurrency(state.excessAmount)} de más. Quedarán como saldo a favor de la tarjeta.",
        confirmLabel = "Registrar así",
        onConfirm = viewModel::confirmSavePayment,
        onDismiss = viewModel::dismissExcessDialog,
    )
    state.error?.let { MessageDialog("Revisa el pago", it, viewModel::clearError) }
}
